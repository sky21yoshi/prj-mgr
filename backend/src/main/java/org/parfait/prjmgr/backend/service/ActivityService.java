package org.parfait.prjmgr.backend.service;

import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.ActivityItem;
import org.parfait.prjmgr.backend.dto.ActivityResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.News;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.parfait.prjmgr.backend.entity.TimeEntry;
import org.parfait.prjmgr.backend.entity.WikiPage;
import org.parfait.prjmgr.backend.entity.WikiPageRevision;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.NewsRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.RepositoryCommitRepository;
import org.parfait.prjmgr.backend.repository.TimeEntryRepository;
import org.parfait.prjmgr.backend.repository.WikiPageRevisionRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 既存 4 データソース（チケット起票・変更履歴・工数・コミット）から活動タイムラインを動的集約するサービス。 */
@Service
public class ActivityService {

  /** チケット起票イベント種別。 */
  public static final String TYPE_ISSUE_CREATED = "ISSUE_CREATED";

  /** チケット更新・コメントイベント種別。 */
  public static final String TYPE_ISSUE_UPDATED = "ISSUE_UPDATED";

  /** 工数記録イベント種別。 */
  public static final String TYPE_TIME_ENTRY = "TIME_ENTRY";

  /** リポジトリコミットイベント種別。 */
  public static final String TYPE_COMMIT = "COMMIT";

  /** Wiki ページ更新イベント種別。 */
  public static final String TYPE_WIKI_UPDATED = "WIKI_UPDATED";

  /** ニュース（お知らせ）投稿イベント種別。 */
  public static final String TYPE_NEWS_CREATED = "NEWS_CREATED";

  /** 全イベント種別の一覧（固定順）。 */
  public static final List<String> ALL_TYPES =
      List.of(
          TYPE_ISSUE_CREATED,
          TYPE_ISSUE_UPDATED,
          TYPE_TIME_ENTRY,
          TYPE_COMMIT,
          TYPE_WIKI_UPDATED,
          TYPE_NEWS_CREATED);

  /** 既定の集計日数（JST 当日含む 30 日間）。 */
  public static final int DEFAULT_RANGE_DAYS = 30;

  /** 既定の最大表示件数。 */
  public static final int DEFAULT_LIMIT = 100;

  /** 許容する最大表示件数上限。 */
  public static final int MAX_LIMIT = 200;

  /** 要約テキストの最大文字数。 */
  public static final int MAX_SUMMARY_LENGTH = 120;

  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");

  private static final Map<String, Integer> TYPE_ORDER =
      Map.of(
          TYPE_ISSUE_CREATED, 0,
          TYPE_ISSUE_UPDATED, 1,
          TYPE_TIME_ENTRY, 2,
          TYPE_COMMIT, 3,
          TYPE_WIKI_UPDATED, 4,
          TYPE_NEWS_CREATED, 5);

  private static final Comparator<ActivityItem> ACTIVITY_COMPARATOR =
      Comparator.comparing(ActivityItem::occurredAt, Comparator.reverseOrder())
          .thenComparingInt(item -> TYPE_ORDER.getOrDefault(item.eventType(), 99))
          .thenComparing(ActivityItem::sourceId, Comparator.reverseOrder());

  private final ProjectRepository projectRepository;
  private final IssueRepository issueRepository;
  private final IssueJournalRepository issueJournalRepository;
  private final TimeEntryRepository timeEntryRepository;
  private final RepositoryCommitRepository repositoryCommitRepository;
  private final WikiPageRevisionRepository wikiPageRevisionRepository;
  private final NewsRepository newsRepository;
  private final AuthorizationService authorizationService;
  private final Clock clock;

