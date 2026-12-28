package org.parfait.prjmgr.backend.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.IssueRequest;
import org.parfait.prjmgr.backend.dto.IssueResponse;
import org.parfait.prjmgr.backend.dto.KanbanCardItem;
import org.parfait.prjmgr.backend.dto.KanbanColumn;
import org.parfait.prjmgr.backend.dto.KanbanMoveResponse;
import org.parfait.prjmgr.backend.dto.KanbanResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** カンバンボード描画用データの集約およびカード移動によるステータス更新を提供するサービス。 */
@Service
public class KanbanService {

  /** 1 回のカンバンボード描画で返却するチケット件数の最大上限。 */
  public static final int MAX_ITEMS = 500;

  /** limit 未指定または不正値時に適用する既定の表示件数上限。 */
  public static final int DEFAULT_LIMIT = 500;

  /** 遅延判定の基準タイムゾーン（日本標準時）。 */
  private static final ZoneId JST_ZONE = ZoneId.of("Asia/Tokyo");

  /** 同一列内のカード並び順（期日昇順・null 末尾 → 優先度表示順昇順 → 更新日時降順 → ID 昇順）。 */
  private static final Comparator<Issue> KANBAN_CARD_COMPARATOR =
      Comparator.comparing(Issue::getDueDate, Comparator.nullsLast(Comparator.naturalOrder()))
          .thenComparingInt(issue -> issue.getPriority().getDisplayOrder())
          .thenComparing(Issue::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
          .thenComparing(Issue::getId);

  private final IssueRepository issueRepository;
  private final IssueStatusRepository issueStatusRepository;
  private final ProjectRepository projectRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final AuthorizationService authorizationService;
  private final IssueService issueService;
  private final Clock clock;

  /**
   * 本番 DI 用コンストラクタ（JST システムクロックを使用）。
   *
   * @param issueRepository チケットリポジトリ
   * @param issueStatusRepository ステータスリポジトリ
   * @param projectRepository プロジェクトリポジトリ
   * @param projectMemberRepository プロジェクトメンバーリポジトリ
   * @param authorizationService 認可サービス
   * @param issueService チケット検索・更新再利用元サービス
   */
  @Autowired
  public KanbanService(
      IssueRepository issueRepository,
      IssueStatusRepository issueStatusRepository,
      ProjectRepository projectRepository,
      ProjectMemberRepository projectMemberRepository,
      AuthorizationService authorizationService,
      IssueService issueService) {
    this(
        issueRepository,
        issueStatusRepository,
        projectRepository,
        projectMemberRepository,
        authorizationService,
        issueService,
        Clock.system(JST_ZONE));
  }

  /**
   * テスト用に任意 {@link Clock} を注入可能なコンストラクタ。
   *
   * @param issueRepository チケットリポジトリ
   * @param issueStatusRepository ステータスリポジトリ
   * @param projectRepository プロジェクトリポジトリ
   * @param projectMemberRepository プロジェクトメンバーリポジトリ
   * @param authorizationService 認可サービス
   * @param issueService チケット検索・更新再利用元サービス
   * @param clock 基準日算出用クロック
   */
  public KanbanService(
      IssueRepository issueRepository,
      IssueStatusRepository issueStatusRepository,
      ProjectRepository projectRepository,
      ProjectMemberRepository projectMemberRepository,
      AuthorizationService authorizationService,
      IssueService issueService,
      Clock clock) {
    this.issueRepository = issueRepository;
    this.issueStatusRepository = issueStatusRepository;
    this.projectRepository = projectRepository;
    this.projectMemberRepository = projectMemberRepository;
    this.authorizationService = authorizationService;
    this.issueService = issueService;
    this.clock = clock;
  }

  /**
   * 指定された検索条件およびクローズ済み列表示設定に基づきカンバンボードデータ一式を取得します。
   *
   * @param projectId プロジェクト ID（任意）
   * @param trackerId トラッカー ID（任意）
   * @param priorityId 優先度 ID（任意）
   * @param assigneeId 担当ユーザー ID（任意）
   * @param assigneeGroupId 担当グループ ID（任意）
   * @param unassigned 個人・グループとも未割り当てのみ抽出する場合は true（任意）
   * @param versionId 対象バージョン ID（任意）
   * @param keyword 検索キーワード（任意）
   * @param includeClosed クローズ済みステータス列を含める場合は true（未指定時は true）
   * @param limit 表示上限件数（任意、既定・最大 500）
   * @param userId 実行ユーザー ID
   * @return カンバンボード描画データレスポンス
   */
  @Transactional(readOnly = true)
  public KanbanResponse getKanbanBoard(
      Long projectId,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassigned,
      Long versionId,
      String keyword,
      Boolean includeClosed,
      Integer limit,
      Long userId) {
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

    boolean effectiveIncludeClosed = includeClosed == null || includeClosed;
    int effectiveLimit = normalizeLimit(limit);
    LocalDate today = LocalDate.now(clock.withZone(JST_ZONE));

    // ステータスマスタの表示順に従ってカンバン列の枠を構築する
    List<IssueStatus> allStatuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    List<IssueStatus> targetStatuses =
        effectiveIncludeClosed
            ? allStatuses
            : allStatuses.stream().filter(status -> !status.isClosed()).toList();

    Boolean openOnly = effectiveIncludeClosed ? null : Boolean.TRUE;
    Specification<Issue> spec =
        issueService.buildSearchSpecification(
            projectId,
            null,
            openOnly,
            trackerId,
            priorityId,
            assigneeId,
            assigneeGroupId,
            null,
            unassigned,
            versionId,
            keyword,
            userId);

    List<Issue> matchedIssues = new ArrayList<>(issueRepository.findAll(spec));
    matchedIssues.sort(KANBAN_CARD_COMPARATOR);

    int totalCount = matchedIssues.size();
    boolean truncated = totalCount > effectiveLimit;
    List<Issue> visibleIssues =
        truncated ? matchedIssues.subList(0, effectiveLimit) : matchedIssues;

    // 子チケット有無を 1 クエリで一括判定し N+1 クエリを防止する
    Set<Long> parentIdsWithChildren = Set.of();
    if (!visibleIssues.isEmpty()) {
      List<Long> visibleIds = visibleIssues.stream().map(Issue::getId).toList();
      parentIdsWithChildren = new HashSet<>(issueRepository.findParentIdsWithChildren(visibleIds));
    }

    // 編集権限を 1 回だけ解決して各カードへ O(1) で付与する
    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    Set<Long> editableProjectIds = isAdmin ? Set.of() : findEditableProjectIds(userId);

    Map<Long, List<KanbanCardItem>> cardsByStatusId = new LinkedHashMap<>();
    for (IssueStatus status : targetStatuses) {
      cardsByStatusId.put(status.getId(), new ArrayList<>());
    }
    for (Issue issue : visibleIssues) {
      Long statusId = issue.getStatus().getId();
      List<KanbanCardItem> bucket = cardsByStatusId.get(statusId);
      if (bucket == null) {
        continue;
      }
      boolean hasChildren = parentIdsWithChildren.contains(issue.getId());
      boolean editable = isAdmin || editableProjectIds.contains(issue.getProject().getId());
      bucket.add(KanbanCardItem.from(issue, today, hasChildren, editable));
    }

    List<KanbanColumn> columns = new ArrayList<>(targetStatuses.size());
    for (IssueStatus status : targetStatuses) {
      List<KanbanCardItem> cards = cardsByStatusId.getOrDefault(status.getId(), List.of());
      columns.add(
          new KanbanColumn(
              status.getId(),
              status.getName(),
              status.isClosed(),
              cards.size(),
              List.copyOf(cards)));
    }

    return new KanbanResponse(
        today, effectiveIncludeClosed, totalCount, effectiveLimit, truncated, List.copyOf(columns));
  }

  /**
   * カンバンボードからチケットのステータスを移動（更新）します。
   *
   * <p>既存の {@link IssueService#updateIssue} を再利用することで、変更履歴記録・実績開始／完了日の自動入力・親チケット自動集計を
   * 既存個別編集と完全に同一のルールで適用します。
   *
   * @param issueId 対象チケット ID
   * @param targetStatusId 移動先ステータス ID
   * @param userId 実行ユーザー ID
   * @return ステータス移動結果
   */
  @Transactional
  public KanbanMoveResponse moveIssueStatus(Long issueId, Long targetStatusId, Long userId) {
    Issue issue =
        issueRepository
            .findById(issueId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("issue.error.notFound", issueId)));

    authorizationService.requireProjectPermission(issue.getProject().getId(), userId, "ISSUE_EDIT");

    issueStatusRepository
        .findById(targetStatusId)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(
                    MessageResolver.msg("issue.error.statusNotFound", targetStatusId)));

