package org.parfait.prjmgr.backend.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.GanttHolidayItem;
import org.parfait.prjmgr.backend.dto.GanttIssueItem;
import org.parfait.prjmgr.backend.dto.GanttMilestoneItem;
import org.parfait.prjmgr.backend.dto.GanttResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.HolidayRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ガントチャート描画用データの検索・階層構築・期間算出を提供するサービス。 */
@Service
public class GanttService {

  /** 1 回のガントチャート描画で返却するチケット件数の最大上限。 */
  public static final int MAX_ITEMS = 500;

  /** limit 未指定時または不正値指定時に適用する既定の表示件数上限。 */
  public static final int DEFAULT_LIMIT = 100;

  /** 遅延判定・当日ラインの基準タイムゾーン（日本標準時）。 */
  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");

  /** 初期表示期間の開始日側余白日数。 */
  private static final long RANGE_PADDING_DAYS_BEFORE = 7L;

  /** 初期表示期間の終了日側余白日数。 */
  private static final long RANGE_PADDING_DAYS_AFTER = 14L;

  /** 同一階層内の既定ソート順（開始予定日昇順・null 末尾 → 期日昇順・null 末尾 → ID 昇順）。 */
  private static final Comparator<Issue> GANTT_ISSUE_COMPARATOR =
      Comparator.comparing(Issue::getStartDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Issue::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparing(Issue::getId);

  private final IssueRepository issueRepository;
  private final ProjectRepository projectRepository;
  private final VersionRepository versionRepository;
  private final HolidayRepository holidayRepository;
  private final AuthorizationService authorizationService;
  private final IssueService issueService;
  private final Clock clock;

  /**
   * 本番 DI 用コンストラクタ（JST システムクロックを使用）。
   *
   * @param issueRepository チケットリポジトリ
   * @param projectRepository プロジェクトリポジトリ
   * @param versionRepository バージョンリポジトリ
   * @param holidayRepository 祝日・休日リポジトリ
   * @param authorizationService 認可サービス
   * @param issueService チケット検索条件組み立て再利用元サービス
   */
  @Autowired
  public GanttService(
      IssueRepository issueRepository,
      ProjectRepository projectRepository,
      VersionRepository versionRepository,
      HolidayRepository holidayRepository,
      AuthorizationService authorizationService,
      IssueService issueService) {
    this(
        issueRepository,
        projectRepository,
        versionRepository,
        holidayRepository,
        authorizationService,
        issueService,
        Clock.system(JST_ZONE));
  }

  /**
   * テスト用に任意 {@link Clock} を注入可能なコンストラクタ。
   *
   * @param issueRepository チケットリポジトリ
   * @param projectRepository プロジェクトリポジトリ
   * @param versionRepository バージョンリポジトリ
   * @param holidayRepository 祝日・休日リポジトリ
   * @param authorizationService 認可サービス
   * @param issueService チケット検索条件組み立て再利用元サービス
   * @param clock 基準日算出用クロック
   */
  public GanttService(
      IssueRepository issueRepository,
      ProjectRepository projectRepository,
      VersionRepository versionRepository,
      HolidayRepository holidayRepository,
      AuthorizationService authorizationService,
      IssueService issueService,
      Clock clock) {
    this.issueRepository = issueRepository;
    this.projectRepository = projectRepository;
    this.versionRepository = versionRepository;
    this.holidayRepository = holidayRepository;
    this.authorizationService = authorizationService;
    this.issueService = issueService;
    this.clock = clock;
  }

  /** 閲覧権限および検索条件に基づきガントチャート描画データ一式を取得します（既定表示件数上限を適用）。 */
  @Transactional(readOnly = true)
  public GanttResponse getGanttData(
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      Boolean unassigned,
      Long versionId,
      String keyword,
      Long userId) {
    return getGanttData(
        projectId,
        statusId,
        openOnly,
        trackerId,
        priorityId,
        assigneeId,
        assigneeGroupId,
        unassignedGroup,
        unassigned,
        versionId,
        keyword,
        null,
        userId);
  }

  /**
   * 閲覧権限・検索条件および表示件数上限に基づきガントチャート描画データ一式を取得します。
   *
   * @param projectId プロジェクト ID（任意）
   * @param statusId ステータス ID（任意）
   * @param openOnly 未クローズのみ抽出する場合は true（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当者ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param unassigned 個人・グループとも未割り当てのみ抽出する場合は true（任意）
   * @param versionId バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param limit 表示件数上限（任意、未指定・1 未満は既定 100、500 超は 500 に正規化）
   * @param userId 実行ユーザー ID
   * @return ガントチャート描画データレスポンス
   */
  @Transactional(readOnly = true)
  public GanttResponse getGanttData(
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      Boolean unassigned,
      Long versionId,
      String keyword,
      Integer limit,
      Long userId) {
    // プロジェクトが明示指定された場合は存在確認および閲覧権限検証を厳密に行う
    if (projectId != null) {
      Project project =
          projectRepository
              .findById(projectId)
              .orElseThrow(
                  () ->
                      new ResourceNotFoundException(
                          MessageResolver.msg("project.error.notFound", projectId)));
      authorizationService.requireProjectView(project, userId);
    }

    int effectiveLimit = normalizeLimit(limit);

    Specification<Issue> spec =
        issueService.buildSearchSpecification(
            projectId,
            statusId,
            openOnly,
            trackerId,
            priorityId,
            assigneeId,
            assigneeGroupId,
            unassignedGroup,
            unassigned,
            versionId,
            keyword,
            userId);

    List<Issue> matchedIssues = new ArrayList<>(issueRepository.findAll(spec));
    matchedIssues.sort(GANTT_ISSUE_COMPARATOR);

    List<OrderedNode> orderedNodes = buildHierarchicalOrder(matchedIssues);
    int totalCount = orderedNodes.size();
    boolean truncated = totalCount > effectiveLimit;
    List<OrderedNode> visibleNodes =
        truncated ? orderedNodes.subList(0, effectiveLimit) : orderedNodes;

    // 上限切り詰め後の描画対象集合内で子チケットを持つ親 ID を再確定する
    Set<Long> parentIdsWithVisibleChildren = new HashSet<>();
    for (OrderedNode node : visibleNodes) {
      if (node.displayParentId() != null) {
        parentIdsWithVisibleChildren.add(node.displayParentId());
      }
    }

    LocalDate today = LocalDate.now(clock.withZone(JST_ZONE));
    List<GanttIssueItem> items = new ArrayList<>(visibleNodes.size());
    for (OrderedNode node : visibleNodes) {
      Issue issue = node.issue();
      boolean hasChildren = parentIdsWithVisibleChildren.contains(issue.getId());
      items.add(
          GanttIssueItem.from(issue, node.displayParentId(), node.depth(), hasChildren, today));
    }

    List<GanttMilestoneItem> milestones = findMilestones(projectId, versionId, visibleNodes);
    List<GanttHolidayItem> holidays =
        holidayRepository.findAllByOrderByHolidayDateAscIdAsc().stream()
            .map(GanttHolidayItem::from)
            .toList();
    DateRange range = computeInitialDateRange(items, milestones, today);

    return new GanttResponse(
        today,
        range.start(),
        range.end(),
        totalCount,
        effectiveLimit,
        truncated,
        items,
        milestones,
        holidays);
  }

  private int normalizeLimit(Integer limit) {
    if (limit == null || limit < 1) {
      return DEFAULT_LIMIT;
    }
    return Math.min(limit, MAX_ITEMS);
  }

  /**
   * 同一階層ソート済みのチケット一覧を親子階層順（親直下に子・孫を再帰配置）へ並べ替えます。
   *
   * <p>親が検索結果に含まれない子チケットはルート（depth=0, displayParentId=null）へ昇格し、自己参照・循環参照が存在する場合も安全に全件を 1 回ずつ出力します。
   *
   * @param sortedIssues 同一階層内の既定順序でソート済みの一覧
   * @return 階層順ノード一覧
   */
  private List<OrderedNode> buildHierarchicalOrder(List<Issue> sortedIssues) {
    Set<Long> matchedIds = new HashSet<>(sortedIssues.size());
    for (Issue issue : sortedIssues) {
      matchedIds.add(issue.getId());
    }

    Map<Long, List<Issue>> childrenByParentId = new HashMap<>();
    List<Issue> roots = new ArrayList<>();
    for (Issue issue : sortedIssues) {
      Long parentId = issue.getParent() != null ? issue.getParent().getId() : null;
      if (parentId == null || parentId.equals(issue.getId()) || !matchedIds.contains(parentId)) {
        roots.add(issue);
      } else {
        childrenByParentId.computeIfAbsent(parentId, k -> new ArrayList<>()).add(issue);
      }
    }

    List<OrderedNode> ordered = new ArrayList<>(sortedIssues.size());
    Set<Long> visited = new HashSet<>(sortedIssues.size());
    for (Issue root : roots) {
      if (!visited.contains(root.getId())) {
        appendSubtree(root, childrenByParentId, visited, ordered);
      }
    }
    // 循環参照のみで構成される孤立成分が残った場合も元のソート順先頭から安全に回収する
    for (Issue issue : sortedIssues) {
      if (!visited.contains(issue.getId())) {
        appendSubtree(issue, childrenByParentId, visited, ordered);
      }
    }
    return ordered;
  }

  /**
   * 起点チケットおよびその配下子孫を反復 DFS で出力リストへ追加します。
   *
   * @param root 起点チケット
   * @param childrenByParentId 親 ID から子一覧へのマップ
   * @param visited 訪問済み ID 集合
   * @param ordered 出力先リスト
   */
  private void appendSubtree(
      Issue root,
      Map<Long, List<Issue>> childrenByParentId,
      Set<Long> visited,
      List<OrderedNode> ordered) {
    Deque<OrderedNode> stack = new ArrayDeque<>();
    stack.push(new OrderedNode(root, null, 0));
    while (!stack.isEmpty()) {
      OrderedNode current = stack.pop();
      Long currentId = current.issue().getId();
      if (!visited.add(currentId)) {
        continue;
      }
      ordered.add(current);
      List<Issue> children = childrenByParentId.get(currentId);
      if (children == null || children.isEmpty()) {
        continue;
      }
      // スタックは LIFO のため逆順に積んで元のソート順（開始予定日昇順）を維持する
      for (int i = children.size() - 1; i >= 0; i--) {
        Issue child = children.get(i);
        if (!visited.contains(child.getId())) {
          stack.push(new OrderedNode(child, currentId, current.depth() + 1));
        }
      }
    }
  }

  /**
   * 表示対象となる期日設定済みバージョン（マイルストーン）一覧を抽出します。
   *
   * @param projectId 明示指定されたプロジェクト ID（任意）
   * @param versionId 明示指定されたバージョン ID（任意）
   * @param visibleNodes 描画対象のチケットノード一覧
   * @return 期日昇順のマイルストーン一覧
   */
  private List<GanttMilestoneItem> findMilestones(
      Long projectId, Long versionId, List<OrderedNode> visibleNodes) {
    List<Version> versions;
    if (projectId != null) {
      versions =
          versionRepository.findByProjectIdAndDueDateIsNotNullOrderByDueDateAscIdAsc(projectId);
    } else {
      Set<Long> visibleProjectIds = new LinkedHashSet<>();
      for (OrderedNode node : visibleNodes) {
        visibleProjectIds.add(node.issue().getProject().getId());
      }
      if (visibleProjectIds.isEmpty()) {
        return List.of();
      }
      versions =
          versionRepository.findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc(
              visibleProjectIds);
    }
    return versions.stream()
        .filter(v -> versionId == null || v.getId().equals(versionId))
        .map(GanttMilestoneItem::from)
        .toList();
  }

  /**
   * 描画対象チケットおよびマイルストーンの日付から初期表示期間（余白込み）を算出します。
   *
   * @param items 描画対象チケット一覧
   * @param milestones 描画対象マイルストーン一覧
   * @param today 基準日（JST 当日）
   * @return 初期表示期間の開始日・終了日
   */
  private DateRange computeInitialDateRange(
      List<GanttIssueItem> items, List<GanttMilestoneItem> milestones, LocalDate today) {
    LocalDate minDate = null;
    LocalDate maxDate = null;

    for (GanttIssueItem item : items) {
      minDate = min(minDate, item.startDate());
      minDate = min(minDate, item.dueDate());
      minDate = min(minDate, item.actualStartDate());
      minDate = min(minDate, item.actualEndDate());

      maxDate = max(maxDate, item.startDate());
      maxDate = max(maxDate, item.dueDate());
      maxDate = max(maxDate, item.actualStartDate());
      maxDate = max(maxDate, item.actualEndDate());

      // 未クローズかつ実績開始日のみ設定済みの進行中タスクは JST 当日までを実績描画範囲に含める
      if (item.actualStartDate() != null && item.actualEndDate() == null && !item.closed()) {
        LocalDate ongoingEnd =
            item.actualStartDate().isAfter(today) ? item.actualStartDate() : today;
        minDate = min(minDate, ongoingEnd);
        maxDate = max(maxDate, ongoingEnd);
      }
    }

    for (GanttMilestoneItem milestone : milestones) {
      minDate = min(minDate, milestone.dueDate());
      maxDate = max(maxDate, milestone.dueDate());
    }

    if (minDate == null || maxDate == null) {
      return new DateRange(today.minusMonths(1), today.plusMonths(1));
    }
    return new DateRange(
        minDate.minusDays(RANGE_PADDING_DAYS_BEFORE), maxDate.plusDays(RANGE_PADDING_DAYS_AFTER));
  }

  private LocalDate min(LocalDate current, LocalDate candidate) {
    if (candidate == null) {
      return current;
    }
    return (current == null || candidate.isBefore(current)) ? candidate : current;
  }

  private LocalDate max(LocalDate current, LocalDate candidate) {
    if (candidate == null) {
      return current;
    }
    return (current == null || candidate.isAfter(current)) ? candidate : current;
  }

  private record OrderedNode(Issue issue, Long displayParentId, int depth) {}

  private record DateRange(LocalDate start, LocalDate end) {}
}
