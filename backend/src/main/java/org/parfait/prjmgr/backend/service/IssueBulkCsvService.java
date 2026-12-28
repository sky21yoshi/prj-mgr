package org.parfait.prjmgr.backend.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.IssueBulkEditRequest;
import org.parfait.prjmgr.backend.dto.IssueBulkEditResponse;
import org.parfait.prjmgr.backend.dto.IssueCsvImportRequest;
import org.parfait.prjmgr.backend.dto.IssueCsvImportRequest.IssueCsvImportRow;
import org.parfait.prjmgr.backend.dto.IssueCsvImportResponse;
import org.parfait.prjmgr.backend.dto.IssueExportRequest;
import org.parfait.prjmgr.backend.dto.IssueExportRowResponse;
import org.parfait.prjmgr.backend.dto.IssueResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.BulkValidationException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserGroupRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** チケット一括編集・CSV エクスポート・CSV 一括インポートのビジネスロジックを提供するサービス。 */
@Service
public class IssueBulkCsvService {

  private static final Logger log = LoggerFactory.getLogger(IssueBulkCsvService.class);

  private final IssueRepository issueRepository;
  private final ProjectRepository projectRepository;
  private final TrackerRepository trackerRepository;
  private final IssueStatusRepository issueStatusRepository;
  private final PriorityRepository priorityRepository;
  private final VersionRepository versionRepository;
  private final UserRepository userRepository;
  private final UserGroupRepository userGroupRepository;
  private final IssueJournalRepository issueJournalRepository;
  private final AuthorizationService authorizationService;
  private final IssueRollupService issueRollupService;
  private final IssueActualDateService issueActualDateService;

  /**
   * コンストラクタ。
   *
   * @param issueRepository チケットリポジトリ
   * @param projectRepository プロジェクトリポジトリ
   * @param trackerRepository トラッカーリポジトリ
   * @param issueStatusRepository ステータスリポジトリ
   * @param priorityRepository 優先度リポジトリ
   * @param versionRepository バージョンリポジトリ
   * @param userRepository ユーザーリポジトリ
   * @param userGroupRepository グループリポジトリ
   * @param issueJournalRepository 履歴リポジトリ
   * @param authorizationService 認可サービス
   * @param issueRollupService 親チケット自動集計サービス
   * @param issueActualDateService 実績日付自動入力・検証サービス
   */
  public IssueBulkCsvService(
      IssueRepository issueRepository,
      ProjectRepository projectRepository,
      TrackerRepository trackerRepository,
      IssueStatusRepository issueStatusRepository,
      PriorityRepository priorityRepository,
      VersionRepository versionRepository,
      UserRepository userRepository,
      UserGroupRepository userGroupRepository,
      IssueJournalRepository issueJournalRepository,
      AuthorizationService authorizationService,
      IssueRollupService issueRollupService,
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
    this.authorizationService = authorizationService;
    this.issueRollupService = issueRollupService;
    this.issueActualDateService = issueActualDateService;
  }

