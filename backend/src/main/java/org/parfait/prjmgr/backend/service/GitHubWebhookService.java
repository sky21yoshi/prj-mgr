package org.parfait.prjmgr.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.GitHubWebhookResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueCommit;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.ProjectRepository;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueCommitRepository;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepositoryRepository;
import org.parfait.prjmgr.backend.repository.RepositoryCommitRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * GitHub Webhook イベント（{@code ping} / {@code
 * push}）を署名検証付きで受信し、コミット保存・チケット紐付け・クローズキーワードによる自動完了化を行うサービス。
 */
@Service
public class GitHubWebhookService {

  private static final Logger log = LoggerFactory.getLogger(GitHubWebhookService.class);
  private static final String STATUS_COMPLETED = IssueStatusNames.COMPLETED;

  private final ProjectRepositoryRepository projectRepositoryRepository;
  private final RepositoryCommitRepository repositoryCommitRepository;
  private final IssueCommitRepository issueCommitRepository;
  private final IssueRepository issueRepository;
  private final IssueStatusRepository issueStatusRepository;
  private final IssueJournalRepository issueJournalRepository;
  private final UserRepository userRepository;
  private final SecretCryptoService secretCryptoService;
  private final CommitMessageParser commitMessageParser;
  private final IssueActualDateService issueActualDateService;
  private final IssueRollupService issueRollupService;
  private final ObjectMapper objectMapper;

  public GitHubWebhookService(
      ProjectRepositoryRepository projectRepositoryRepository,
      RepositoryCommitRepository repositoryCommitRepository,
      IssueCommitRepository issueCommitRepository,
      IssueRepository issueRepository,
      IssueStatusRepository issueStatusRepository,
      IssueJournalRepository issueJournalRepository,
      UserRepository userRepository,
      SecretCryptoService secretCryptoService,
      CommitMessageParser commitMessageParser,
      IssueActualDateService issueActualDateService,
      IssueRollupService issueRollupService,
      ObjectMapper objectMapper) {
    this.projectRepositoryRepository = projectRepositoryRepository;
    this.repositoryCommitRepository = repositoryCommitRepository;
    this.issueCommitRepository = issueCommitRepository;
    this.issueRepository = issueRepository;
    this.issueStatusRepository = issueStatusRepository;
    this.issueJournalRepository = issueJournalRepository;
    this.userRepository = userRepository;
    this.secretCryptoService = secretCryptoService;
    this.commitMessageParser = commitMessageParser;
    this.issueActualDateService = issueActualDateService;
    this.issueRollupService = issueRollupService;
    this.objectMapper = objectMapper;
  }

