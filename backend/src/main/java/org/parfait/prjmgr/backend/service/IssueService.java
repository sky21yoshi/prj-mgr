package org.parfait.prjmgr.backend.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.IssueJournalRequest;
import org.parfait.prjmgr.backend.dto.IssueJournalResponse;
import org.parfait.prjmgr.backend.dto.IssueRelationRequest;
import org.parfait.prjmgr.backend.dto.IssueRelationResponse;
import org.parfait.prjmgr.backend.dto.IssueRequest;
import org.parfait.prjmgr.backend.dto.IssueResponse;
import org.parfait.prjmgr.backend.dto.IssueWatcherResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueRelation;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.IssueWatcher;
import org.parfait.prjmgr.backend.entity.IssueWatcherId;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ConflictException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueAttachmentRepository;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRelationRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.IssueWatcherRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserGroupRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** チケット・履歴・関連・ウォッチャー管理のビジネスロジックを提供するサービス。 */
@Service
public class IssueService {

  private static final Logger log = LoggerFactory.getLogger(IssueService.class);

  private final IssueRepository issueRepository;
  private final ProjectRepository projectRepository;
  private final TrackerRepository trackerRepository;
  private final IssueStatusRepository issueStatusRepository;
  private final PriorityRepository priorityRepository;
  private final VersionRepository versionRepository;
  private final UserRepository userRepository;
  private final UserGroupRepository userGroupRepository;
  private final IssueJournalRepository issueJournalRepository;
  private final IssueAttachmentRepository issueAttachmentRepository;
  private final IssueRelationRepository issueRelationRepository;
  private final IssueWatcherRepository issueWatcherRepository;
  private final AuthorizationService authorizationService;
  private final IssueRollupService issueRollupService;
  private final IssueJournalFormatterService issueJournalFormatterService;
  private final IssueActualDateService issueActualDateService;

  public IssueService(
      IssueRepository issueRepository,
      ProjectRepository projectRepository,
      TrackerRepository trackerRepository,
      IssueStatusRepository issueStatusRepository,
      PriorityRepository priorityRepository,
      VersionRepository versionRepository,
      UserRepository userRepository,
      UserGroupRepository userGroupRepository,
      IssueJournalRepository issueJournalRepository,
      IssueAttachmentRepository issueAttachmentRepository,
      IssueRelationRepository issueRelationRepository,
      IssueWatcherRepository issueWatcherRepository,
      AuthorizationService authorizationService,
      IssueRollupService issueRollupService,
      IssueJournalFormatterService issueJournalFormatterService,
      IssueActualDateService issueActualDateService) {
    this.issueRepository = issueRepository;
    this.projectRepository = projectRepository;
    this.trackerRepository = trackerRepository;
    this.issueStatusRepository = issueStatusRepository;
    this.priorityRepository = priorityRepository;
    this.versionRepository = versionRepository;
    this.userRepository = userRepository;
    this.userGroupRepository = userGroupRepository;
    this.issueJournalRepository = issueJournalRepository;
    this.issueAttachmentRepository = issueAttachmentRepository;
    this.issueRelationRepository = issueRelationRepository;
    this.issueWatcherRepository = issueWatcherRepository;
    this.authorizationService = authorizationService;
    this.issueRollupService = issueRollupService;
    this.issueJournalFormatterService = issueJournalFormatterService;
    this.issueActualDateService = issueActualDateService;
  }

  /**
   * 閲覧権限および任意指定の検索条件でチケット一覧をページング検索します。
   *
   * @param projectId プロジェクトID（任意）
   * @param statusId ステータスID（任意）
   * @param openOnly 未クローズのチケットのみ抽出する場合は true（任意）
   * @param trackerId トラッカーID（任意）
   * @param priorityId 優先度ID（任意）
   * @param assigneeId 担当者ID（任意）
   * @param assigneeGroupId 担当グループID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param versionId バージョンID（任意）
   * @param keyword 件名・説明の部分一致キーワード（任意）
   * @param userId 検索実行ユーザーのID
   * @param pageable ページング情報
   * @return 条件に一致するチケットページ
   */
  @Transactional(readOnly = true)
  public Page<IssueResponse> searchIssues(
      Long projectId,
      Long statusId,
      Boolean openOnly,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long assigneeGroupId,
      Boolean unassignedGroup,
      Long versionId,
      String keyword,
      Long userId,
      Pageable pageable) {
    return searchIssues(
        projectId,
        statusId,
        openOnly,
        trackerId,
        priorityId,
        assigneeId,
        assigneeGroupId,
        unassignedGroup,
        null,
        versionId,
        keyword,
        userId,
        pageable);
  }

  /**
   * 閲覧権限および任意指定の検索条件（統合「未割り当て」条件を含む）でチケット一覧をページング検索します。
   *
   * @param projectId プロジェクトID（任意）
   * @param statusId ステータスID（任意）
   * @param openOnly 未クローズのチケットのみ抽出する場合は true（任意）
   * @param trackerId トラッカーID（任意）
   * @param priorityId 優先度ID（任意）
   * @param assigneeId 担当者ID（任意）
   * @param assigneeGroupId 担当グループID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param unassigned 個人ユーザー・担当グループのいずれも未設定のチケットのみ抽出する場合は true（任意）
   * @param versionId バージョンID（任意）
   * @param keyword 件名・説明の部分一致キーワード（任意）
   * @param userId 検索実行ユーザーのID
   * @param pageable ページング情報
   * @return 条件に一致するチケットページ
   */
  @Transactional(readOnly = true)
  public Page<IssueResponse> searchIssues(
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
      Long userId,
      Pageable pageable) {
    return searchIssues(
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
        userId,
        pageable);
  }