  /**
   * 選択された複数チケットを All-or-Nothing 方式で一括更新し、変更履歴を記録します。
   *
   * @param request 一括編集リクエスト
   * @param editorUserId 編集実行ユーザーのID
   * @return 更新件数および更新後チケット一覧
   */
  @Transactional
  public IssueBulkEditResponse bulkEditIssues(IssueBulkEditRequest request, Long editorUserId) {
    if (request.issueIds() == null || request.issueIds().isEmpty()) {
      throw new IllegalArgumentException(MessageResolver.msg("bulk.error.selectIssues"));
    }
    Set<Long> uniqueIds = new LinkedHashSet<>();
    for (Long id : request.issueIds()) {
      if (id == null || id <= 0) {
        throw new IllegalArgumentException(MessageResolver.msg("bulk.error.invalidIssueId"));
      }
      uniqueIds.add(id);
    }
    if (uniqueIds.size() > 100) {
      throw new IllegalArgumentException(MessageResolver.msg("bulk.error.maxSize"));
    }

    boolean hasNotes = request.notes() != null && !request.notes().isBlank();
    boolean hasAnyFieldChange =
        request.trackerId() != null
            || request.statusId() != null
            || request.priorityId() != null
            || request.assigneeId() != null
            || request.clearAssignee()
            || request.assigneeGroupId() != null
            || request.clearAssigneeGroup()
            || request.versionId() != null
            || request.clearVersion()
            || request.startDate() != null
            || request.clearStartDate()
            || request.dueDate() != null
            || request.clearDueDate()
            || request.actualStartDate() != null
            || request.clearActualStartDate()
            || request.actualEndDate() != null
            || request.clearActualEndDate()
            || request.estimatedHours() != null
            || request.clearEstimatedHours()
            || request.doneRatio() != null;
    if (!hasAnyFieldChange && !hasNotes) {
      throw new IllegalArgumentException(MessageResolver.msg("bulk.error.noChanges"));
    }

    List<String> errors = new ArrayList<>();
    if (request.assigneeId() != null && request.assigneeGroupId() != null) {
      errors.add(MessageResolver.msg("bulk.error.assigneeExclusive"));
    }
    if (request.clearAssignee() && request.assigneeId() != null) {
      errors.add(
          MessageResolver.msg(
              "bulk.error.fieldValueAndClear", MessageResolver.msg("journal.field.assigneeId")));
    }
    if (request.clearAssigneeGroup() && request.assigneeGroupId() != null) {
      errors.add(
          MessageResolver.msg(
              "bulk.error.fieldValueAndClear",
              MessageResolver.msg("journal.field.assigneeGroupId")));
    }
    if (request.clearVersion() && request.versionId() != null) {
      errors.add(
          MessageResolver.msg(
              "bulk.error.fieldValueAndClear", MessageResolver.msg("journal.field.versionId")));
    }
    if (request.clearStartDate() && request.startDate() != null) {
      errors.add(
          MessageResolver.msg(
              "bulk.error.fieldValueAndClear", MessageResolver.msg("journal.field.startDate")));
    }
    if (request.clearDueDate() && request.dueDate() != null) {
      errors.add(
          MessageResolver.msg(
              "bulk.error.fieldValueAndClear", MessageResolver.msg("journal.field.dueDate")));
    }
    if (request.clearActualStartDate() && request.actualStartDate() != null) {
      errors.add(
          MessageResolver.msg(
              "bulk.error.fieldValueAndClear",
              MessageResolver.msg("journal.field.actualStartDate")));
    }
    if (request.clearActualEndDate() && request.actualEndDate() != null) {
      errors.add(
          MessageResolver.msg(
              "bulk.error.fieldValueAndClear", MessageResolver.msg("journal.field.actualEndDate")));
    }
    if (request.clearEstimatedHours() && request.estimatedHours() != null) {
      errors.add(
          MessageResolver.msg(
              "bulk.error.fieldValueAndClear",
              MessageResolver.msg("journal.field.estimatedHours")));
    }

    Tracker newTracker = null;
    if (request.trackerId() != null) {
      newTracker = trackerRepository.findById(request.trackerId()).orElse(null);
      if (newTracker == null) {
        errors.add(
            MessageResolver.msg(
                "bulk.error.masterNotFound",
                MessageResolver.msg("journal.field.trackerId"),
                MessageResolver.msg("journal.field.trackerId"),
                request.trackerId()));
      }
    }
    IssueStatus newStatus = null;
    if (request.statusId() != null) {
      newStatus = issueStatusRepository.findById(request.statusId()).orElse(null);
      if (newStatus == null) {
        errors.add(
            MessageResolver.msg(
                "bulk.error.masterNotFound",
                MessageResolver.msg("journal.field.statusId"),
                MessageResolver.msg("journal.field.statusId"),
                request.statusId()));
      }
    }
    Priority newPriority = null;
    if (request.priorityId() != null) {
      newPriority = priorityRepository.findById(request.priorityId()).orElse(null);
      if (newPriority == null) {
        errors.add(
            MessageResolver.msg(
                "bulk.error.masterNotFound",
                MessageResolver.msg("journal.field.priorityId"),
                MessageResolver.msg("journal.field.priorityId"),
                request.priorityId()));
      }
    }
    User newAssignee = null;
    if (request.assigneeId() != null) {
      newAssignee = userRepository.findById(request.assigneeId()).orElse(null);
      if (newAssignee == null) {
        errors.add(
            MessageResolver.msg(
                "bulk.error.masterNotFound",
                MessageResolver.msg("journal.field.assigneeId"),
                MessageResolver.msg("journal.field.assigneeId"),
                request.assigneeId()));
      }
    }
    UserGroup newAssigneeGroup = null;
    if (request.assigneeGroupId() != null) {
      newAssigneeGroup = userGroupRepository.findById(request.assigneeGroupId()).orElse(null);
      if (newAssigneeGroup == null) {
        errors.add(
            MessageResolver.msg(
                "bulk.error.masterNotFound",
                MessageResolver.msg("journal.field.assigneeGroupId"),
                MessageResolver.msg("journal.field.assigneeGroupId"),
                request.assigneeGroupId()));
      }
    }
    Version newVersion = null;
    if (request.versionId() != null) {
      newVersion = versionRepository.findById(request.versionId()).orElse(null);
      if (newVersion == null) {
        errors.add(
            MessageResolver.msg(
                "bulk.error.masterNotFound",
                MessageResolver.msg("journal.field.versionId"),
                MessageResolver.msg("journal.field.versionId"),
                request.versionId()));
      }
    }

    // 対象チケットを全件読み込み、権限・整合性を一括検証する
    Map<Long, Issue> issueMap = new LinkedHashMap<>();
    for (Issue issue : issueRepository.findAllById(uniqueIds)) {
      issueMap.put(issue.getId(), issue);
    }

    List<Issue> targets = new ArrayList<>();
    for (Long id : uniqueIds) {
      Issue issue = issueMap.get(id);
      if (issue == null) {
        errors.add(MessageResolver.msg("bulk.error.issueNotFound", id));
        continue;
      }
      // 権限不足が1件でもあれば即座に 403 で全件拒否する
      authorizationService.requireProjectPermission(
          issue.getProject().getId(), editorUserId, "ISSUE_EDIT");

      if (newVersion != null
          && !issue.getProject().getId().equals(newVersion.getProject().getId())) {
        errors.add(MessageResolver.msg("bulk.error.versionWrongProject", id));
      } else if (newVersion != null && !request.clearVersion()) {
        Long existingVersionId = issue.getVersion() != null ? issue.getVersion().getId() : null;
        if (!newVersion.getId().equals(existingVersionId)
            && !"OPEN".equalsIgnoreCase(newVersion.getStatus())) {
          errors.add(
              MessageResolver.msg("bulk.error.versionLockedOrClosed", id, newVersion.getName()));
        }
      }

      LocalDate effectiveStart =
          request.clearStartDate()
              ? null
              : (request.startDate() != null ? request.startDate() : issue.getStartDate());
      LocalDate effectiveDue =
          request.clearDueDate()
              ? null
              : (request.dueDate() != null ? request.dueDate() : issue.getDueDate());
      if (effectiveStart != null && effectiveDue != null && effectiveStart.isAfter(effectiveDue)) {
        errors.add(
            MessageResolver.msg("bulk.error.startAfterDue", id, effectiveStart, effectiveDue));
      }
      boolean hasChildren = issueRollupService.hasChildren(issue.getId());
      IssueStatus effectiveStatus =
          (newStatus != null && !hasChildren) ? newStatus : issue.getStatus();
      LocalDate candidateActualStart =
          request.clearActualStartDate()
              ? null
              : (request.actualStartDate() != null
                  ? request.actualStartDate()
                  : issue.getActualStartDate());
      LocalDate candidateActualEnd =
          request.clearActualEndDate()
              ? null
              : (request.actualEndDate() != null
                  ? request.actualEndDate()
                  : issue.getActualEndDate());
      IssueActualDateService.ResolvedActualDates resolvedActual =
          issueActualDateService.resolveForStatusTransition(
              issue.getStatus().getName(),
              effectiveStatus.getName(),
              candidateActualStart,
              candidateActualEnd,
              request.actualEndDate() != null);
      if (resolvedActual.actualStartDate() != null
          && resolvedActual.actualEndDate() != null
          && resolvedActual.actualStartDate().isAfter(resolvedActual.actualEndDate())) {
        errors.add(
            MessageResolver.msg(
                "bulk.error.actualStartAfterEnd",
                id,
                resolvedActual.actualStartDate(),
                resolvedActual.actualEndDate()));
      }
      targets.add(issue);
    }

    if (!errors.isEmpty()) {
      throw new BulkValidationException(MessageResolver.msg("bulk.error.validationFailed"), errors);
    }

    User editor =
        userRepository
            .findById(editorUserId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", editorUserId)));

    List<Issue> savedIssues = new ArrayList<>();
    Set<Long> affectedParentIds = new LinkedHashSet<>();
    for (Issue issue : targets) {
      List<Map<String, Object>> details = new ArrayList<>();
      boolean hasChildren = issueRollupService.hasChildren(issue.getId());

      if (newTracker != null) {
        Long oldVal = issue.getTracker().getId();
        issue.setTracker(newTracker);
        recordDiff(details, "trackerId", oldVal, newTracker.getId());
      }
      if (newStatus != null && !hasChildren) {
        Long oldVal = issue.getStatus().getId();
        String oldStatusName = issue.getStatus().getName();
        issue.setStatus(newStatus);
        recordDiff(details, "statusId", oldVal, newStatus.getId());
        applyBulkActualDates(issue, request, oldStatusName, newStatus.getName(), details);
      } else {
        applyBulkActualDates(
            issue, request, issue.getStatus().getName(), issue.getStatus().getName(), details);
      }
      if (newPriority != null) {
        Long oldVal = issue.getPriority().getId();
        issue.setPriority(newPriority);
        recordDiff(details, "priorityId", oldVal, newPriority.getId());
      }
      if (newAssignee != null) {
        // 個人ユーザー指定時は既存の担当グループを自動クリアして完全排他を維持する
        Long oldAssigneeId = issue.getAssignee() != null ? issue.getAssignee().getId() : null;
        Long oldGroupId =
            issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getId() : null;
        issue.setAssignee(newAssignee);
        issue.setAssigneeGroup(null);
        recordDiff(details, "assigneeId", oldAssigneeId, newAssignee.getId());
        recordDiff(details, "assigneeGroupId", oldGroupId, null);
      } else if (newAssigneeGroup != null) {
        // 担当グループ指定時は既存の個人ユーザーを自動クリアして完全排他を維持する
        Long oldAssigneeId = issue.getAssignee() != null ? issue.getAssignee().getId() : null;
        Long oldGroupId =
            issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getId() : null;
        issue.setAssignee(null);
        issue.setAssigneeGroup(newAssigneeGroup);
        recordDiff(details, "assigneeId", oldAssigneeId, null);
        recordDiff(details, "assigneeGroupId", oldGroupId, newAssigneeGroup.getId());
      } else {
        if (request.clearAssignee()) {
          Long oldVal = issue.getAssignee() != null ? issue.getAssignee().getId() : null;
          issue.setAssignee(null);
          recordDiff(details, "assigneeId", oldVal, null);
        }
        if (request.clearAssigneeGroup()) {
          Long oldVal = issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getId() : null;
          issue.setAssigneeGroup(null);
          recordDiff(details, "assigneeGroupId", oldVal, null);
        }
      }
      if (request.clearVersion()) {
        Long oldVal = issue.getVersion() != null ? issue.getVersion().getId() : null;
        issue.setVersion(null);
        recordDiff(details, "versionId", oldVal, null);
      } else if (newVersion != null) {
        Long oldVal = issue.getVersion() != null ? issue.getVersion().getId() : null;
        issue.setVersion(newVersion);
        recordDiff(details, "versionId", oldVal, newVersion.getId());
      }
      if (request.clearStartDate()) {
        LocalDate oldVal = issue.getStartDate();
        issue.setStartDate(null);
        recordDiff(details, "startDate", formatDate(oldVal), null);
      } else if (request.startDate() != null) {
        LocalDate oldVal = issue.getStartDate();
        issue.setStartDate(request.startDate());
        recordDiff(details, "startDate", formatDate(oldVal), formatDate(request.startDate()));
      }
      if (request.clearDueDate()) {
        LocalDate oldVal = issue.getDueDate();
        issue.setDueDate(null);
        recordDiff(details, "dueDate", formatDate(oldVal), null);
      } else if (request.dueDate() != null) {
        LocalDate oldVal = issue.getDueDate();
        issue.setDueDate(request.dueDate());
        recordDiff(details, "dueDate", formatDate(oldVal), formatDate(request.dueDate()));
      }
      if (!hasChildren) {
        if (request.clearEstimatedHours()) {
          BigDecimal oldVal = issue.getEstimatedHours();
          issue.setEstimatedHours(null);
          recordDiff(details, "estimatedHours", formatDecimal(oldVal), null);
        } else if (request.estimatedHours() != null) {
          BigDecimal oldVal = issue.getEstimatedHours();
          issue.setEstimatedHours(request.estimatedHours());
          recordDiff(
              details,
              "estimatedHours",
              formatDecimal(oldVal),
              formatDecimal(request.estimatedHours()));
        }
        if (request.doneRatio() != null) {
          short oldVal = issue.getDoneRatio();
          issue.setDoneRatio(request.doneRatio());
          recordDiff(details, "doneRatio", oldVal, request.doneRatio());
        }
      }

      Issue saved = issueRepository.save(issue);
      if (saved.getParent() != null) {
        affectedParentIds.add(saved.getParent().getId());
      }
      if (hasNotes || !details.isEmpty()) {
        IssueJournal journal = new IssueJournal();
        journal.setIssue(saved);
        journal.setUser(editor);
        journal.setNotes(hasNotes ? request.notes().trim() : null);
        journal.setDetails(details);
        issueJournalRepository.save(journal);
      }
      savedIssues.add(saved);
    }

    issueRepository.flush();
    issueRollupService.recalculateAncestors(affectedParentIds, editor);

    List<IssueResponse> updatedResponses = new ArrayList<>(savedIssues.size());
    for (Issue saved : savedIssues) {
      Issue latest = issueRepository.findById(saved.getId()).orElse(saved);
      updatedResponses.add(
          IssueResponse.from(latest, 0, issueRollupService.hasChildren(latest.getId())));
    }

    log.info("チケットを一括更新しました: count={}, editorUserId={}", updatedResponses.size(), editorUserId);
    return new IssueBulkEditResponse(updatedResponses.size(), updatedResponses);
  }

  /**
   * 選択された複数チケットの CSV エクスポート用データを閲覧権限検証付きで取得します。
   *
   * @param request エクスポートリクエスト
   * @param userId 実行ユーザーの ID
   * @return エクスポート用行データ一覧（リクエスト指定順・重複排除）
   */
  @Transactional(readOnly = true)
  public List<IssueExportRowResponse> exportIssues(IssueExportRequest request, Long userId) {
    if (request.issueIds() == null || request.issueIds().isEmpty()) {
      throw new IllegalArgumentException(MessageResolver.msg("csv.error.exportSelectIssues"));
    }
    Set<Long> uniqueIds = new LinkedHashSet<>();
    for (Long id : request.issueIds()) {
      if (id == null || id <= 0) {
        throw new IllegalArgumentException(MessageResolver.msg("bulk.error.invalidIssueId"));
      }
      uniqueIds.add(id);
    }
    if (uniqueIds.size() > 500) {
      throw new IllegalArgumentException(MessageResolver.msg("csv.error.exportMaxSize"));
    }

    Map<Long, Issue> issueMap = new LinkedHashMap<>();
    for (Issue issue : issueRepository.findAllById(uniqueIds)) {
      issueMap.put(issue.getId(), issue);
    }

    List<IssueExportRowResponse> rows = new ArrayList<>();
    for (Long id : uniqueIds) {
      Issue issue = issueMap.get(id);
      if (issue == null) {
        throw new ResourceNotFoundException(MessageResolver.msg("issue.error.notFound", id));
      }
      authorizationService.requireProjectView(issue.getProject(), userId);
      rows.add(IssueExportRowResponse.from(issue));
    }
    log.info("チケットエクスポートデータを取得しました: count={}, userId={}", rows.size(), userId);
    return rows;
  }

  /**
   * CSV インポートリクエストを All-or-Nothing 方式で全行検証・一括登録／更新します。
   *
   * @param request CSV インポートリクエスト
   * @param operatorUserId 実行ユーザーの ID
   * @return 新規作成件数・更新件数および対象チケット一覧
   */
  @Transactional
  public IssueCsvImportResponse importIssues(IssueCsvImportRequest request, Long operatorUserId) {
    String mode =
        (request.mode() == null || request.mode().isBlank())
            ? "CREATE_ONLY"
            : request.mode().trim().toUpperCase();
    if (!"CREATE_ONLY".equals(mode) && !"UPSERT".equals(mode)) {
      throw new IllegalArgumentException(
          MessageResolver.msg("csv.error.invalidMode", request.mode()));
    }
    if (request.rows() == null || request.rows().isEmpty()) {
      throw new IllegalArgumentException(MessageResolver.msg("csv.error.noRows"));
    }
    if (request.rows().size() > 500) {
      throw new IllegalArgumentException(MessageResolver.msg("csv.error.importMaxRows"));
    }

    Set<String> presentColumns =
        request.presentColumns() != null ? request.presentColumns() : Set.of();
    boolean upsertMode = "UPSERT".equals(mode);

    // マスタ・プロジェクト・ユーザーをオンメモリ Map へ一括ロードして N+1 クエリを防ぐ
    Map<String, Project> projectsByIdentifier = new HashMap<>();
    Map<Long, Project> projectsById = new HashMap<>();
    for (Project p : projectRepository.findAll()) {
      projectsByIdentifier.put(p.getIdentifier(), p);
      projectsById.put(p.getId(), p);
    }

    Project defaultProject = null;
    if (request.defaultProjectId() != null) {
      defaultProject = projectsById.get(request.defaultProjectId());
      if (defaultProject == null) {
        throw new IllegalArgumentException(
            MessageResolver.msg("csv.error.defaultProjectNotFound", request.defaultProjectId()));
      }
    }

    List<Tracker> allTrackers = trackerRepository.findAllByOrderByDisplayOrderAsc();
    Map<String, Tracker> trackersByName = new HashMap<>();
    for (Tracker t : allTrackers) {
      trackersByName.put(t.getName(), t);
    }

    List<IssueStatus> allStatuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    Map<String, IssueStatus> statusesByName = new HashMap<>();
    IssueStatus defaultStatus = null;
    for (IssueStatus s : allStatuses) {
      statusesByName.put(s.getName(), s);
      if (defaultStatus == null && !s.isClosed()) {
        defaultStatus = s;
      }
    }
    if (defaultStatus == null && !allStatuses.isEmpty()) {
      defaultStatus = allStatuses.get(0);
    }

    List<Priority> allPriorities = priorityRepository.findAllByOrderByDisplayOrderAsc();
    Map<String, Priority> prioritiesByName = new HashMap<>();
    Priority defaultPriority = null;
    for (Priority p : allPriorities) {
      prioritiesByName.put(p.getName(), p);
      if (defaultPriority == null && p.isDefaultPriority()) {
        defaultPriority = p;
      }
    }
    if (defaultPriority == null && !allPriorities.isEmpty()) {
      defaultPriority = allPriorities.get(0);
    }

    Map<String, User> usersByUsername = new HashMap<>();
    for (User u : userRepository.findAll()) {
      usersByUsername.put(u.getUsername(), u);
    }

    Map<String, UserGroup> groupsByName = new HashMap<>();
    for (UserGroup g : userGroupRepository.findAll()) {
      groupsByName.put(g.getName(), g);
    }

    Map<Long, Map<String, Version>> versionsByProject = new HashMap<>();
    // PERF-M5: 更新対象チケットおよび親チケットを一括事前ロードしてループ内 N+1 を抑止する
    Set<Long> preloadIssueIds = new HashSet<>();
    for (IssueCsvImportRow row : request.rows()) {
      if (upsertMode && !isBlank(row.id())) {
        Long id = parsePositiveLong(row.id());
        if (id != null) {
          preloadIssueIds.add(id);
        }
      }
      if (!isBlank(row.parentId())) {
        Long pid = parsePositiveLong(row.parentId());
        if (pid != null) {
          preloadIssueIds.add(pid);
        }
      }
    }
    Map<Long, Issue> preloadedIssues = new HashMap<>();
    if (!preloadIssueIds.isEmpty()) {
      for (Issue loaded : issueRepository.findAllById(preloadIssueIds)) {
        preloadedIssues.put(loaded.getId(), loaded);
      }
    }
    // BUG-M3: 同一 UPSERT CSV 内で相互に親を書き換える循環（例: #1->#2, #2->#1）を検知するための予定親マップ
    Map<Long, Long> plannedParentById = new HashMap<>();
    if (upsertMode && presentColumns.contains("parentId")) {
      for (IssueCsvImportRow row : request.rows()) {
        if (!isBlank(row.id())) {
          Long rowId = parsePositiveLong(row.id());
          if (rowId != null) {
            if (isBlank(row.parentId())) {
              plannedParentById.put(rowId, null);
            } else {
              Long pId = parsePositiveLong(row.parentId());
              if (pId != null) {
                plannedParentById.put(rowId, pId);
              }
            }
          }
        }
      }
    }

    List<String> errors = new ArrayList<>();
    Set<Long> seenUpdateIds = new HashSet<>();
    List<PlannedImportRow> plannedRows = new ArrayList<>();

    for (IssueCsvImportRow row : request.rows()) {
      int rowNum = row.rowNumber();
      String prefix = MessageResolver.msg("csv.label.rowPrefix", rowNum);
      boolean isUpdate = upsertMode && !isBlank(row.id());

      Issue existingIssue = null;
      Project targetProject = null;

      if (isUpdate) {
        Long issueId = parsePositiveLong(row.id());
        if (issueId == null) {
          errors.add(MessageResolver.msg("csv.error.row.positiveInt", prefix, "ID", row.id()));
          continue;
        }
        if (!seenUpdateIds.add(issueId)) {
          errors.add(MessageResolver.msg("csv.error.row.duplicateId", prefix, issueId));
          continue;
        }
        existingIssue = preloadedIssues.get(issueId);
        if (existingIssue == null
            || !hasProjectPermission(
                existingIssue.getProject().getId(), operatorUserId, "ISSUE_EDIT")) {
          // 非公開プロジェクトの識別子漏洩および存在列挙を防ぐため統一メッセージを返す（SEC-M1）
          errors.add(MessageResolver.msg("csv.error.row.idNotFoundOrDenied", prefix, issueId));
          continue;
        }
        targetProject = existingIssue.getProject();
        if (presentColumns.contains("project") && !isBlank(row.projectIdentifier())) {
          if (!targetProject.getIdentifier().equals(row.projectIdentifier().trim())) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.projectChangeDenied",
                    prefix,
                    issueId,
                    targetProject.getIdentifier()));
          }
        }
      } else {
        if (!isBlank(row.projectIdentifier())) {
          targetProject = projectsByIdentifier.get(row.projectIdentifier().trim());
          if (targetProject == null) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.projectNotFound", prefix, row.projectIdentifier()));
          }
        } else if (defaultProject != null) {
          targetProject = defaultProject;
        } else {
          errors.add(MessageResolver.msg("csv.error.row.projectRequired", prefix));
        }
        if (targetProject != null
            && !hasProjectPermission(targetProject.getId(), operatorUserId, "ISSUE_CREATE")) {
          errors.add(
              MessageResolver.msg(
                  "csv.error.row.projectCreateDenied", prefix, targetProject.getIdentifier()));
        }
      }

      // トラッカー
      Tracker tracker = existingIssue != null ? existingIssue.getTracker() : null;
      if (!isUpdate || presentColumns.contains("tracker")) {
        if (isBlank(row.trackerName())) {
          errors.add(
              MessageResolver.msg(
                  "csv.error.row.required",
                  prefix,
                  MessageResolver.msg("journal.field.trackerId")));
        } else {
          tracker = trackersByName.get(row.trackerName().trim());
          if (tracker == null) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.masterNotFound",
                    prefix,
                    MessageResolver.msg("journal.field.trackerId"),
                    MessageResolver.msg("journal.field.trackerId"),
                    row.trackerName()));
          }
        }
      }

      // ステータス
      IssueStatus status = existingIssue != null ? existingIssue.getStatus() : defaultStatus;
      if (isUpdate) {
        if (presentColumns.contains("status")) {
          if (isBlank(row.statusName())) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.notBlank",
                    prefix,
                    MessageResolver.msg("journal.field.statusId")));
          } else {
            status = statusesByName.get(row.statusName().trim());
            if (status == null) {
              errors.add(
                  MessageResolver.msg(
                      "csv.error.row.masterNotFound",
                      prefix,
                      MessageResolver.msg("journal.field.statusId"),
                      MessageResolver.msg("journal.field.statusId"),
                      row.statusName()));
            }
          }
        }
      } else if (!isBlank(row.statusName())) {
        status = statusesByName.get(row.statusName().trim());
        if (status == null) {
          errors.add(
              MessageResolver.msg(
                  "csv.error.row.masterNotFound",
                  prefix,
                  MessageResolver.msg("journal.field.statusId"),
                  MessageResolver.msg("journal.field.statusId"),
                  row.statusName()));
        }
      } else if (status == null) {
        errors.add(
            MessageResolver.msg(
                "csv.error.row.defaultMasterMissing",
                prefix,
                MessageResolver.msg("journal.field.statusId"),
                MessageResolver.msg("journal.field.statusId")));
      }

      // 優先度
      Priority priority = existingIssue != null ? existingIssue.getPriority() : defaultPriority;
      if (isUpdate) {
        if (presentColumns.contains("priority")) {
          if (isBlank(row.priorityName())) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.notBlank",
                    prefix,
                    MessageResolver.msg("journal.field.priorityId")));
          } else {
            priority = prioritiesByName.get(row.priorityName().trim());
            if (priority == null) {
              errors.add(
                  MessageResolver.msg(
                      "csv.error.row.masterNotFound",
                      prefix,
                      MessageResolver.msg("journal.field.priorityId"),
                      MessageResolver.msg("journal.field.priorityId"),
                      row.priorityName()));
            }
          }
        }
      } else if (!isBlank(row.priorityName())) {
        priority = prioritiesByName.get(row.priorityName().trim());
        if (priority == null) {
          errors.add(
              MessageResolver.msg(
                  "csv.error.row.masterNotFound",
                  prefix,
                  MessageResolver.msg("journal.field.priorityId"),
                  MessageResolver.msg("journal.field.priorityId"),
                  row.priorityName()));
        }
      } else if (priority == null) {
        errors.add(
            MessageResolver.msg(
                "csv.error.row.defaultMasterMissing",
                prefix,
                MessageResolver.msg("journal.field.priorityId"),
                MessageResolver.msg("journal.field.priorityId")));
      }

      // 題名
      String subject = existingIssue != null ? existingIssue.getSubject() : null;
      if (!isUpdate || presentColumns.contains("subject")) {
        if (isBlank(row.subject())) {
          errors.add(
              MessageResolver.msg(
                  "csv.error.row.required", prefix, MessageResolver.msg("journal.field.subject")));
        } else {
          subject = row.subject().trim();
          if (subject.length() > 255) {
            errors.add(MessageResolver.msg("csv.error.row.subjectMax", prefix));
          }
        }
      }

      // 説明（任意: 列あり空欄＝クリア、列なし＝維持）
      String description = existingIssue != null ? existingIssue.getDescription() : null;
      if (!isUpdate) {
        description = isBlank(row.description()) ? null : row.description();
      } else if (presentColumns.contains("description")) {
        description = isBlank(row.description()) ? null : row.description();
      }

      // 担当者・担当グループ（完全排他: 同一行での同時指定はエラー、部分更新で片方指定時は反対側を自動クリア）
      boolean rowHasAssignee =
          (!isUpdate || presentColumns.contains("assignee")) && !isBlank(row.assigneeUsername());
      boolean rowHasAssigneeGroup =
          (!isUpdate || presentColumns.contains("assigneeGroup"))
              && !isBlank(row.assigneeGroupName());
      if (rowHasAssignee && rowHasAssigneeGroup) {
        errors.add(MessageResolver.msg("csv.error.row.assigneeExclusive", prefix));
      }

      User assignee = existingIssue != null ? existingIssue.getAssignee() : null;
      if (!isUpdate || presentColumns.contains("assignee")) {
        if (isBlank(row.assigneeUsername())) {
          assignee = null;
        } else {
          assignee = usersByUsername.get(row.assigneeUsername().trim());
          if (assignee == null) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.masterNotFound",
                    prefix,
                    MessageResolver.msg("journal.field.assigneeId"),
                    MessageResolver.msg("journal.field.assigneeId"),
                    row.assigneeUsername()));
          }
        }
      }

      UserGroup assigneeGroup = existingIssue != null ? existingIssue.getAssigneeGroup() : null;
      if (!isUpdate || presentColumns.contains("assigneeGroup")) {
        if (isBlank(row.assigneeGroupName())) {
          assigneeGroup = null;
        } else {
          assigneeGroup = groupsByName.get(row.assigneeGroupName().trim());
          if (assigneeGroup == null) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.masterNotFound",
                    prefix,
                    MessageResolver.msg("journal.field.assigneeGroupId"),
                    MessageResolver.msg("journal.field.assigneeGroupId"),
                    row.assigneeGroupName()));
          }
        }
      }

      // 部分更新 CSV で片方の列のみ指定された場合は、反対側の既存担当を自動クリアして排他を維持する
      if (rowHasAssignee && !rowHasAssigneeGroup) {
        assigneeGroup = null;
      } else if (rowHasAssigneeGroup && !rowHasAssignee) {
        assignee = null;
      }

      // 対象バージョン（任意・同プロジェクト内）
      Version version = existingIssue != null ? existingIssue.getVersion() : null;
      if (!isUpdate || presentColumns.contains("version")) {
        if (isBlank(row.versionName())) {
          version = null;
        } else if (targetProject != null) {
          Map<String, Version> projectVersions =
              versionsByProject.computeIfAbsent(
                  targetProject.getId(),
                  pid -> {
                    Map<String, Version> map = new HashMap<>();
                    for (Version v : versionRepository.findByProjectIdOrderByDueDateAscIdAsc(pid)) {
                      map.put(v.getName(), v);
                    }
                    return map;
                  });
          version = projectVersions.get(row.versionName().trim());
          if (version == null) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.versionNotFound",
                    prefix,
                    targetProject.getIdentifier(),
                    row.versionName()));
          } else {
            Long existingVersionId =
                (isUpdate && existingIssue != null && existingIssue.getVersion() != null)
                    ? existingIssue.getVersion().getId()
                    : null;
            if ((!isUpdate || !version.getId().equals(existingVersionId))
                && !"OPEN".equalsIgnoreCase(version.getStatus())) {
              errors.add(
                  MessageResolver.msg(
                      "csv.error.row.versionLockedOrClosed", prefix, version.getName()));
            }
          }
        }
      }

      // 親チケットID（任意）
      Issue parent = existingIssue != null ? existingIssue.getParent() : null;
      if (!isUpdate || presentColumns.contains("parentId")) {
        if (isBlank(row.parentId())) {
          parent = null;
        } else {
          Long parentId = parsePositiveLong(row.parentId());
          if (parentId == null) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.positiveInt",
                    prefix,
                    MessageResolver.msg("journal.field.parentId"),
                    row.parentId()));
          } else if (existingIssue != null && existingIssue.getId().equals(parentId)) {
            errors.add(MessageResolver.msg("csv.error.row.selfParent", prefix));
          } else {
            parent = preloadedIssues.get(parentId);
            if (parent == null) {
              errors.add(MessageResolver.msg("csv.error.row.parentNotFound", prefix, parentId));
            } else if (existingIssue != null
                && hasIssueCycle(
                    existingIssue.getId(), parent, plannedParentById, preloadedIssues)) {
              errors.add(MessageResolver.msg("csv.error.row.parentCycle", prefix));
            } else {
              Long existingParentId =
                  (isUpdate && existingIssue != null && existingIssue.getParent() != null)
                      ? existingIssue.getParent().getId()
                      : null;
              if (!isUpdate || !parent.getId().equals(existingParentId)) {
                authorizationService.requireProjectPermission(
                    parent.getProject().getId(), operatorUserId, "ISSUE_EDIT");
              }
            }
          }
        }
      }

      // 開始予定日（任意）
      LocalDate startDate = existingIssue != null ? existingIssue.getStartDate() : null;
      boolean dateError = false;
      if (!isUpdate || presentColumns.contains("startDate")) {
        if (isBlank(row.startDate())) {
          startDate = null;
        } else {
          try {
            startDate = LocalDate.parse(row.startDate().trim());
          } catch (DateTimeParseException ex) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.dateFormat",
                    prefix,
                    MessageResolver.msg("journal.field.startDate"),
                    row.startDate()));
            dateError = true;
          }
        }
      }

      // 期日（任意）
      LocalDate dueDate = existingIssue != null ? existingIssue.getDueDate() : null;
      if (!isUpdate || presentColumns.contains("dueDate")) {
        if (isBlank(row.dueDate())) {
          dueDate = null;
        } else {
          try {
            dueDate = LocalDate.parse(row.dueDate().trim());
          } catch (DateTimeParseException ex) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.dateFormat",
                    prefix,
                    MessageResolver.msg("journal.field.dueDate"),
                    row.dueDate()));
            dateError = true;
          }
        }
      }
      if (!dateError && startDate != null && dueDate != null && startDate.isAfter(dueDate)) {
        errors.add(MessageResolver.msg("csv.error.row.startAfterDue", prefix, startDate, dueDate));
      }

      // 開始日（実績・任意）
      LocalDate actualStartDate = existingIssue != null ? existingIssue.getActualStartDate() : null;
      boolean actualDateError = false;
      if (!isUpdate || presentColumns.contains("actualStartDate")) {
        if (isBlank(row.actualStartDate())) {
          actualStartDate = null;
        } else {
          try {
            actualStartDate = LocalDate.parse(row.actualStartDate().trim());
          } catch (DateTimeParseException ex) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.dateFormat",
                    prefix,
                    MessageResolver.msg("journal.field.actualStartDate"),
                    row.actualStartDate()));
            actualDateError = true;
          }
        }
      }

      // 完了日（実績・任意）
      LocalDate actualEndDate = existingIssue != null ? existingIssue.getActualEndDate() : null;
      boolean explicitlyProvidedActualEnd = false;
      if (!isUpdate || presentColumns.contains("actualEndDate")) {
        if (isBlank(row.actualEndDate())) {
          actualEndDate = null;
        } else {
          try {
            actualEndDate = LocalDate.parse(row.actualEndDate().trim());
            explicitlyProvidedActualEnd = true;
          } catch (DateTimeParseException ex) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.dateFormat",
                    prefix,
                    MessageResolver.msg("journal.field.actualEndDate"),
                    row.actualEndDate()));
            actualDateError = true;
          }
        }
      }
      if (!actualDateError) {
        String oldStatusName = existingIssue != null ? existingIssue.getStatus().getName() : null;
        IssueStatus effectiveCsvStatus =
            (isUpdate
                    && existingIssue != null
                    && issueRollupService.hasChildren(existingIssue.getId()))
                ? existingIssue.getStatus()
                : status;
        String newStatusName = effectiveCsvStatus != null ? effectiveCsvStatus.getName() : null;
        IssueActualDateService.ResolvedActualDates resolvedActual =
            issueActualDateService.resolveForStatusTransition(
                oldStatusName,
                newStatusName,
                actualStartDate,
                actualEndDate,
                explicitlyProvidedActualEnd);
        actualStartDate = resolvedActual.actualStartDate();
        actualEndDate = resolvedActual.actualEndDate();
        if (actualStartDate != null
            && actualEndDate != null
            && actualStartDate.isAfter(actualEndDate)) {
          errors.add(
              MessageResolver.msg(
                  "csv.error.row.actualStartAfterEnd", prefix, actualStartDate, actualEndDate));
        }
      }

      // 予定工数（任意）
      BigDecimal estimatedHours = existingIssue != null ? existingIssue.getEstimatedHours() : null;
      if (!isUpdate || presentColumns.contains("estimatedHours")) {
        if (isBlank(row.estimatedHours())) {
          estimatedHours = null;
        } else {
          try {
            estimatedHours = new BigDecimal(row.estimatedHours().trim());
            if (estimatedHours.compareTo(BigDecimal.ZERO) < 0) {
              errors.add(
                  MessageResolver.msg("csv.error.row.estimatedMin", prefix, row.estimatedHours()));
            } else {
              BigDecimal normalized = estimatedHours.stripTrailingZeros();
              int integerDigits = Math.max(1, normalized.precision() - normalized.scale());
              int fractionDigits = Math.max(0, normalized.scale());
              if (integerDigits > 6 || fractionDigits > 2) {
                errors.add(
                    MessageResolver.msg(
                        "csv.error.row.estimatedDigits", prefix, row.estimatedHours()));
              }
            }
          } catch (NumberFormatException ex) {
            errors.add(
                MessageResolver.msg(
                    "csv.error.row.estimatedNumeric", prefix, row.estimatedHours()));
          }
        }
      }

      // 進捗率（新規時は省略可=0、UPSERT時は列あり空欄エラー・列なし維持）
      short doneRatio = existingIssue != null ? existingIssue.getDoneRatio() : 0;
      if (isUpdate) {
        if (presentColumns.contains("doneRatio")) {
          if (isBlank(row.doneRatio())) {
            errors.add(MessageResolver.msg("csv.error.row.doneRatioRequired", prefix));
          } else {
            Short parsed = parseDoneRatio(row.doneRatio());
            if (parsed == null) {
              errors.add(
                  MessageResolver.msg("csv.error.row.doneRatioInvalid", prefix, row.doneRatio()));
            } else {
              doneRatio = parsed;
            }
          }
        }
      } else if (!isBlank(row.doneRatio())) {
        Short parsed = parseDoneRatio(row.doneRatio());
        if (parsed == null) {
          errors.add(
              MessageResolver.msg("csv.error.row.doneRatioInvalid", prefix, row.doneRatio()));
        } else {
          doneRatio = parsed;
        }
      }

      plannedRows.add(
          new PlannedImportRow(
              isUpdate,
              existingIssue,
              targetProject,
              tracker,
              status,
              priority,
              subject,
              description,
              assignee,
              assigneeGroup,
              version,
              parent,
              startDate,
              dueDate,
              actualStartDate,
              actualEndDate,
              estimatedHours,
              doneRatio));
    }

    if (!errors.isEmpty()) {
      throw new BulkValidationException(MessageResolver.msg("csv.error.validationFailed"), errors);
    }

    User operator =
        userRepository
            .findById(operatorUserId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", operatorUserId)));

    int createdCount = 0;
    int updatedCount = 0;
    List<Issue> savedIssues = new ArrayList<>();
    Set<Long> affectedParentIds = new LinkedHashSet<>();

    for (PlannedImportRow planned : plannedRows) {
      if (planned.isUpdate()) {
        Issue issue = planned.existingIssue();
        boolean hasChildren = issueRollupService.hasChildren(issue.getId());
        Long oldParentId = issue.getParent() != null ? issue.getParent().getId() : null;
        List<Map<String, Object>> details = new ArrayList<>();
        recordDiff(details, "trackerId", issue.getTracker().getId(), planned.tracker().getId());
        if (!hasChildren) {
          recordDiff(details, "statusId", issue.getStatus().getId(), planned.status().getId());
        }
        recordDiff(details, "priorityId", issue.getPriority().getId(), planned.priority().getId());
        recordDiff(details, "subject", issue.getSubject(), planned.subject());
        recordDiff(details, "description", issue.getDescription(), planned.description());
        recordDiff(
            details,
            "assigneeId",
            issue.getAssignee() != null ? issue.getAssignee().getId() : null,
            planned.assignee() != null ? planned.assignee().getId() : null);
        recordDiff(
            details,
            "assigneeGroupId",
            issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getId() : null,
            planned.assigneeGroup() != null ? planned.assigneeGroup().getId() : null);
        recordDiff(
            details,
            "versionId",
            issue.getVersion() != null ? issue.getVersion().getId() : null,
            planned.version() != null ? planned.version().getId() : null);
        recordDiff(
            details,
            "parentId",
            oldParentId,
            planned.parent() != null ? planned.parent().getId() : null);
        recordDiff(
            details,
            "startDate",
            formatDate(issue.getStartDate()),
            formatDate(planned.startDate()));
        recordDiff(
            details, "dueDate", formatDate(issue.getDueDate()), formatDate(planned.dueDate()));
        recordDiff(
            details,
            "actualStartDate",
            formatDate(issue.getActualStartDate()),
            formatDate(planned.actualStartDate()));
        recordDiff(
            details,
            "actualEndDate",
            formatDate(issue.getActualEndDate()),
            formatDate(planned.actualEndDate()));
        if (!hasChildren) {
          recordDiff(
              details,
              "estimatedHours",
              formatDecimal(issue.getEstimatedHours()),
              formatDecimal(planned.estimatedHours()));
          recordDiff(details, "doneRatio", issue.getDoneRatio(), planned.doneRatio());
        }

        applyPlannedFields(issue, planned, hasChildren);
        Issue saved = issueRepository.save(issue);
        if (oldParentId != null) {
          affectedParentIds.add(oldParentId);
        }
        if (saved.getParent() != null) {
          affectedParentIds.add(saved.getParent().getId());
        }
        if (!details.isEmpty()) {
          IssueJournal journal = new IssueJournal();
          journal.setIssue(saved);
          journal.setUser(operator);
          journal.setNotes(null);
          journal.setDetails(details);
          issueJournalRepository.save(journal);
        }
        updatedCount++;
        savedIssues.add(saved);
      } else {
        Issue issue = new Issue();
        issue.setAuthor(operator);
        issue.setProject(planned.project());
        applyPlannedFields(issue, planned, false);
        Issue saved = issueRepository.save(issue);
        if (saved.getParent() != null) {
          affectedParentIds.add(saved.getParent().getId());
        }
        createdCount++;
        savedIssues.add(saved);
      }
    }

    issueRepository.flush();
    issueRollupService.recalculateAncestors(affectedParentIds, operator);

    List<IssueResponse> resultIssues = new ArrayList<>(savedIssues.size());
    for (Issue saved : savedIssues) {
      Issue latest = issueRepository.findById(saved.getId()).orElse(saved);
      resultIssues.add(
          IssueResponse.from(latest, 0, issueRollupService.hasChildren(latest.getId())));
    }

    log.info(
        "CSVからチケットをインポートしました: total={}, created={}, updated={}, operatorUserId={}",
        resultIssues.size(),
        createdCount,
        updatedCount,
        operatorUserId);
    return new IssueCsvImportResponse(
        resultIssues.size(), createdCount, updatedCount, resultIssues);
  }

  private void applyPlannedFields(Issue issue, PlannedImportRow planned, boolean preserveRollup) {
    issue.setTracker(planned.tracker());
    if (!preserveRollup) {
      issue.setStatus(planned.status());
    }
    issue.setPriority(planned.priority());
    issue.setSubject(planned.subject());
    issue.setDescription(planned.description());
    issue.setAssignee(planned.assignee());
    issue.setAssigneeGroup(planned.assigneeGroup());
    issue.setVersion(planned.version());
    issue.setParent(planned.parent());
    issue.setStartDate(planned.startDate());
    issue.setDueDate(planned.dueDate());
    issue.setActualStartDate(planned.actualStartDate());
    issue.setActualEndDate(planned.actualEndDate());
    if (!preserveRollup) {
      issue.setEstimatedHours(planned.estimatedHours());
      issue.setDoneRatio(planned.doneRatio());
    }
  }

  private boolean isBlank(String value) {
    return value == null || value.isBlank();
  }

  private Long parsePositiveLong(String value) {
    try {
      long parsed = Long.parseLong(value.trim());
      return parsed > 0 ? parsed : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private Short parseDoneRatio(String value) {
    try {
      int parsed = Integer.parseInt(value.trim());
      if (parsed < 0 || parsed > 100) {
        return null;
      }
      return (short) parsed;
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  private record PlannedImportRow(
      boolean isUpdate,
      Issue existingIssue,
      Project project,
      Tracker tracker,
      IssueStatus status,
      Priority priority,
      String subject,
      String description,
      User assignee,
      UserGroup assigneeGroup,
      Version version,
      Issue parent,
      LocalDate startDate,
      LocalDate dueDate,
      LocalDate actualStartDate,
      LocalDate actualEndDate,
      BigDecimal estimatedHours,
      short doneRatio) {}

  private void applyBulkActualDates(
      Issue issue,
      IssueBulkEditRequest request,
      String oldStatusName,
      String newStatusName,
      List<Map<String, Object>> details) {
    LocalDate oldActualStart = issue.getActualStartDate();
    LocalDate oldActualEnd = issue.getActualEndDate();
    LocalDate candidateStart =
        request.clearActualStartDate()
            ? null
            : (request.actualStartDate() != null ? request.actualStartDate() : oldActualStart);
    LocalDate candidateEnd =
        request.clearActualEndDate()
            ? null
            : (request.actualEndDate() != null ? request.actualEndDate() : oldActualEnd);
    IssueActualDateService.ResolvedActualDates resolved =
        issueActualDateService.resolveForStatusTransition(
            oldStatusName,
            newStatusName,
            candidateStart,
            candidateEnd,
            request.actualEndDate() != null);
    issue.setActualStartDate(resolved.actualStartDate());
    issue.setActualEndDate(resolved.actualEndDate());
    recordDiff(
        details,
        "actualStartDate",
        formatDate(oldActualStart),
        formatDate(resolved.actualStartDate()));
    recordDiff(
        details, "actualEndDate", formatDate(oldActualEnd), formatDate(resolved.actualEndDate()));
  }

  /**
   * 変更前後の値を比較し、差異がある場合に履歴詳細リストへ追加します。
   *
   * @param details 差分リスト
   * @param field フィールド名
   * @param oldVal 変更前の値
   * @param newVal 変更後の値
   */
  protected void recordDiff(
      List<Map<String, Object>> details, String field, Object oldVal, Object newVal) {
    if (!Objects.equals(oldVal, newVal)) {
      details.add(
          Map.of(
              "field",
              field,
              "oldValue",
              oldVal != null ? oldVal : "",
              "newValue",
              newVal != null ? newVal : ""));
    }
  }

  /**
   * 日付を履歴記録用の文字列へ正規化します。
   *
   * @param date 日付
   * @return ISO 形式文字列または null
   */
  protected String formatDate(LocalDate date) {
    return date != null ? date.toString() : null;
  }

  /**
   * 小数値を履歴記録用の文字列へ正規化します。
   *
   * @param value 小数値
   * @return 末尾ゼロを正規化した文字列または null
   */
  protected String formatDecimal(BigDecimal value) {
    return IssueJournalRecorder.formatDecimal(value);
  }

  /**
   * 指定プロジェクトに対する権限有無を判定します（例外を送出せず真偽値を返却）。
   *
   * @param projectId プロジェクト ID
   * @param userId ユーザー ID
   * @param permission 権限コード
   * @return 権限がある場合 true
   */
  protected boolean hasProjectPermission(Long projectId, Long userId, String permission) {
    return authorizationService.hasProjectPermission(projectId, userId, permission);
  }

  private boolean hasIssueCycle(
      Long issueId,
      Issue candidateParent,
      Map<Long, Long> plannedParentById,
      Map<Long, Issue> preloadedIssues) {
    Set<Long> visited = new HashSet<>();
    Long cursorId = candidateParent != null ? candidateParent.getId() : null;
    while (cursorId != null) {
      if (issueId.equals(cursorId)) {
        return true;
      }
      if (!visited.add(cursorId)) {
        break;
      }
      if (plannedParentById.containsKey(cursorId)) {
        cursorId = plannedParentById.get(cursorId);
        continue;
      }
      Issue cursorIssue = preloadedIssues.get(cursorId);
      if (cursorIssue == null) {
        cursorIssue = issueRepository.findById(cursorId).orElse(null);
      }
      cursorId =
          cursorIssue != null && cursorIssue.getParent() != null
              ? cursorIssue.getParent().getId()
              : null;
    }
    return false;
  }
}