    LocalDate today = LocalDate.now(clock.withZone(JST_ZONE));

    // 同一ステータスへの移動は不要な更新および空履歴を防ぐため無変更として返却する
    if (issue.getStatus().getId().equals(targetStatusId)) {
      boolean overdue =
          !issue.getStatus().isClosed()
              && issue.getDueDate() != null
              && issue.getDueDate().isBefore(today);
      return new KanbanMoveResponse(
          issue.getId(),
          issue.getStatus().getId(),
          issue.getStatus().getName(),
          issue.getStatus().isClosed(),
          issue.getDoneRatio(),
          overdue,
          false,
          false);
    }

    // 子チケットを持つ親チケットは自動集計対象のため直接ステータス変更を禁止する
    if (issueRepository.existsByParentId(issueId)) {
      throw new IllegalArgumentException(
          MessageResolver.msg("issue.error.kanbanParentStatusLocked"));
    }

    IssueRequest updateRequest =
        new IssueRequest(
            issue.getProject().getId(),
            issue.getTracker().getId(),
            targetStatusId,
            issue.getPriority().getId(),
            issue.getParent() != null ? issue.getParent().getId() : null,
            issue.getVersion() != null ? issue.getVersion().getId() : null,
            issue.getSubject(),
            issue.getDescription(),
            issue.getAssignee() != null ? issue.getAssignee().getId() : null,
            issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getId() : null,
            issue.getStartDate(),
            issue.getDueDate(),
            issue.getActualStartDate(),
            issue.getActualEndDate(),
            issue.getEstimatedHours(),
            issue.getDoneRatio(),
            null);

    IssueResponse updated = issueService.updateIssue(issueId, updateRequest, userId);
    boolean overdue =
        !updated.closed() && updated.dueDate() != null && updated.dueDate().isBefore(today);
    boolean parentRefreshRequired = updated.parentId() != null;

    return new KanbanMoveResponse(
        updated.id(),
        updated.statusId(),
        updated.statusName(),
        updated.closed(),
        updated.doneRatio(),
        overdue,
        true,
        parentRefreshRequired);
  }

  private Set<Long> findEditableProjectIds(Long userId) {
    Set<Long> editableIds = new HashSet<>();
    for (ProjectMember member : projectMemberRepository.findByUserId(userId)) {
      boolean canEdit =
          member.getRoles().stream().anyMatch(role -> role.getPermissions().contains("ISSUE_EDIT"));
      if (canEdit) {
        editableIds.add(member.getProject().getId());
      }
    }
    return editableIds;
  }

  private int normalizeLimit(Integer limit) {
    if (limit == null || limit < 1) {
      return DEFAULT_LIMIT;
    }
    return Math.min(limit, MAX_ITEMS);
  }
}
