package org.parfait.prjmgr.backend.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.RoadmapIssueItem;
import org.parfait.prjmgr.backend.dto.RoadmapResponse;
import org.parfait.prjmgr.backend.dto.RoadmapVersionItem;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.TimeEntryRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** プロジェクト単位のロードマップ（バージョン別進捗・達成状況・工数予実）を集約するサービス。 */
@Service
public class RoadmapService {

  /** バージョン未設定の未完了チケット一覧の最大表示件数。 */
  public static final int UNASSIGNED_ISSUE_LIMIT = 10;

  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");
  private static final String VERSION_STATUS_CLOSED = "CLOSED";

  /** バージョン並び順（期日昇順・null 末尾 → バージョン名昇順 → ID 昇順）。 */
  private static final Comparator<Version> VERSION_COMPARATOR =
      Comparator.comparing(Version::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Version::getName, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Version::getId);

  /** バージョン配下チケット並び順（未完了→完了→却下 → 期日昇順・null 末尾 → ID 昇順）。 */
  private static final Comparator<Issue> VERSION_ISSUE_COMPARATOR =
      Comparator.comparingInt(RoadmapService::issueStatusGroupOrder)
          .thenComparing(Issue::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Issue::getId);

  /** バージョン未設定未完了チケット並び順（期日昇順・null 末尾 → 更新日時降順 → ID 降順）。 */
  private static final Comparator<Issue> UNASSIGNED_ISSUE_COMPARATOR =
      Comparator.comparing(Issue::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Issue::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
          .thenComparing(Issue::getId, Comparator.reverseOrder());

  private final ProjectRepository projectRepository;
  private final VersionRepository versionRepository;
  private final IssueRepository issueRepository;
  private final TimeEntryRepository timeEntryRepository;
  private final AuthorizationService authorizationService;
  private final Clock clock;

  /**
   * 本番 DI 用コンストラクタ（JST システムクロックを使用）。
   *
   * @param projectRepository プロジェクトリポジトリ
   * @param versionRepository バージョンリポジトリ
   * @param issueRepository チケットリポジトリ
   * @param timeEntryRepository 工数リポジトリ
   * @param authorizationService 認可サービス
   */
  @Autowired
  public RoadmapService(
      ProjectRepository projectRepository,
      VersionRepository versionRepository,
      IssueRepository issueRepository,
      TimeEntryRepository timeEntryRepository,
      AuthorizationService authorizationService) {
    this(
        projectRepository,
        versionRepository,
        issueRepository,
        timeEntryRepository,
        authorizationService,
        Clock.system(JST_ZONE));
  }

  /**
   * テスト用に任意 {@link Clock} を注入可能なコンストラクタ。
   *
   * @param projectRepository プロジェクトリポジトリ
   * @param versionRepository バージョンリポジトリ
   * @param issueRepository チケットリポジトリ
   * @param timeEntryRepository 工数リポジトリ
   * @param authorizationService 認可サービス
   * @param clock 基準日算出用クロック
   */
  public RoadmapService(
      ProjectRepository projectRepository,
      VersionRepository versionRepository,
      IssueRepository issueRepository,
      TimeEntryRepository timeEntryRepository,
      AuthorizationService authorizationService,
      Clock clock) {
    this.projectRepository = projectRepository;
    this.versionRepository = versionRepository;
    this.issueRepository = issueRepository;
    this.timeEntryRepository = timeEntryRepository;
    this.authorizationService = authorizationService;
    this.clock = clock;
  }

  /**
   * 指定プロジェクトのロードマップ集約データを取得します。
   *
   * @param projectId プロジェクト ID
   * @param userId ログインユーザー ID
   * @param includeClosed 完了済み（CLOSED）バージョンを含めるか
   * @param trackerId トラッカー絞り込み ID（任意）
   * @return ロードマップ集約レスポンス
   */
  @Transactional(readOnly = true)
  public RoadmapResponse getRoadmap(
      Long projectId, Long userId, boolean includeClosed, Long trackerId) {
    Project project =
        projectRepository
            .findById(projectId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("project.error.notFound", projectId)));
    authorizationService.requireProjectView(project, userId);

    LocalDate today = LocalDate.now(clock.withZone(JST_ZONE));

    // 1. バージョン一覧を取得し、完了済みフィルタ・並び順を適用
    List<Version> versions =
        versionRepository.findByProjectIdOrderByDueDateAscIdAsc(projectId).stream()
            .filter(v -> includeClosed || !VERSION_STATUS_CLOSED.equalsIgnoreCase(v.getStatus()))
            .sorted(VERSION_COMPARATOR)
            .toList();

    // 2. 対象プロジェクト（および指定トラッカー）の全チケットを一括取得
    Specification<Issue> issueSpec =
        (root, query, cb) -> cb.equal(root.get("project").get("id"), projectId);
    if (trackerId != null) {
      issueSpec =
          issueSpec.and((root, query, cb) -> cb.equal(root.get("tracker").get("id"), trackerId));
    }
    List<Issue> allIssues = issueRepository.findAll(issueSpec);

    // 3. 対象チケット群の実績工数を 1 クエリで一括集計（N+1 回避）
    Map<Long, BigDecimal> spentByIssueId = fetchSpentHoursByIssueId(allIssues);

    // 4. バージョン ID ごとにグルーピングし、未設定の未完了チケットも抽出
    Map<Long, List<Issue>> issuesByVersionId = new HashMap<>();
    List<Issue> unassignedOpenAll = new ArrayList<>();
    for (Issue issue : allIssues) {
      if (issue.getVersion() != null) {
        issuesByVersionId
            .computeIfAbsent(issue.getVersion().getId(), k -> new ArrayList<>())
            .add(issue);
      } else if (!issue.getStatus().isClosed()) {
        unassignedOpenAll.add(issue);
      }
    }

    // 5. 各バージョンの進捗率・件数・工数予実を集計
    List<RoadmapVersionItem> versionItems = new ArrayList<>(versions.size());
    for (Version version : versions) {
      List<Issue> versionIssues =
          new ArrayList<>(issuesByVersionId.getOrDefault(version.getId(), List.of()));
      versionIssues.sort(VERSION_ISSUE_COMPARATOR);
      versionItems.add(buildVersionItem(version, versionIssues, spentByIssueId, today));
    }

    // 6. バージョン未設定の未完了チケット（総件数＋上位 10 件）
    unassignedOpenAll.sort(UNASSIGNED_ISSUE_COMPARATOR);
    int unassignedLimit = Math.min(unassignedOpenAll.size(), UNASSIGNED_ISSUE_LIMIT);
    List<RoadmapIssueItem> unassignedItems = new ArrayList<>(unassignedLimit);
    for (int i = 0; i < unassignedLimit; i++) {
      Issue issue = unassignedOpenAll.get(i);
      unassignedItems.add(
          RoadmapIssueItem.from(
              issue, spentByIssueId.getOrDefault(issue.getId(), BigDecimal.ZERO), today));
    }

    boolean canManageVersions =
        authorizationService.hasProjectPermission(projectId, userId, "PROJECT_MANAGE");

    return new RoadmapResponse(
        project.getId(),
        project.getIdentifier(),
        project.getName(),
        today,
        includeClosed,
        trackerId,
        versionItems,
        unassignedOpenAll.size(),
        unassignedItems,
        canManageVersions);
  }