  /**
   * GitHub Webhook リクエストを検証・処理します。
   *
   * @param webhookToken 連携リポジトリ固有の Webhook トークン
   * @param eventType {@code X-GitHub-Event} ヘッダ値
   * @param signatureHeader {@code X-Hub-Signature-256} ヘッダ値
   * @param rawPayload 生リクエストボディ
   * @return Webhook 処理結果
   */
  @Transactional
  public GitHubWebhookResponse handleWebhook(
      String webhookToken, String eventType, String signatureHeader, byte[] rawPayload) {
    ProjectRepository repo =
        projectRepositoryRepository
            .findByWebhookToken(webhookToken)
            .orElseThrow(
                () ->
                    new BadCredentialsException(
                        MessageResolver.msg("webhook.error.signatureFailed")));

    String decryptedSecret = secretCryptoService.decrypt(repo.getEncryptedWebhookSecret());
    if (!secretCryptoService.verifyGitHubSignature(decryptedSecret, rawPayload, signatureHeader)) {
      log.warn("GitHub Webhook の署名検証に失敗しました: projectId={}", repo.getProject().getId());
      throw new BadCredentialsException(MessageResolver.msg("webhook.error.signatureFailed"));
    }

    OffsetDateTime now = OffsetDateTime.now();
    if ("ping".equalsIgnoreCase(eventType)) {
      updateWebhookStatus(repo, now, "PING_OK", MessageResolver.msg("webhook.msg.pingReceived"));
      return new GitHubWebhookResponse(
          "PING_OK", 0, 0, MessageResolver.msg("webhook.msg.pingSummary"));
    }
    if (!"push".equalsIgnoreCase(eventType)) {
      updateWebhookStatus(
          repo, now, "IGNORED_EVENT", MessageResolver.msg("webhook.msg.ignoredEvent", eventType));
      return new GitHubWebhookResponse(
          "IGNORED_EVENT", 0, 0, MessageResolver.msg("webhook.msg.ignoredEventSummary"));
    }

    JsonNode root = parseJson(rawPayload);
    String ref = root.path("ref").asText("");
    String expectedRef = "refs/heads/" + repo.getTargetBranch();
    if (!expectedRef.equals(ref)) {
      String msg = MessageResolver.msg("webhook.msg.ignoredBranch", ref);
      updateWebhookStatus(repo, now, "SKIPPED_BRANCH", msg);
      return new GitHubWebhookResponse("SKIPPED_BRANCH", 0, 0, msg);
    }

    JsonNode commitsNode = root.path("commits");
    if (!commitsNode.isArray() || commitsNode.isEmpty()) {
      String msg = MessageResolver.msg("webhook.msg.noCommits");
      updateWebhookStatus(repo, now, "SUCCESS", msg);
      return new GitHubWebhookResponse("PROCESSED", 0, 0, msg);
    }

    IssueStatus completedStatus = issueStatusRepository.findByName(STATUS_COMPLETED).orElse(null);
    Long projectId = repo.getProject().getId();
    int importedCount = 0;
    int closedIssueCount = 0;
    Set<Long> affectedParentIds = new LinkedHashSet<>();
    User lastOperator = repo.getCreatedBy();

    for (JsonNode commitNode : commitsNode) {
      String sha = commitNode.path("id").asText("").trim();
      if (sha.isEmpty()) {
        continue;
      }
      // 既に取り込み済みのコミットは冪等性のためスキップする
      if (repositoryCommitRepository
          .findByRepositoryIdAndCommitSha(repo.getId(), sha)
          .isPresent()) {
        continue;
      }

      String message = commitNode.path("message").asText("");
      String authorName = commitNode.path("author").path("name").asText("unknown");
      String authorEmail = blankToNull(commitNode.path("author").path("email").asText(null));
      OffsetDateTime committedAt = parseTimestamp(commitNode.path("timestamp").asText(null), now);
      String htmlUrl = commitNode.path("url").asText("");
      if (htmlUrl.isBlank()) {
        htmlUrl =
            "https://github.com/" + repo.getOwner() + "/" + repo.getRepoName() + "/commit/" + sha;
      }

      RepositoryCommit commit = new RepositoryCommit();
      commit.setRepository(repo);
      commit.setCommitSha(sha);
      commit.setMessage(message);
      commit.setAuthorName(truncate(authorName, 255));
      commit.setAuthorEmail(truncate(authorEmail, 255));
      commit.setCommittedAt(committedAt);
      commit.setHtmlUrl(truncate(htmlUrl, 500));
      RepositoryCommit savedCommit = repositoryCommitRepository.saveAndFlush(commit);
      importedCount++;

      CommitMessageParser.ParseResult parsed = commitMessageParser.parse(message);
      if (parsed.referencedIssueIds().isEmpty()) {
        continue;
      }

      User operator = resolveOperator(authorEmail, repo.getCreatedBy());
      lastOperator = operator;
      String shortSha = sha.length() > 7 ? sha.substring(0, 7) : sha;

      for (Long issueId : parsed.referencedIssueIds()) {
        Optional<Issue> issueOpt = issueRepository.findById(issueId);
        if (issueOpt.isEmpty()) {
          continue;
        }
        Issue issue = issueOpt.get();
        // セキュリティ境界: 連携元プロジェクトと同一プロジェクトのチケットのみ紐付け・更新する
        if (!Objects.equals(issue.getProject().getId(), projectId)) {
          continue;
        }

        issueCommitRepository.save(new IssueCommit(issue, savedCommit));

        if (parsed.closingIssueIds().contains(issueId) && completedStatus != null) {
          boolean closed =
              autoCloseIssueIfEligible(
                  issue, completedStatus, shortSha, operator, affectedParentIds);
          if (closed) {
            closedIssueCount++;
          }
        }
      }
    }

    if (!affectedParentIds.isEmpty()) {
      issueRepository.flush();
      issueRollupService.recalculateAncestors(affectedParentIds, lastOperator);
    }

    String summary =
        MessageResolver.msg("webhook.msg.importedSummary", importedCount, closedIssueCount);
    updateWebhookStatus(repo, now, "SUCCESS", summary);
    log.info(
        "GitHub Webhook プッシュ処理完了: projectId={}, imported={}, autoClosed={}",
        projectId,
        importedCount,
        closedIssueCount);
    return new GitHubWebhookResponse("PROCESSED", importedCount, closedIssueCount, summary);
  }