  /**
   * 本番 DI 用コンストラクタ（JST システムクロックを使用）。
   *
   * @param projectRepository プロジェクトリポジトリ
   * @param issueRepository チケットリポジトリ
   * @param issueJournalRepository 変更履歴リポジトリ
   * @param timeEntryRepository 工数リポジトリ
   * @param repositoryCommitRepository コミットリポジトリ
   * @param wikiPageRevisionRepository Wiki 版履歴リポジトリ
   * @param newsRepository ニュースリポジトリ
   * @param authorizationService 認可サービス
   */
  @Autowired
  public ActivityService(
      ProjectRepository projectRepository,
      IssueRepository issueRepository,
      IssueJournalRepository issueJournalRepository,
      TimeEntryRepository timeEntryRepository,
      RepositoryCommitRepository repositoryCommitRepository,
      WikiPageRevisionRepository wikiPageRevisionRepository,
      NewsRepository newsRepository,
      AuthorizationService authorizationService) {
    this(
        projectRepository,
        issueRepository,
        issueJournalRepository,
        timeEntryRepository,
        repositoryCommitRepository,
        wikiPageRevisionRepository,
        newsRepository,
        authorizationService,
        Clock.system(JST_ZONE));
  }

  /**
   * テスト用に任意 {@link Clock} を注入可能な後方互換コンストラクタ（Wiki リポジトリ未指定）。
   *
   * @param projectRepository プロジェクトリポジトリ
   * @param issueRepository チケットリポジトリ
   * @param issueJournalRepository 変更履歴リポジトリ
   * @param timeEntryRepository 工数リポジトリ
   * @param repositoryCommitRepository コミットリポジトリ
   * @param authorizationService 認可サービス
   * @param clock 基準日算出用クロック
   */
  public ActivityService(
      ProjectRepository projectRepository,
      IssueRepository issueRepository,
      IssueJournalRepository issueJournalRepository,
      TimeEntryRepository timeEntryRepository,
      RepositoryCommitRepository repositoryCommitRepository,
      AuthorizationService authorizationService,
      Clock clock) {
    this(
        projectRepository,
        issueRepository,
        issueJournalRepository,
        timeEntryRepository,
        repositoryCommitRepository,
        null,
        authorizationService,
        clock);
  }

  /**
   * テスト用に任意 {@link Clock} を注入可能な後方互換コンストラクタ（News リポジトリ未指定）。
   *
   * @param projectRepository プロジェクトリポジトリ
   * @param issueRepository チケットリポジトリ
   * @param issueJournalRepository 変更履歴リポジトリ
   * @param timeEntryRepository 工数リポジトリ
   * @param repositoryCommitRepository コミットリポジトリ
   * @param wikiPageRevisionRepository Wiki 版履歴リポジトリ（任意）
   * @param authorizationService 認可サービス
   * @param clock 基準日算出用クロック
   */
  public ActivityService(
      ProjectRepository projectRepository,
      IssueRepository issueRepository,
      IssueJournalRepository issueJournalRepository,
      TimeEntryRepository timeEntryRepository,
      RepositoryCommitRepository repositoryCommitRepository,
      WikiPageRevisionRepository wikiPageRevisionRepository,
      AuthorizationService authorizationService,
      Clock clock) {
    this(
        projectRepository,
        issueRepository,
        issueJournalRepository,
        timeEntryRepository,
        repositoryCommitRepository,
        wikiPageRevisionRepository,
        null,
        authorizationService,
        clock);
  }

  /**
   * 全依存と任意 {@link Clock} を受け取る内部・テスト用コンストラクタ。
   *
   * @param projectRepository プロジェクトリポジトリ
   * @param issueRepository チケットリポジトリ
   * @param issueJournalRepository 変更履歴リポジトリ
   * @param timeEntryRepository 工数リポジトリ
   * @param repositoryCommitRepository コミットリポジトリ
   * @param wikiPageRevisionRepository Wiki 版履歴リポジトリ（任意）
   * @param newsRepository ニュースリポジトリ（任意）
   * @param authorizationService 認可サービス
   * @param clock 基準日算出用クロック
   */
  public ActivityService(
      ProjectRepository projectRepository,
      IssueRepository issueRepository,
      IssueJournalRepository issueJournalRepository,
      TimeEntryRepository timeEntryRepository,
      RepositoryCommitRepository repositoryCommitRepository,
      WikiPageRevisionRepository wikiPageRevisionRepository,
      NewsRepository newsRepository,
      AuthorizationService authorizationService,
      Clock clock) {
    this.projectRepository = projectRepository;
    this.issueRepository = issueRepository;
    this.issueJournalRepository = issueJournalRepository;
    this.timeEntryRepository = timeEntryRepository;
    this.repositoryCommitRepository = repositoryCommitRepository;
    this.wikiPageRevisionRepository = wikiPageRevisionRepository;
    this.newsRepository = newsRepository;
    this.authorizationService = authorizationService;
    this.clock = clock;
  }