  /**
   * 閲覧権限および任意指定の検索条件（統合「未割り当て」・親子階層並べ替え条件を含む）でチケット一覧をページング検索します。
   *
   * @param projectId プロジェクトID（任意）
   * @param statusId ステータスID（任意）
   * @param openOnly 未クローズのチケットのみ抽出する場合は true（任意）
   * @param trackerId トラッカーID（任意）
   * @param priorityId 優先度ID（任意）
   * @param assigneeId 担当者ID（任意）
   * @param assigneeGroupId 担当グループID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param unassigned 個人ユーザー・担当グループのいずれも未設定のチケットのみ抽出する場合は true（任意）
   * @param versionId バージョンID（任意）
   * @param keyword 件名・説明の部分一致キーワード（任意）
   * @param hierarchical 親子階層順で並べ替える場合は true（任意、既定 false）
   * @param userId 検索実行ユーザーのID
   * @param pageable ページング情報
   * @return 条件に一致するチケットページ
   */
  @Transactional(readOnly = true)
  public Page<IssueResponse> searchIssues(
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
      Boolean hierarchical,
      Long userId,
      Pageable pageable) {
    Specification<Issue> spec =
        buildSearchSpecification(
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
    if (!Boolean.TRUE.equals(hierarchical)) {
      return issueRepository.findAll(spec, pageable).map(IssueResponse::from);
    }

    // フィルタ結果全体を「更新日時降順・同値時 ID 降順」で取得し、親子階層順に並べ替えてからページングする
    Sort hierarchySort = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
    List<Issue> matchedIssues = issueRepository.findAll(spec, hierarchySort);
    List<IssueResponse> hierarchicalResponses = buildHierarchicalIssueResponses(matchedIssues);
    if (pageable.isUnpaged()) {
      return new PageImpl<>(hierarchicalResponses);
    }
    int total = hierarchicalResponses.size();
    int start = (int) Math.min(pageable.getOffset(), total);
    int end = Math.min(start + pageable.getPageSize(), total);
    return new PageImpl<>(hierarchicalResponses.subList(start, end), pageable, total);
  }

  /**
   * 閲覧権限および任意指定の検索条件からチケット検索用の動的 {@link Specification} を組み立てます。
   *
   * <p>チケット一覧検索およびガントチャートデータ取得の双方から共通利用されます。
   *
   * @param projectId プロジェクトID（任意）
   * @param statusId ステータスID（任意）
   * @param openOnly 未クローズのチケットのみ抽出する場合は true（任意）
   * @param trackerId トラッカーID（任意）
   * @param priorityId 優先度ID（任意）
   * @param assigneeId 担当者ID（任意）
   * @param assigneeGroupId 担当グループID（任意）
   * @param unassignedGroup 担当グループ未設定のみ抽出する場合は true（任意）
   * @param unassigned 個人ユーザー・担当グループのいずれも未設定のチケットのみ抽出する場合は true（任意）
   * @param versionId バージョンID（任意）
   * @param keyword 件名・説明の部分一致キーワード（任意）
   * @param userId 検索実行ユーザーのID
   * @return 組み立てられた動的検索 Specification
   */
  Specification<Issue> buildSearchSpecification(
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
    // 初期述語を常に真とし、条件ごとに AND 結合して動的 Specification を組み立てる
    Specification<Issue> spec = (root, query, cb) -> cb.conjunction();
    if (!authorizationService.isSystemAdmin(userId)) {
      List<Long> memberProjectIds = authorizationService.findMemberProjectIds(userId);
      // 非管理者は公開プロジェクトまたは所属プロジェクトのチケットのみ参照可能
      // 所属プロジェクトが 0 件の場合は空の IN 句による SQL エラーを防ぐため公開判定のみ行う
      spec =
          spec.and(
              (root, query, cb) ->
                  memberProjectIds.isEmpty()
                      ? cb.isTrue(root.get("project").get("publicProject"))
                      : cb.or(
                          cb.isTrue(root.get("project").get("publicProject")),
                          root.get("project").get("id").in(memberProjectIds)));
    }
    if (projectId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("project").get("id"), projectId));
    }
    if (statusId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("status").get("id"), statusId));
    }
    if (Boolean.TRUE.equals(openOnly)) {
      // ステータス名称ではなくマスタの is_closed 属性に基づき未クローズのみを動的に抽出する
      spec = spec.and((root, query, cb) -> cb.isFalse(root.get("status").get("closed")));
    }
    if (trackerId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("tracker").get("id"), trackerId));
    }
    if (priorityId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("priority").get("id"), priorityId));
    }
    if (Boolean.TRUE.equals(unassigned)) {
      spec =
          spec.and(
              (root, query, cb) ->
                  cb.and(cb.isNull(root.get("assignee")), cb.isNull(root.get("assigneeGroup"))));
    } else {
      if (assigneeId != null) {
        spec = spec.and((root, query, cb) -> cb.equal(root.get("assignee").get("id"), assigneeId));
      }
      if (Boolean.TRUE.equals(unassignedGroup)) {
        spec = spec.and((root, query, cb) -> cb.isNull(root.get("assigneeGroup")));
      } else if (assigneeGroupId != null) {
        spec =
            spec.and(
                (root, query, cb) ->
                    cb.equal(root.get("assigneeGroup").get("id"), assigneeGroupId));
      }
    }
    if (versionId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("version").get("id"), versionId));
    }
    if (keyword != null && !keyword.isBlank()) {
      // 件名または説明に対してワイルドカードをエスケープした大文字小文字非区別の部分一致検索を行う（SEC-M4）
      String pattern = LikePatternUtils.toContainsPattern(keyword);
      spec =
          spec.and(
              (root, query, cb) ->
                  cb.or(
                      cb.like(cb.lower(root.get("subject")), pattern, LikePatternUtils.ESCAPE_CHAR),
                      cb.like(
                          cb.lower(cb.coalesce(root.get("description"), "")),
                          pattern,
                          LikePatternUtils.ESCAPE_CHAR)));
    }
    return spec;
  }

  /**
   * 事前に更新日時降順・ID 降順でソートされたチケット一覧を、親チケット直下に子・孫チケットが連続配置される階層順へ並べ替えます。
   *
   * <p>検索結果に親が存在しない子チケットはトップレベル（depth=0）として扱い、循環参照や自己参照が存在する場合も無限ループ・重複・欠落なく全件を 1 回ずつ出力します。
   *
   * @param sortedIssues 同一階層内の既定順序でソート済みの対象チケット一覧
   * @return 階層順・表示深さ（depth）付きのレスポンス一覧
   */
  private List<IssueResponse> buildHierarchicalIssueResponses(List<Issue> sortedIssues) {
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

    List<IssueResponse> ordered = new ArrayList<>(sortedIssues.size());
    Set<Long> visited = new HashSet<>(sortedIssues.size());
    for (Issue root : roots) {
      if (!visited.contains(root.getId())) {
        appendHierarchicalSubtree(root, childrenByParentId, visited, ordered);
      }
    }
    // 循環参照のみで構成される孤立成分が残った場合も元のソート順先頭から安全に回収する
    for (Issue issue : sortedIssues) {
      if (!visited.contains(issue.getId())) {
        appendHierarchicalSubtree(issue, childrenByParentId, visited, ordered);
      }
    }
    return ordered;
  }

  /**
   * 指定された起点チケットおよびその配下子孫を反復 DFS で結果リストへ追加します。
   *
   * @param root 起点チケット（depth=0）
   * @param childrenByParentId 親 ID から子チケット一覧へのマップ
   * @param visited 訪問済みチケット ID 集合
   * @param ordered 出力先リスト
   */
  private void appendHierarchicalSubtree(
      Issue root,
      Map<Long, List<Issue>> childrenByParentId,
      Set<Long> visited,
      List<IssueResponse> ordered) {
    record IssueDepth(Issue issue, int depth) {}
    Deque<IssueDepth> stack = new ArrayDeque<>();
    stack.push(new IssueDepth(root, 0));
    while (!stack.isEmpty()) {
      IssueDepth current = stack.pop();
      Long issueId = current.issue().getId();
      if (!visited.add(issueId)) {
        continue;
      }
      ordered.add(IssueResponse.from(current.issue(), current.depth()));
      List<Issue> children = childrenByParentId.get(issueId);
      if (children != null && !children.isEmpty()) {
        // 先頭（更新日時が新しい子）から順に pop されるよう逆順でスタックへ積む
        for (int i = children.size() - 1; i >= 0; i--) {
          Issue child = children.get(i);
          if (!visited.contains(child.getId())) {
            stack.push(new IssueDepth(child, current.depth() + 1));
          }
        }
      }
    }
  }

  /**
   * 指定されたIDのチケット詳細を取得します。
   *
   * @param id チケットID
   * @param userId 閲覧実行ユーザーのID
   * @return チケット情報
   */
  @Transactional(readOnly = true)
  public IssueResponse findIssue(Long id, Long userId) {
    Issue issue = getIssueEntity(id);
    authorizationService.requireProjectView(issue.getProject(), userId);
    return IssueResponse.from(issue, 0, issueRollupService.hasChildren(issue.getId()));
  }

  /**
   * 新規チケットを作成します。対象プロジェクトの {@code ISSUE_CREATE} 権限が必要です。
   *
   * @param request チケット作成リクエスト
   * @param authorUserId 作成者のユーザーID
   * @return 作成されたチケット情報
   */
  @Transactional
  public IssueResponse createIssue(IssueRequest request, Long authorUserId) {
    validateExclusiveAssignee(request.assigneeId(), request.assigneeGroupId());
    authorizationService.requireProjectPermission(
        request.projectId(), authorUserId, "ISSUE_CREATE");
    if (request.parentId() != null) {
      Issue parent = getIssueEntity(request.parentId());
      authorizationService.requireProjectPermission(
          parent.getProject().getId(), authorUserId, "ISSUE_EDIT");
    }
    User author = getUserEntity(authorUserId);
    Issue issue = new Issue();
    issue.setAuthor(author);
    applyIssueFields(issue, request);
    IssueActualDateService.ResolvedActualDates resolvedDates =
        issueActualDateService.resolveForStatusTransition(
            null,
            issue.getStatus().getName(),
            request.actualStartDate(),
            request.actualEndDate(),
            request.actualEndDate() != null);
    issue.setActualStartDate(resolvedDates.actualStartDate());
    issue.setActualEndDate(resolvedDates.actualEndDate());
    issueActualDateService.validateDateRanges(
        issue.getStartDate(),
        issue.getDueDate(),
        issue.getActualStartDate(),
        issue.getActualEndDate());
    Issue saved = issueRepository.saveAndFlush(issue);
    if (saved.getParent() != null) {
      issueRollupService.recalculateAncestors(saved.getParent().getId(), author);
    }
    log.info(
        "チケットを作成しました: issueId={}, projectId={}, authorUserId={}",
        saved.getId(),
        saved.getProject().getId(),
        authorUserId);
    return IssueResponse.from(saved);
  }

  /**
   * 既存チケットを更新し、変更差分およびコメントを履歴（ジャーナル）に記録します。
   *
   * @param id チケットID
   * @param request チケット更新リクエスト
   * @param editorUserId 編集実行ユーザーのID
   * @return 更新されたチケット情報
   */
  @Transactional
  public IssueResponse updateIssue(Long id, IssueRequest request, Long editorUserId) {
    validateExclusiveAssignee(request.assigneeId(), request.assigneeGroupId());
    Issue issue = getIssueEntity(id);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), editorUserId, "ISSUE_EDIT");
    // プロジェクトを移動する場合は移動先プロジェクトに対しても編集権限を検証する
    if (!issue.getProject().getId().equals(request.projectId())) {
      authorizationService.requireProjectPermission(
          request.projectId(), editorUserId, "ISSUE_EDIT");
    }
    // BUG-H1: クライアントから lockVersion が指定された場合は楽観ロック競合を検証する
    if (request.lockVersion() != null && !request.lockVersion().equals(issue.getLockVersion())) {
      throw new ConflictException(MessageResolver.msg("error.conflict.optimisticLock"));
    }
    User editor = getUserEntity(editorUserId);
    // 親子関係の循環を防ぐため、自分自身を親チケットには設定不可とする
    if (request.parentId() != null && request.parentId().equals(id)) {
      throw new IllegalArgumentException(MessageResolver.msg("issue.error.selfParent"));
    }
    Long currentParentId = issue.getParent() != null ? issue.getParent().getId() : null;
    if (request.parentId() != null && !request.parentId().equals(currentParentId)) {
      Issue newParent = getIssueEntity(request.parentId());
      authorizationService.requireProjectPermission(
          newParent.getProject().getId(), editorUserId, "ISSUE_EDIT");
    }

    // 変更差分を抽出するため更新前の全 13 項目を退避する
    boolean hasChildren = issueRollupService.hasChildren(id);
    Long oldTrackerId = issue.getTracker().getId();
    IssueStatus oldStatus = issue.getStatus();
    Long oldStatusId = oldStatus.getId();
    Long oldPriorityId = issue.getPriority().getId();
    String oldSubject = issue.getSubject();
    String oldDescription = normalizeBlankToNull(issue.getDescription());
    Long oldAssigneeId = issue.getAssignee() != null ? issue.getAssignee().getId() : null;
    Long oldAssigneeGroupId =
        issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getId() : null;
    Long oldVersionId = issue.getVersion() != null ? issue.getVersion().getId() : null;
    Long oldParentId = issue.getParent() != null ? issue.getParent().getId() : null;
    LocalDate oldStartDate = issue.getStartDate();
    LocalDate oldDueDate = issue.getDueDate();
    LocalDate oldActualStartDate = issue.getActualStartDate();
    LocalDate oldActualEndDate = issue.getActualEndDate();
    BigDecimal oldEstimatedHours = issue.getEstimatedHours();
    short oldDoneRatio = issue.getDoneRatio();

    applyIssueFields(issue, request);
    if (hasChildren) {
      // 子チケットを持つ親チケットのステータス・予定工数・進捗率は自動集計対象のため手動上書きを無視する
      issue.setStatus(oldStatus);
      issue.setEstimatedHours(oldEstimatedHours);
      issue.setDoneRatio(oldDoneRatio);
    }
    boolean explicitlyProvidedEnd =
        request.actualEndDate() != null
            && !Objects.equals(request.actualEndDate(), oldActualEndDate);
    IssueActualDateService.ResolvedActualDates resolvedDates =
        issueActualDateService.resolveForStatusTransition(
            oldStatus.getName(),
            issue.getStatus().getName(),
            request.actualStartDate(),
            request.actualEndDate(),
            explicitlyProvidedEnd);
    issue.setActualStartDate(resolvedDates.actualStartDate());
    issue.setActualEndDate(resolvedDates.actualEndDate());
    issueActualDateService.validateDateRanges(
        issue.getStartDate(),
        issue.getDueDate(),
        issue.getActualStartDate(),
        issue.getActualEndDate());
    Issue saved = issueRepository.saveAndFlush(issue);

    // 更新前後の値を比較して変更があった項目のみ差分リストに追加する
    List<Map<String, Object>> details = new ArrayList<>();
    recordDiff(details, "trackerId", oldTrackerId, saved.getTracker().getId());
    recordDiff(details, "statusId", oldStatusId, saved.getStatus().getId());
    recordDiff(details, "priorityId", oldPriorityId, saved.getPriority().getId());
    recordDiff(details, "subject", oldSubject, saved.getSubject());
    recordDiff(
        details, "description", oldDescription, normalizeBlankToNull(saved.getDescription()));
    recordDiff(
        details,
        "assigneeId",
        oldAssigneeId,
        saved.getAssignee() != null ? saved.getAssignee().getId() : null);
    recordDiff(
        details,
        "assigneeGroupId",
        oldAssigneeGroupId,
        saved.getAssigneeGroup() != null ? saved.getAssigneeGroup().getId() : null);
    recordDiff(
        details,
        "versionId",
        oldVersionId,
        saved.getVersion() != null ? saved.getVersion().getId() : null);
    recordDiff(
        details,
        "parentId",
        oldParentId,
        saved.getParent() != null ? saved.getParent().getId() : null);
    recordDiff(details, "startDate", formatDate(oldStartDate), formatDate(saved.getStartDate()));
    recordDiff(details, "dueDate", formatDate(oldDueDate), formatDate(saved.getDueDate()));
    recordDiff(
        details,
        "actualStartDate",
        formatDate(oldActualStartDate),
        formatDate(saved.getActualStartDate()));
    recordDiff(
        details,
        "actualEndDate",
        formatDate(oldActualEndDate),
        formatDate(saved.getActualEndDate()));
    recordDiff(
        details,
        "estimatedHours",
        formatDecimal(oldEstimatedHours),
        formatDecimal(saved.getEstimatedHours()));
    recordDiff(details, "doneRatio", oldDoneRatio, saved.getDoneRatio());

    // コメントまたはフィールド変更差分のいずれかが存在する場合のみ履歴レコードを作成する
    boolean hasNotes = request.notes() != null && !request.notes().isBlank();
    if (hasNotes || !details.isEmpty()) {
      IssueJournal journal = new IssueJournal();
      journal.setIssue(saved);
      journal.setUser(editor);
      journal.setNotes(hasNotes ? request.notes() : null);
      journal.setDetails(details);
      issueJournalRepository.save(journal);
    }

    Long newParentId = saved.getParent() != null ? saved.getParent().getId() : null;
    if (oldParentId != null && !oldParentId.equals(newParentId)) {
      issueRollupService.recalculateAncestors(oldParentId, editor);
    }
    if (newParentId != null) {
      issueRollupService.recalculateAncestors(newParentId, editor);
    }

    log.info(
        "チケットを更新しました: issueId={}, editorUserId={}, diffCount={}",
        saved.getId(),
        editorUserId,
        details.size());
    return IssueResponse.from(saved, 0, hasChildren);
  }

  /**
   * チケットを削除します。対象プロジェクトの {@code ISSUE_DELETE} 権限が必要です。
   *
   * @param id チケットID
   * @param operatorUserId 操作実行ユーザーのID
   */
  @Transactional
  public void deleteIssue(Long id, Long operatorUserId) {
    Issue issue = getIssueEntity(id);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), operatorUserId, "ISSUE_DELETE");
    Long parentId = issue.getParent() != null ? issue.getParent().getId() : null;
    User operator = parentId != null ? getUserEntity(operatorUserId) : null;
    issueAttachmentRepository.deleteByIssueId(id);
    issueJournalRepository.deleteByIssueId(id);
    issueRepository.delete(issue);
    issueRepository.flush();
    if (parentId != null) {
      issueRollupService.recalculateAncestors(parentId, operator);
    }
    log.info("チケットを削除しました: issueId={}, operatorUserId={}", id, operatorUserId);
  }

  /**
   * 指定チケットの更新履歴・コメント一覧を作成日時昇順で取得します。
   *
   * @param issueId チケットID
   * @param userId 閲覧実行ユーザーのID
   * @return 履歴一覧
   */
  @Transactional(readOnly = true)
  public List<IssueJournalResponse> findJournals(Long issueId, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    boolean canManage =
        authorizationService.hasProjectPermission(
            issue.getProject().getId(), userId, "PROJECT_MANAGE");
    List<IssueJournal> journals = issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(issueId);
    return issueJournalFormatterService.formatJournals(journals, userId, canManage);
  }

  /**
   * チケットにコメントを追加します。対象プロジェクトの {@code ISSUE_EDIT} 権限が必要です。
   *
   * @param issueId チケットID
   * @param request コメント登録リクエスト
   * @param userId 投稿ユーザーのID
   * @return 作成された履歴情報
   */
  @Transactional
  public IssueJournalResponse addComment(Long issueId, IssueJournalRequest request, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(issue.getProject().getId(), userId, "ISSUE_EDIT");
    User user = getUserEntity(userId);
    IssueJournal journal = new IssueJournal();
    journal.setIssue(issue);
    journal.setUser(user);
    journal.setNotes(request.notes());
    IssueJournal saved = issueJournalRepository.save(journal);
    return IssueJournalResponse.from(saved, List.of(), true);
  }

  /**
   * チケットの投稿済みコメントを編集します。
   *
   * <p>コメント投稿者本人（対象プロジェクトの閲覧権限を保持していること）、プロジェクト管理者（{@code PROJECT_MANAGE} 権限）、 またはシステム管理者のみが編集可能です。
   *
   * @param issueId チケットID
   * @param journalId 履歴（コメント）ID
   * @param request コメント更新リクエスト
   * @param userId 操作実行ユーザーのID
   * @return 更新後の履歴情報
   */
  @Transactional
  public IssueJournalResponse updateJournal(
      Long issueId, Long journalId, IssueJournalRequest request, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    IssueJournal journal =
        issueJournalRepository
            .findById(journalId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("journal.error.notFound", journalId)));
    if (!journal.getIssue().getId().equals(issueId)) {
      throw new ResourceNotFoundException(
          MessageResolver.msg("journal.error.notFoundInIssue", journalId));
    }
    if (journal.getNotes() == null || journal.getNotes().isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("journal.error.editTargetMissing"));
    }
    boolean canManage =
        authorizationService.hasProjectPermission(
            issue.getProject().getId(), userId, "PROJECT_MANAGE");
    if (!canManage && !journal.getUser().getId().equals(userId)) {
      throw new AccessDeniedException(MessageResolver.msg("journal.error.editDenied"));
    }
    if (request == null || request.notes() == null || request.notes().isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("journal.error.notesRequired"));
    }
    journal.setNotes(request.notes().trim());
    journal.setUpdatedAt(OffsetDateTime.now());
    IssueJournal saved = issueJournalRepository.save(journal);
    log.info(
        "コメントを更新しました: issueId={}, journalId={}, operatorUserId={}", issueId, journalId, userId);
    return issueJournalFormatterService.formatJournal(saved, userId, canManage);
  }

  /**
   * チケットの投稿済みコメントを削除します。
   *
   * <p>属性変更差分が空のコメントのみ履歴はレコード自体を物理削除し、属性変更差分を含む履歴は差分を保持したまま {@code notes} と {@code updatedAt} のみを
   * {@code null} にクリアします。
   *
   * @param issueId チケットID
   * @param journalId 履歴（コメント）ID
   * @param userId 操作実行ユーザーのID
   */
  @Transactional
  public void deleteJournal(Long issueId, Long journalId, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    IssueJournal journal =
        issueJournalRepository
            .findById(journalId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("journal.error.notFound", journalId)));
    if (!journal.getIssue().getId().equals(issueId)) {
      throw new ResourceNotFoundException(
          MessageResolver.msg("journal.error.notFoundInIssue", journalId));
    }
    if (journal.getNotes() == null || journal.getNotes().isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("journal.error.deleteTargetMissing"));
    }
    boolean canManage =
        authorizationService.hasProjectPermission(
            issue.getProject().getId(), userId, "PROJECT_MANAGE");
    if (!canManage && !journal.getUser().getId().equals(userId)) {
      throw new AccessDeniedException(MessageResolver.msg("journal.error.deleteDenied"));
    }
    if (journal.getDetails() == null || journal.getDetails().isEmpty()) {
      issueJournalRepository.delete(journal);
    } else {
      journal.setNotes(null);
      journal.setUpdatedAt(null);
      issueJournalRepository.save(journal);
    }
    log.info(
        "コメントを削除しました: issueId={}, journalId={}, operatorUserId={}", issueId, journalId, userId);
  }

  /**
   * 指定チケットに関連付けられたチケット関係一覧（発・着双方）を取得します。
   *
   * @param issueId チケットID
   * @param userId 閲覧実行ユーザーのID
   * @return 関連チケット一覧
   */
  @Transactional(readOnly = true)
  public List<IssueRelationResponse> findRelations(Long issueId, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    boolean isAdmin = authorizationService.isSystemAdmin(userId);
    Set<Long> accessibleProjectIds =
        isAdmin ? Set.of() : authorizationService.findAccessibleProjectIds(userId);
    return issueRelationRepository.findByIssueFromIdOrIssueToId(issueId, issueId).stream()
        .filter(
            rel ->
                isAdmin
                    || (accessibleProjectIds.contains(rel.getIssueFrom().getProject().getId())
                        && accessibleProjectIds.contains(rel.getIssueTo().getProject().getId())))
        .map(IssueRelationResponse::from)
        .toList();
  }

  /**
   * チケット間の関連を追加します。対象プロジェクトの {@code ISSUE_EDIT} 権限が必要です。
   *
   * @param issueId 関連元チケットID
   * @param request 関連登録リクエスト
   * @param operatorUserId 操作実行ユーザーのID
   * @return 作成された関連情報
   */
  @Transactional
  public IssueRelationResponse addRelation(
      Long issueId, IssueRelationRequest request, Long operatorUserId) {
    if (issueId.equals(request.issueToId())) {
      throw new IllegalArgumentException(MessageResolver.msg("relation.error.self"));
    }
    Issue from = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(
        from.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    Issue to = getIssueEntity(request.issueToId());
    authorizationService.requireProjectView(to.getProject(), operatorUserId);
    if (issueRelationRepository.existsByIssueFromIdAndIssueToIdAndRelationType(
        issueId, request.issueToId(), request.relationType())) {
      throw new ConflictException(MessageResolver.msg("relation.error.duplicate"));
    }
    IssueRelation relation = new IssueRelation();
    relation.setIssueFrom(from);
    relation.setIssueTo(to);
    relation.setRelationType(request.relationType());
    return IssueRelationResponse.from(issueRelationRepository.save(relation));
  }

  /**
   * チケット間の関連を削除します。対象プロジェクトの {@code ISSUE_EDIT} 権限が必要です。
   *
   * @param issueId 対象チケットID
   * @param relationId 関連ID
   * @param operatorUserId 操作実行ユーザーのID
   */
  @Transactional
  public void deleteRelation(Long issueId, Long relationId, Long operatorUserId) {
    Issue from = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(
        from.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    // 関連元・関連先のいずれかに issueId が含まれている場合のみ該当チケットの関連として削除を許可する
    IssueRelation relation =
        issueRelationRepository
            .findById(relationId)
            .filter(
                r ->
                    r.getIssueFrom().getId().equals(issueId)
                        || r.getIssueTo().getId().equals(issueId))
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("relation.error.notFound", relationId)));
    issueRelationRepository.delete(relation);
  }

  /**
   * 指定チケットのウォッチャー一覧を取得します。
   *
   * @param issueId チケットID
   * @param userId 閲覧実行ユーザーのID
   * @return ウォッチャー一覧
   */
  @Transactional(readOnly = true)
  public List<IssueWatcherResponse> findWatchers(Long issueId, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    return issueWatcherRepository.findByIdIssueId(issueId).stream()
        .map(IssueWatcherResponse::from)
        .toList();
  }

  /**
   * チケットにウォッチャーを追加します。対象プロジェクトの {@code ISSUE_EDIT} 権限が必要です。
   *
   * <p>既にウォッチャー登録済みの場合は既存レコードを返却し、冪等に処理します。
   *
   * @param issueId チケットID
   * @param userId ウォッチャーとして追加するユーザーのID
   * @param operatorUserId 操作実行ユーザーのID
   * @return ウォッチャー情報
   */
  @Transactional
  public IssueWatcherResponse addWatcher(Long issueId, Long userId, Long operatorUserId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    User user = getUserEntity(userId);
    IssueWatcherId id = new IssueWatcherId(issueId, userId);
    // 重複登録を避けるため既存レコードがあればそのまま返却する
    IssueWatcher watcher =
        issueWatcherRepository
            .findById(id)
            .orElseGet(
                () -> {
                  IssueWatcher created = new IssueWatcher();
                  created.setId(id);
                  created.setIssue(issue);
                  created.setUser(user);
                  return issueWatcherRepository.save(created);
                });
    return IssueWatcherResponse.from(watcher);
  }

  /**
   * チケットからウォッチャーを解除します。対象プロジェクトの {@code ISSUE_EDIT} 権限が必要です。
   *
   * @param issueId チケットID
   * @param userId 解除対象ユーザーのID
   * @param operatorUserId 操作実行ユーザーのID
   */
  @Transactional
  public void removeWatcher(Long issueId, Long userId, Long operatorUserId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    IssueWatcherId id = new IssueWatcherId(issueId, userId);
    IssueWatcher watcher =
        issueWatcherRepository
            .findById(id)
            .orElseThrow(
                () -> new ResourceNotFoundException(MessageResolver.msg("watcher.error.notFound")));
    issueWatcherRepository.delete(watcher);
  }

  /**
   * 個人ユーザーと担当グループが同時に指定されていないことを検証します。
   *
   * @param assigneeId 担当者ユーザー ID
   * @param assigneeGroupId 担当グループ ID
   */
  private void validateExclusiveAssignee(Long assigneeId, Long assigneeGroupId) {
    if (assigneeId != null && assigneeGroupId != null) {
      throw new IllegalArgumentException(MessageResolver.msg("issue.error.assigneeExclusive"));
    }
  }

  /**
   * リクエストの各種ID・属性を解決してチケットエンティティへ設定します。
   *
   * @param issue 反映先のチケットエンティティ
   * @param request リクエストDTO
   */
  private void applyIssueFields(Issue issue, IssueRequest request) {
    Project project =
        projectRepository
            .findById(request.projectId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("project.error.notFound", request.projectId())));
    Tracker tracker =
        trackerRepository
            .findById(request.trackerId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("issue.error.trackerNotFound", request.trackerId())));
    IssueStatus status =
        issueStatusRepository
            .findById(request.statusId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("issue.error.statusNotFound", request.statusId())));
    Priority priority =
        priorityRepository
            .findById(request.priorityId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("issue.error.priorityNotFound", request.priorityId())));

    issue.setProject(project);
    issue.setTracker(tracker);
    issue.setStatus(status);
    issue.setPriority(priority);
    Issue parent = request.parentId() != null ? getIssueEntity(request.parentId()) : null;
    Long existingParentId = issue.getParent() != null ? issue.getParent().getId() : null;
    if (!Objects.equals(existingParentId, request.parentId())) {
      validateNoIssueCycle(issue.getId(), parent);
    }
    issue.setParent(parent);
    Version version = request.versionId() != null ? getVersionEntity(request.versionId()) : null;
    if (version != null && !version.getProject().getId().equals(project.getId())) {
      throw new IllegalArgumentException(MessageResolver.msg("version.error.wrongProject"));
    }
    // FR-008: ロック・完了状態のマイルストーンへの新規割当および付け替えを禁止（既存同一バージョンの維持・解除は許可）
    Long existingVersionId = issue.getVersion() != null ? issue.getVersion().getId() : null;
    if (version != null
        && !Objects.equals(existingVersionId, version.getId())
        && !"OPEN".equalsIgnoreCase(version.getStatus())) {
      throw new IllegalArgumentException(
          MessageResolver.msg("version.error.assignClosedOrLocked", version.getName()));
    }
    issue.setVersion(version);
    issue.setSubject(request.subject());
    issue.setDescription(request.description());
    issue.setAssignee(request.assigneeId() != null ? getUserEntity(request.assigneeId()) : null);
    issue.setAssigneeGroup(
        request.assigneeGroupId() != null ? getUserGroupEntity(request.assigneeGroupId()) : null);
    issue.setStartDate(request.startDate());
    issue.setDueDate(request.dueDate());
    issue.setEstimatedHours(request.estimatedHours());
    if (request.doneRatio() != null) {
      issue.setDoneRatio(request.doneRatio());
    }
  }

  /**
   * 変更前後の値を比較し、差異がある場合に差分エントリを履歴詳細リストへ追加します。
   *
   * @param details 差分を追加するリスト
   * @param field フィールド名
   * @param oldVal 変更前の値
   * @param newVal 変更後の値
   */
  private void recordDiff(
      List<Map<String, Object>> details, String field, Object oldVal, Object newVal) {
    IssueJournalRecorder.recordDiff(details, field, oldVal, newVal);
  }

  private String normalizeBlankToNull(String value) {
    return IssueJournalRecorder.normalizeBlankToNull(value);
  }

  private String formatDate(LocalDate date) {
    return IssueJournalRecorder.formatDate(date);
  }

  private String formatDecimal(BigDecimal value) {
    return IssueJournalRecorder.formatDecimal(value);
  }

  /**
   * チケットIDからエンティティを取得します。存在しない場合は例外を送出します。
   *
   * @param id チケットID
   * @return チケットエンティティ
   */
  private Issue getIssueEntity(Long id) {
    return issueRepository
        .findById(id)
        .orElseThrow(
            () -> new ResourceNotFoundException(MessageResolver.msg("issue.error.notFound", id)));
  }

  /**
   * バージョンIDからエンティティを取得します。存在しない場合は例外を送出します。
   *
   * @param id バージョンID
   * @return バージョンエンティティ
   */
  private Version getVersionEntity(Long id) {
    return versionRepository
        .findById(id)
        .orElseThrow(
            () -> new ResourceNotFoundException(MessageResolver.msg("version.error.notFound", id)));
  }

  /**
   * ユーザーIDからエンティティを取得します。存在しない場合は例外を送出します。
   *
   * @param id ユーザーID
   * @return ユーザーエンティティ
   */
  private User getUserEntity(Long id) {
    return userRepository
        .findById(id)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(MessageResolver.msg("user.error.notFoundById", id)));
  }

  /**
   * グループIDからエンティティを取得します。存在しない場合は例外を送出します。
   *
   * @param id グループID
   * @return グループエンティティ
   */
  /**
   * 一括編集画面向けに複数チケット ID を 1 クエリで一括取得します（閲覧権限のあるチケットのみ返却）。
   *
   * @param ids 取得対象のチケット ID リスト（最大 500 件）
   * @param viewerUserId 閲覧実行ユーザーの ID
   * @return 要求順に並べた閲覧可能チケット一覧
   */
  @Transactional(readOnly = true)
  public List<IssueResponse> getIssuesByIds(List<Long> ids, Long viewerUserId) {
    if (ids == null || ids.isEmpty()) {
      return List.of();
    }
    List<Long> uniqueIds = ids.stream().filter(Objects::nonNull).distinct().limit(500).toList();
    if (uniqueIds.isEmpty()) {
      return List.of();
    }
    boolean isAdmin = authorizationService.isSystemAdmin(viewerUserId);
    Set<Long> memberProjectIds =
        isAdmin ? Set.of() : new HashSet<>(authorizationService.findMemberProjectIds(viewerUserId));

    List<Issue> loaded = issueRepository.findAllByIdInWithDetails(uniqueIds);
    Map<Long, Issue> accessibleById = new HashMap<>();
    for (Issue issue : loaded) {
      Project p = issue.getProject();
      if (isAdmin || p.isPublicProject() || memberProjectIds.contains(p.getId())) {
        accessibleById.put(issue.getId(), issue);
      }
    }
    List<IssueResponse> result = new ArrayList<>(accessibleById.size());
    for (Long id : uniqueIds) {
      Issue issue = accessibleById.get(id);
      if (issue != null) {
        result.add(IssueResponse.from(issue));
      }
    }
    return result;
  }

  private UserGroup getUserGroupEntity(Long id) {
    return userGroupRepository
        .findById(id)
        .orElseThrow(
            () -> new ResourceNotFoundException(MessageResolver.msg("group.error.notFound", id)));
  }

  /**
   * 親チケット設定により自己参照または 2 段以上の循環参照が発生しないことを検証します。
   *
   * @param issueId 対象チケット ID（新規作成時は {@code null}）
   * @param candidateParent 親候補チケット（未指定時は {@code null}）
   */
  private void validateNoIssueCycle(Long issueId, Issue candidateParent) {
    if (issueId == null || candidateParent == null) {
      return;
    }
    Set<Long> visited = new HashSet<>();
    Issue cursor = candidateParent;
    while (cursor != null) {
      Long cursorId = cursor.getId();
      if (issueId.equals(cursorId)) {
        throw new IllegalArgumentException(MessageResolver.msg("issue.error.parentCycle"));
      }
      if (!visited.add(cursorId)) {
        break;
      }
      cursor = cursor.getParent();
    }
  }
}