  private Map<Long, BigDecimal> fetchSpentHoursByIssueId(List<Issue> issues) {
    if (issues.isEmpty()) {
      return Map.of();
    }
    List<Long> issueIds = issues.stream().map(Issue::getId).toList();
    List<Object[]> rows = timeEntryRepository.sumHoursByIssueIdIn(issueIds);
    Map<Long, BigDecimal> map = new HashMap<>();
    for (Object[] row : rows) {
      if (row[0] != null) {
        Long issueId = ((Number) row[0]).longValue();
        BigDecimal hours =
            row[1] instanceof BigDecimal bd
                ? bd
                : row[1] != null ? new BigDecimal(row[1].toString()) : BigDecimal.ZERO;
        map.put(issueId, hours);
      }
    }
    return map;
  }

  private RoadmapVersionItem buildVersionItem(
      Version version,
      List<Issue> versionIssues,
      Map<Long, BigDecimal> spentByIssueId,
      LocalDate today) {
    // BUG-M6: 同一バージョンかつ非却下の集計対象内に子が存在する親のみ二重計上除外とする
    Set<Long> parentIdsInVersion = new HashSet<>();
    for (Issue issue : versionIssues) {
      if (issue.getParent() != null
          && !IssueStatusNames.REJECTED.equals(issue.getStatus().getName())) {
        parentIdsInVersion.add(issue.getParent().getId());
      }
    }
    int closedCount = 0;
    int openCount = 0;
    int rejectedCount = 0;
    long progressSum = 0;
    BigDecimal estimatedTotal = BigDecimal.ZERO;
    BigDecimal spentTotal = BigDecimal.ZERO;
    List<RoadmapIssueItem> issueItems = new ArrayList<>(versionIssues.size());

    for (Issue issue : versionIssues) {
      BigDecimal spent = spentByIssueId.getOrDefault(issue.getId(), BigDecimal.ZERO);
      RoadmapIssueItem item = RoadmapIssueItem.from(issue, spent, today);
      issueItems.add(item);

      if (item.rejected()) {
        // 却下ステータスは進捗率・件数・工数集計から除外し、参考件数のみ計上する
        rejectedCount++;
        continue;
      }
      if (item.closed()) {
        closedCount++;
        progressSum += 100L;
      } else {
        openCount++;
        progressSum += Math.max(0, Math.min(100, item.doneRatio()));
      }
      if (issue.getEstimatedHours() != null && !parentIdsInVersion.contains(issue.getId())) {
        estimatedTotal = estimatedTotal.add(issue.getEstimatedHours());
      }
      spentTotal = spentTotal.add(spent);
    }

    int totalCount = closedCount + openCount;
    int progressRate =
        totalCount == 0
            ? 0
            : BigDecimal.valueOf(progressSum)
                .divide(BigDecimal.valueOf(totalCount), 0, RoundingMode.HALF_UP)
                .intValue();

    BigDecimal normalizedEstimated = estimatedTotal.setScale(2, RoundingMode.HALF_UP);
    BigDecimal normalizedSpent = spentTotal.setScale(2, RoundingMode.HALF_UP);
    boolean overBudget =
        normalizedEstimated.compareTo(BigDecimal.ZERO) > 0
            && normalizedSpent.compareTo(normalizedEstimated) > 0;

    boolean overdue =
        !VERSION_STATUS_CLOSED.equalsIgnoreCase(version.getStatus())
            && version.getDueDate() != null
            && version.getDueDate().isBefore(today)
            && openCount > 0;

    return new RoadmapVersionItem(
        version.getId(),
        version.getName(),
        version.getDescription(),
        version.getDueDate(),
        version.getStatus(),
        overdue,
        totalCount,
        closedCount,
        openCount,
        rejectedCount,
        progressRate,
        normalizedEstimated,
        normalizedSpent,
        overBudget,
        issueItems);
  }

  private static int issueStatusGroupOrder(Issue issue) {
    if (RoadmapIssueItem.STATUS_REJECTED.equals(issue.getStatus().getName())) {
      return 2;
    }
    return issue.getStatus().isClosed() ? 1 : 0;
  }
}