  /**
   * 指定条件に一致する閲覧可能な活動タイムラインを集約して返却します。
   *
   * @param userId ログインユーザー ID
   * @param projectId 絞り込み対象プロジェクト ID（任意）
   * @param requestedTypes 絞り込み対象イベント種別一覧（未指定・空時は全 4 種別）
   * @param from 集計開始日（任意）
   * @param to 集計終了日（任意）
   * @param requestedLimit 取得上限（任意、既定 100・最大 200）
   * @return 活動タイムライン集約レスポンス
   */
  @Transactional(readOnly = true)
  public ActivityResponse getActivities(
      Long userId,
      Long projectId,
      List<String> requestedTypes,
      LocalDate from,
      LocalDate to,
      Integer requestedLimit) {
    LocalDate today = LocalDate.now(clock.withZone(JST_ZONE));
    LocalDate effectiveTo = to != null ? to : today;
    LocalDate effectiveFrom = from != null ? from : effectiveTo.minusDays(DEFAULT_RANGE_DAYS - 1L);
    if (effectiveFrom.isAfter(effectiveTo)) {
      LocalDate tmp = effectiveFrom;
      effectiveFrom = effectiveTo;
      effectiveTo = tmp;
    }

    int effectiveLimit = normalizeLimit(requestedLimit);
    List<String> selectedTypes = normalizeTypes(requestedTypes);
    Set<Long> targetProjectIds = resolveAccessibleProjectIds(userId, projectId);

    boolean includeGlobalNews =
        projectId == null && selectedTypes.contains(TYPE_NEWS_CREATED) && newsRepository != null;
    if (targetProjectIds.isEmpty() && !includeGlobalNews) {
      return new ActivityResponse(
          today,
          effectiveFrom,
          effectiveTo,
          projectId,
          selectedTypes,
          effectiveLimit,
          false,
          List.of());
    }

    OffsetDateTime fromTime = effectiveFrom.atStartOfDay(JST_ZONE).toOffsetDateTime();
    OffsetDateTime toTime = effectiveTo.plusDays(1).atStartOfDay(JST_ZONE).toOffsetDateTime();
    Pageable perSourcePage = PageRequest.of(0, effectiveLimit + 1);

    List<ActivityItem> merged = new ArrayList<>();

    if (!targetProjectIds.isEmpty()) {
      if (selectedTypes.contains(TYPE_ISSUE_CREATED)) {
        for (Issue issue :
            issueRepository.findRecentCreatedByProjectIds(
                targetProjectIds, fromTime, toTime, perSourcePage)) {
          merged.add(toIssueCreatedItem(issue));
        }
      }
      if (selectedTypes.contains(TYPE_ISSUE_UPDATED)) {
        for (IssueJournal journal :
            issueJournalRepository.findRecentByProjectIds(
                targetProjectIds, fromTime, toTime, perSourcePage)) {
          merged.add(toIssueUpdatedItem(journal));
        }
      }
      if (selectedTypes.contains(TYPE_TIME_ENTRY)) {
        for (TimeEntry entry :
            timeEntryRepository.findRecentByProjectIds(
                targetProjectIds, fromTime, toTime, perSourcePage)) {
          merged.add(toTimeEntryItem(entry));
        }
      }
      if (selectedTypes.contains(TYPE_COMMIT)) {
        for (RepositoryCommit commit :
            repositoryCommitRepository.findRecentByProjectIds(
                targetProjectIds, fromTime, toTime, perSourcePage)) {
          merged.add(toCommitItem(commit));
        }
      }
      if (selectedTypes.contains(TYPE_WIKI_UPDATED) && wikiPageRevisionRepository != null) {
        for (WikiPageRevision rev :
            wikiPageRevisionRepository.findForActivity(
                targetProjectIds, fromTime, toTime, perSourcePage)) {
          merged.add(toWikiUpdatedItem(rev));
        }
      }
    }
    if (selectedTypes.contains(TYPE_NEWS_CREATED) && newsRepository != null) {
      List<News> newsItems;
      if (projectId != null) {
        newsItems =
            newsRepository.findProjectNewsForActivity(
                targetProjectIds, fromTime, toTime, perSourcePage);
      } else if (targetProjectIds.isEmpty()) {
        newsItems = newsRepository.findGlobalNewsForActivity(fromTime, toTime, perSourcePage);
      } else {
        newsItems =
            newsRepository.findAccessibleAndGlobalNewsForActivity(
                targetProjectIds, fromTime, toTime, perSourcePage);
      }
      for (News news : newsItems) {
        merged.add(toNewsCreatedItem(news));
      }
    }

    merged.sort(ACTIVITY_COMPARATOR);
    boolean truncated = merged.size() > effectiveLimit;
    List<ActivityItem> resultItems =
        truncated ? new ArrayList<>(merged.subList(0, effectiveLimit)) : merged;

    return new ActivityResponse(
        today,
        effectiveFrom,
        effectiveTo,
        projectId,
        selectedTypes,
        effectiveLimit,
        truncated,
        resultItems);
  }

