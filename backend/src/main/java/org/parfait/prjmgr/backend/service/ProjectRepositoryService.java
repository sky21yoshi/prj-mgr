package org.parfait.prjmgr.backend.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.parfait.prjmgr.backend.dto.ProjectRepositoryRequest;
import org.parfait.prjmgr.backend.dto.ProjectRepositoryResponse;
import org.parfait.prjmgr.backend.dto.RepositoryCommitResponse;
import org.parfait.prjmgr.backend.dto.RepositoryCommitResponse.LinkedIssueSummary;
import org.parfait.prjmgr.backend.dto.RepositoryConnectionTestResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueCommit;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectRepository;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueCommitRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepositoryRepository;
import org.parfait.prjmgr.backend.repository.RepositoryCommitRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** プロジェクト単位の GitHub リポジトリ連携設定・接続確認・コミット一覧参照を提供するサービス。 */
@Service
public class ProjectRepositoryService {

  private static final Logger log = LoggerFactory.getLogger(ProjectRepositoryService.class);
  private static final int MIN_WEBHOOK_SECRET_LENGTH = 8;

  private final ProjectRepositoryRepository projectRepositoryRepository;
  private final RepositoryCommitRepository repositoryCommitRepository;
  private final IssueCommitRepository issueCommitRepository;
  private final org.parfait.prjmgr.backend.repository.ProjectRepository projectJpaRepository;
  private final IssueRepository issueRepository;
  private final UserRepository userRepository;
  private final AuthorizationService authorizationService;
  private final SecretCryptoService secretCryptoService;
  private final GitHubApiClient gitHubApiClient;

  public ProjectRepositoryService(
      ProjectRepositoryRepository projectRepositoryRepository,
      RepositoryCommitRepository repositoryCommitRepository,
      IssueCommitRepository issueCommitRepository,
      org.parfait.prjmgr.backend.repository.ProjectRepository projectJpaRepository,
      IssueRepository issueRepository,
      UserRepository userRepository,
      AuthorizationService authorizationService,
      SecretCryptoService secretCryptoService,
      GitHubApiClient gitHubApiClient) {
    this.projectRepositoryRepository = projectRepositoryRepository;
    this.repositoryCommitRepository = repositoryCommitRepository;
    this.issueCommitRepository = issueCommitRepository;
    this.projectJpaRepository = projectJpaRepository;
    this.issueRepository = issueRepository;
    this.userRepository = userRepository;
    this.authorizationService = authorizationService;
    this.secretCryptoService = secretCryptoService;
    this.gitHubApiClient = gitHubApiClient;
  }