  private boolean autoCloseIssueIfEligible(
      Issue issue,
      IssueStatus completedStatus,
      String shortSha,
      User operator,
      Set<Long> affectedParentIds) {
    // 既に完了／却下済み、または子チケットを持つ親チケット（自動集計対象）は変更しない
    if (issue.getStatus().isClosed() || issueRollupService.hasChildren(issue.getId())) {
      return false;
    }

    Long oldStatusId = issue.getStatus().getId();
    String oldStatusName = issue.getStatus().getName();
    short oldDoneRatio = issue.getDoneRatio();
    LocalDate oldActualStart = issue.getActualStartDate();
    LocalDate oldActualEnd = issue.getActualEndDate();

    IssueActualDateService.ResolvedActualDates resolvedDates =
        issueActualDateService.resolveForStatusTransition(
            oldStatusName, completedStatus.getName(), oldActualStart, oldActualEnd, false);

    issue.setStatus(completedStatus);
    issue.setDoneRatio((short) 100);
    issue.setActualStartDate(resolvedDates.actualStartDate());
    issue.setActualEndDate(resolvedDates.actualEndDate());
    Issue saved = issueRepository.saveAndFlush(issue);

    List<Map<String, Object>> details = new ArrayList<>();
    recordDiff(details, "statusId", oldStatusId, saved.getStatus().getId());
    recordDiff(details, "doneRatio", oldDoneRatio, saved.getDoneRatio());
    recordDiff(
        details,
        "actualStartDate",
        oldActualStart != null ? oldActualStart.toString() : null,
        saved.getActualStartDate() != null ? saved.getActualStartDate().toString() : null);
    recordDiff(
        details,
        "actualEndDate",
        oldActualEnd != null ? oldActualEnd.toString() : null,
        saved.getActualEndDate() != null ? saved.getActualEndDate().toString() : null);

    IssueJournal journal = new IssueJournal();
    journal.setIssue(saved);
    journal.setUser(operator);
    journal.setNotes(MessageResolver.msg("webhook.journal.autoClosed", shortSha));
    journal.setDetails(details);
    issueJournalRepository.save(journal);

    if (saved.getParent() != null) {
      affectedParentIds.add(saved.getParent().getId());
    }
    return true;
  }

  private void recordDiff(
      List<Map<String, Object>> details, String field, Object oldVal, Object newVal) {
    if (!Objects.equals(oldVal, newVal)) {
      Map<String, Object> entry = new LinkedHashMap<>();
      entry.put("field", field);
      entry.put("oldValue", oldVal != null ? oldVal : "");
      entry.put("newValue", newVal != null ? newVal : "");
      details.add(entry);
    }
  }

  private User resolveOperator(String authorEmail, User fallbackCreator) {
    if (authorEmail != null && !authorEmail.isBlank()) {
      Optional<User> matched = userRepository.findByEmail(authorEmail.trim());
      if (matched.isPresent()) {
        return matched.get();
      }
    }
    return fallbackCreator;
  }

  private void updateWebhookStatus(
      ProjectRepository repo, OffsetDateTime timestamp, String status, String message) {
    repo.setLastWebhookAt(timestamp);
    repo.setLastWebhookStatus(status);
    repo.setLastWebhookMessage(truncate(message, 500));
    projectRepositoryRepository.save(repo);
  }

  private JsonNode parseJson(byte[] rawPayload) {
    try {
      return objectMapper.readTree(rawPayload);
    } catch (IOException ex) {
      throw new IllegalArgumentException(MessageResolver.msg("webhook.error.payloadInvalid"));
    }
  }

  private OffsetDateTime parseTimestamp(String raw, OffsetDateTime fallback) {
    if (raw == null || raw.isBlank()) {
      return fallback;
    }
    try {
      return OffsetDateTime.parse(raw.trim());
    } catch (DateTimeParseException ex) {
      return fallback;
    }
  }

  private String blankToNull(String value) {
    return (value == null || value.isBlank()) ? null : value.trim();
  }

  private String truncate(String value, int maxLength) {
    if (value == null || value.length() <= maxLength) {
      return value;
    }
    return value.substring(0, maxLength);
  }
}