  private Set<Long> resolveAccessibleProjectIds(Long userId, Long projectId) {
    if (projectId != null) {
      Project project =
          projectRepository
              .findById(projectId)
              .orElseThrow(
                  () ->
                      new ResourceNotFoundException(
                          MessageResolver.msg("project.error.notFound", projectId)));
      authorizationService.requireProjectView(project, userId);
      return Set.of(project.getId());
    }
    return authorizationService.findAccessibleProjectIds(userId);
  }

  private ActivityItem toIssueCreatedItem(Issue issue) {
    OffsetDateTime occurredAt = issue.getCreatedAt();
    return new ActivityItem(
        TYPE_ISSUE_CREATED,
        MessageResolver.msg("activity.type.issueCreated"),
        issue.getId(),
        occurredAt,
        toJstDate(occurredAt),
        issue.getProject().getId(),
        issue.getProject().getName(),
        issue.getId(),
        "#" + issue.getId() + " " + issue.getSubject(),
        truncateSummary(issue.getDescription()),
        issue.getAuthor().getDisplayName());
  }

  private ActivityItem toIssueUpdatedItem(IssueJournal journal) {
    OffsetDateTime occurredAt = journal.getCreatedAt();
    Issue issue = journal.getIssue();
    String summary =
        journal.getNotes() != null && !journal.getNotes().isBlank()
            ? truncateSummary(journal.getNotes())
            : (journal.getDetails() != null && !journal.getDetails().isEmpty()
                ? MessageResolver.msg("activity.label.attrsUpdated", journal.getDetails().size())
                : null);
    return new ActivityItem(
        TYPE_ISSUE_UPDATED,
        MessageResolver.msg("activity.type.issueUpdated"),
        journal.getId(),
        occurredAt,
        toJstDate(occurredAt),
        issue.getProject().getId(),
        issue.getProject().getName(),
        issue.getId(),
        "#" + issue.getId() + " " + issue.getSubject(),
        summary,
        journal.getUser().getDisplayName());
  }

  private ActivityItem toTimeEntryItem(TimeEntry entry) {
    OffsetDateTime occurredAt = entry.getCreatedAt();
    String hoursStr = entry.getHours().setScale(2, RoundingMode.HALF_UP).toPlainString();
    String title =
        entry.getIssue() != null
            ? MessageResolver.msg(
                    "activity.label.hoursWithActivity", hoursStr, entry.getActivityName())
                + " #"
                + entry.getIssue().getId()
                + " "
                + entry.getIssue().getSubject()
            : MessageResolver.msg(
                "activity.label.hoursWithActivity", hoursStr, entry.getActivityName());
    return new ActivityItem(
        TYPE_TIME_ENTRY,
        MessageResolver.msg("activity.type.timeEntry"),
        entry.getId(),
        occurredAt,
        toJstDate(occurredAt),
        entry.getProject().getId(),
        entry.getProject().getName(),
        entry.getIssue() != null ? entry.getIssue().getId() : null,
        title,
        truncateSummary(entry.getComments()),
        entry.getUser().getDisplayName());
  }