  /**
   * 指定プロジェクトの GitHub リポジトリ連携設定を取得します。
   *
   * @param projectId プロジェクト ID
   * @param userId 実行ユーザー ID
   * @return リポジトリ連携設定レスポンス
   */
  @Transactional(readOnly = true)
  public ProjectRepositoryResponse getRepository(Long projectId, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    ProjectRepository repo =
        projectRepositoryRepository
            .findByProjectId(projectId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("repo.error.notFound", projectId)));
    boolean canManage =
        authorizationService.hasProjectPermission(projectId, userId, "PROJECT_MANAGE");
    return ProjectRepositoryResponse.from(repo, canManage);
  }

  /**
   * 指定プロジェクトの GitHub リポジトリ連携設定を登録または更新します。
   *
   * @param projectId プロジェクト ID
   * @param request 登録・更新リクエスト
   * @param operatorUserId 操作ユーザー ID
   * @return 保存後のリポジトリ連携設定レスポンス
   */
  @Transactional
  public ProjectRepositoryResponse upsertRepository(
      Long projectId, ProjectRepositoryRequest request, Long operatorUserId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");

    ProjectRepository existing =
        projectRepositoryRepository.findByProjectId(projectId).orElse(null);
    boolean isCreate = existing == null;
    ProjectRepository entity = isCreate ? new ProjectRepository() : existing;

    String normalizedSecret = request.webhookSecret() != null ? request.webhookSecret().trim() : "";
    if (isCreate && normalizedSecret.isEmpty()) {
      throw new IllegalArgumentException(MessageResolver.msg("repo.error.webhookSecretRequired"));
    }
    if (!normalizedSecret.isEmpty() && normalizedSecret.length() < MIN_WEBHOOK_SECRET_LENGTH) {
      throw new IllegalArgumentException(
          MessageResolver.msg("repo.error.webhookSecretMin", MIN_WEBHOOK_SECRET_LENGTH));
    }

    if (isCreate) {
      User creator =
          userRepository
              .findById(operatorUserId)
              .orElseThrow(
                  () ->
                      new ResourceNotFoundException(
                          MessageResolver.msg("user.error.notFoundById", operatorUserId)));
      entity.setProject(project);
      entity.setCreatedBy(creator);
      entity.setWebhookToken(UUID.randomUUID().toString());
    }

    entity.setOwner(request.owner().trim());
    entity.setRepoName(request.repoName().trim());
    entity.setTargetBranch(request.targetBranch().trim());

    if (request.clearAccessToken()) {
      entity.setEncryptedAccessToken(null);
    } else if (request.accessToken() != null && !request.accessToken().isBlank()) {
      entity.setEncryptedAccessToken(secretCryptoService.encrypt(request.accessToken().trim()));
    }

    if (!normalizedSecret.isEmpty()) {
      entity.setEncryptedWebhookSecret(secretCryptoService.encrypt(normalizedSecret));
    }

    ProjectRepository saved = projectRepositoryRepository.saveAndFlush(entity);
    log.info(
        "GitHub リポジトリ連携設定を{}しました: projectId={}, owner={}, repo={}, branch={}, operatorUserId={}",
        isCreate ? "登録" : "更新",
        projectId,
        saved.getOwner(),
        saved.getRepoName(),
        saved.getTargetBranch(),
        operatorUserId);
    return ProjectRepositoryResponse.from(saved);
  }

  /**
   * 指定プロジェクトの GitHub リポジトリ連携を解除します（取り込み済みコミット・紐付けも削除し、チケット本体は保持）。
   *
   * @param projectId プロジェクト ID
   * @param operatorUserId 操作ユーザー ID
   */
  @Transactional
  public void deleteRepository(Long projectId, Long operatorUserId) {
    getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");
    ProjectRepository repo =
        projectRepositoryRepository
            .findByProjectId(projectId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("repo.error.notFound", projectId)));
    // H2 と PostgreSQL 双方で確実に FK 制約違反を防ぐため子レコードを明示削除してから親を削除する
    issueCommitRepository.deleteByCommitRepositoryId(repo.getId());
    repositoryCommitRepository.deleteByRepositoryId(repo.getId());
    projectRepositoryRepository.delete(repo);
    projectRepositoryRepository.flush();
    log.info("GitHub リポジトリ連携設定を削除しました: projectId={}, operatorUserId={}", projectId, operatorUserId);
  }

  /**
   * 登録済み GitHub リポジトリへの接続テストを実行します。
   *
   * @param projectId プロジェクト ID
   * @param operatorUserId 操作ユーザー ID
   * @return 接続テスト結果
   */
  @Transactional(readOnly = true)
  public RepositoryConnectionTestResponse testConnection(Long projectId, Long operatorUserId) {
    getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");
    ProjectRepository repo =
        projectRepositoryRepository
            .findByProjectId(projectId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("repo.error.notFound", projectId)));
    String accessToken = secretCryptoService.decrypt(repo.getEncryptedAccessToken());
    GitHubApiClient.ConnectionResult result =
        gitHubApiClient.testConnection(
            repo.getOwner(), repo.getRepoName(), repo.getTargetBranch(), accessToken);
    return new RepositoryConnectionTestResponse(result.success(), result.message());
  }

  /**
   * 指定プロジェクトの連携リポジトリに取り込まれたコミット一覧をページング取得します。
   *
   * @param projectId プロジェクト ID
   * @param userId 閲覧ユーザー ID
   * @param pageable ページング情報
   * @return コミット一覧ページ
   */
  @Transactional(readOnly = true)
  public Page<RepositoryCommitResponse> listCommits(
      Long projectId, Long userId, Pageable pageable) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    ProjectRepository repo =
        projectRepositoryRepository
            .findByProjectId(projectId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("repo.error.notFound", projectId)));

    Page<RepositoryCommit> page =
        repositoryCommitRepository.findByRepositoryIdOrderByCommittedAtDescIdDesc(
            repo.getId(), pageable);
    if (page.isEmpty()) {
      return page.map(c -> RepositoryCommitResponse.from(c, List.of()));
    }

    List<Long> commitIds = page.getContent().stream().map(RepositoryCommit::getId).toList();
    Map<Long, List<LinkedIssueSummary>> linkedMap = new HashMap<>();
    for (IssueCommit ic : issueCommitRepository.findByCommitIdInWithIssue(commitIds)) {
      linkedMap
          .computeIfAbsent(ic.getCommit().getId(), k -> new ArrayList<>())
          .add(new LinkedIssueSummary(ic.getIssue().getId(), ic.getIssue().getSubject()));
    }

    return page.map(
        c -> RepositoryCommitResponse.from(c, linkedMap.getOrDefault(c.getId(), List.of())));
  }

  /**
   * 指定チケットに紐づく GitHub コミット一覧をコミット日時降順で取得します。
   *
   * @param issueId チケット ID
   * @param userId 閲覧ユーザー ID
   * @return 関連コミット一覧
   */
  @Transactional(readOnly = true)
  public List<RepositoryCommitResponse> listIssueCommits(Long issueId, Long userId) {
    Issue issue =
        issueRepository
            .findById(issueId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("issue.error.notFound", issueId)));
    authorizationService.requireProjectView(issue.getProject(), userId);

    List<IssueCommit> links =
        issueCommitRepository.findByIssueIdWithCommitOrderByCommittedAtDesc(issueId);
    return links.stream()
        .map(
            ic ->
                RepositoryCommitResponse.from(
                    ic.getCommit(),
                    List.of(new LinkedIssueSummary(issue.getId(), issue.getSubject()))))
        .toList();
  }

  private Project getProjectEntity(Long projectId) {
    return projectJpaRepository
        .findById(projectId)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(
                    MessageResolver.msg("project.error.notFound", projectId)));
  }
}