  private ActivityItem toCommitItem(RepositoryCommit commit) {
    OffsetDateTime occurredAt = commit.getCommittedAt();
    Project project = commit.getRepository().getProject();
    String shortSha =
        commit.getCommitSha() != null && commit.getCommitSha().length() > 7
            ? commit.getCommitSha().substring(0, 7)
            : commit.getCommitSha();
    String firstLine = extractFirstLine(commit.getMessage());
    return new ActivityItem(
        TYPE_COMMIT,
        MessageResolver.msg("activity.type.commit"),
        commit.getId(),
        occurredAt,
        toJstDate(occurredAt),
        project.getId(),
        project.getName(),
        null,
        shortSha + " " + firstLine,
        truncateSummary(commit.getMessage()),
        commit.getAuthorName());
  }

  private ActivityItem toWikiUpdatedItem(WikiPageRevision rev) {
    OffsetDateTime occurredAt = rev.getCreatedAt();
    WikiPage page = rev.getWikiPage();
    Project project = page.getProject();
    String summary =
        rev.getChangeComment() != null && !rev.getChangeComment().isBlank()
            ? truncateSummary(rev.getChangeComment())
            : truncateSummary(rev.getContent());
    return new ActivityItem(
        TYPE_WIKI_UPDATED,
        MessageResolver.msg("activity.type.wikiUpdated"),
        rev.getId(),
        occurredAt,
        toJstDate(occurredAt),
        project.getId(),
        project.getName(),
        page.getId(),
        page.getTitle() + " (v" + rev.getVersion() + ")",
        summary,
        rev.getAuthor().getDisplayName());
  }

  private ActivityItem toNewsCreatedItem(News news) {
    OffsetDateTime occurredAt = news.getCreatedAt();
    Project project = news.getProject();
    String summary =
        news.getSummary() != null && !news.getSummary().isBlank()
            ? truncateSummary(news.getSummary())
            : truncateSummary(news.getContent());
    return new ActivityItem(
        TYPE_NEWS_CREATED,
        MessageResolver.msg("activity.type.newsCreated"),
        news.getId(),
        occurredAt,
        toJstDate(occurredAt),
        project != null ? project.getId() : null,
        project != null ? project.getName() : MessageResolver.msg("activity.label.systemGlobal"),
        null,
        news.getTitle(),
        summary,
        news.getAuthor().getDisplayName());
  }

  private LocalDate toJstDate(OffsetDateTime dt) {
    return dt.atZoneSameInstant(JST_ZONE).toLocalDate();
  }

  private int normalizeLimit(Integer requestedLimit) {
    if (requestedLimit == null) {
      return DEFAULT_LIMIT;
    }
    return Math.max(1, Math.min(MAX_LIMIT, requestedLimit));
  }

  private List<String> normalizeTypes(List<String> requestedTypes) {
    if (requestedTypes == null || requestedTypes.isEmpty()) {
      return ALL_TYPES;
    }
    List<String> valid =
        requestedTypes.stream()
            .filter(t -> t != null && ALL_TYPES.contains(t.trim().toUpperCase()))
            .map(t -> t.trim().toUpperCase())
            .distinct()
            .toList();
    return valid.isEmpty() ? ALL_TYPES : valid;
  }

  private String extractFirstLine(String text) {
    if (text == null || text.isBlank()) {
      return MessageResolver.msg("activity.label.noMessage");
    }
    String first = text.split("\\R", 2)[0].trim();
    return first.length() > 80 ? first.substring(0, 80) + "..." : first;
  }

  private String truncateSummary(String text) {
    if (text == null || text.isBlank()) {
      return null;
    }
    String normalized = text.replaceAll("\\s+", " ").trim();
    if (normalized.length() <= MAX_SUMMARY_LENGTH) {
      return normalized;
    }
    return normalized.substring(0, MAX_SUMMARY_LENGTH) + "...";
  }
}
