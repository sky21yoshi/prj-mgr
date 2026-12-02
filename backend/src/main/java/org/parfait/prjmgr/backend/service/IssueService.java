package org.parfait.prjmgr.backend.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ConflictException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRelationRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.IssueWatcherRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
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
  private final IssueJournalRepository issueJournalRepository;
  private final IssueRelationRepository issueRelationRepository;
  private final IssueWatcherRepository issueWatcherRepository;
  private final AuthorizationService authorizationService;

  public IssueService(
      IssueRepository issueRepository,
      ProjectRepository projectRepository,
      TrackerRepository trackerRepository,
      IssueStatusRepository issueStatusRepository,
      PriorityRepository priorityRepository,
      VersionRepository versionRepository,
      UserRepository userRepository,
      IssueJournalRepository issueJournalRepository,
      IssueRelationRepository issueRelationRepository,
      IssueWatcherRepository issueWatcherRepository,
      AuthorizationService authorizationService) {
    this.issueRepository = issueRepository;
    this.projectRepository = projectRepository;
    this.trackerRepository = trackerRepository;
    this.issueStatusRepository = issueStatusRepository;
    this.priorityRepository = priorityRepository;
    this.versionRepository = versionRepository;
    this.userRepository = userRepository;
    this.issueJournalRepository = issueJournalRepository;
    this.issueRelationRepository = issueRelationRepository;
    this.issueWatcherRepository = issueWatcherRepository;
    this.authorizationService = authorizationService;
  }

  /** 条件を指定してチケット一覧をページング検索します。 */
  @Transactional(readOnly = true)
  public Page<IssueResponse> searchIssues(
      Long projectId,
      Long statusId,
      Long trackerId,
      Long priorityId,
      Long assigneeId,
      Long versionId,
      String keyword,
      Long userId,
      Pageable pageable) {
    Specification<Issue> spec = (root, query, cb) -> cb.conjunction();
    if (!authorizationService.isSystemAdmin(userId)) {
      List<Long> memberProjectIds = authorizationService.findMemberProjectIds(userId);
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
    if (trackerId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("tracker").get("id"), trackerId));
    }
    if (priorityId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("priority").get("id"), priorityId));
    }
    if (assigneeId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("assignee").get("id"), assigneeId));
    }
    if (versionId != null) {
      spec = spec.and((root, query, cb) -> cb.equal(root.get("version").get("id"), versionId));
    }
    if (keyword != null && !keyword.isBlank()) {
      String pattern = "%" + keyword.toLowerCase() + "%";
      spec =
          spec.and(
              (root, query, cb) ->
                  cb.or(
                      cb.like(cb.lower(root.get("subject")), pattern),
                      cb.like(cb.lower(root.get("description")), pattern)));
    }
    return issueRepository.findAll(spec, pageable).map(IssueResponse::from);
  }

  @Transactional(readOnly = true)
  public IssueResponse findIssue(Long id, Long userId) {
    Issue issue = getIssueEntity(id);
    authorizationService.requireProjectView(issue.getProject(), userId);
    return IssueResponse.from(issue);
  }

  @Transactional
  public IssueResponse createIssue(IssueRequest request, Long authorUserId) {
    authorizationService.requireProjectPermission(
        request.projectId(), authorUserId, "ISSUE_CREATE");
    User author = getUserEntity(authorUserId);
    Issue issue = new Issue();
    issue.setAuthor(author);
    applyIssueFields(issue, request);
    Issue saved = issueRepository.save(issue);
    log.info(
        "チケットを作成しました: issueId={}, projectId={}, authorUserId={}",
        saved.getId(),
        saved.getProject().getId(),
        authorUserId);
    return IssueResponse.from(saved);
  }

  @Transactional
  public IssueResponse updateIssue(Long id, IssueRequest request, Long editorUserId) {
    Issue issue = getIssueEntity(id);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), editorUserId, "ISSUE_EDIT");
    if (!issue.getProject().getId().equals(request.projectId())) {
      authorizationService.requireProjectPermission(
          request.projectId(), editorUserId, "ISSUE_EDIT");
    }
    User editor = getUserEntity(editorUserId);
    if (request.parentId() != null && request.parentId().equals(id)) {
      throw new IllegalArgumentException("自分自身を親チケットに設定できません");
    }

    String oldSubject = issue.getSubject();
    Long oldStatusId = issue.getStatus().getId();
    Long oldAssigneeId = issue.getAssignee() != null ? issue.getAssignee().getId() : null;
    short oldDoneRatio = issue.getDoneRatio();

    applyIssueFields(issue, request);
    Issue saved = issueRepository.save(issue);

    List<Map<String, Object>> details = new ArrayList<>();
    recordDiff(details, "subject", oldSubject, saved.getSubject());
    recordDiff(details, "statusId", oldStatusId, saved.getStatus().getId());
    recordDiff(
        details,
        "assigneeId",
        oldAssigneeId,
        saved.getAssignee() != null ? saved.getAssignee().getId() : null);
    recordDiff(details, "doneRatio", oldDoneRatio, saved.getDoneRatio());

    boolean hasNotes = request.notes() != null && !request.notes().isBlank();
    if (hasNotes || !details.isEmpty()) {
      IssueJournal journal = new IssueJournal();
      journal.setIssue(saved);
      journal.setUser(editor);
      journal.setNotes(hasNotes ? request.notes() : null);
      journal.setDetails(details);
      issueJournalRepository.save(journal);
    }

    log.info(
        "チケットを更新しました: issueId={}, editorUserId={}, diffCount={}",
        saved.getId(),
        editorUserId,
        details.size());
    return IssueResponse.from(saved);
  }

  @Transactional
  public void deleteIssue(Long id, Long operatorUserId) {
    Issue issue = getIssueEntity(id);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), operatorUserId, "ISSUE_DELETE");
    issueRepository.delete(issue);
    log.info("チケットを削除しました: issueId={}, operatorUserId={}", id, operatorUserId);
  }

  @Transactional(readOnly = true)
  public List<IssueJournalResponse> findJournals(Long issueId, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    return issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(issueId).stream()
        .map(IssueJournalResponse::from)
        .toList();
  }

  @Transactional
  public IssueJournalResponse addComment(Long issueId, IssueJournalRequest request, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(issue.getProject().getId(), userId, "ISSUE_EDIT");
    User user = getUserEntity(userId);
    IssueJournal journal = new IssueJournal();
    journal.setIssue(issue);
    journal.setUser(user);
    journal.setNotes(request.notes());
    return IssueJournalResponse.from(issueJournalRepository.save(journal));
  }

  @Transactional(readOnly = true)
  public List<IssueRelationResponse> findRelations(Long issueId, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    return issueRelationRepository.findByIssueFromIdOrIssueToId(issueId, issueId).stream()
        .map(IssueRelationResponse::from)
        .toList();
  }

  @Transactional
  public IssueRelationResponse addRelation(
      Long issueId, IssueRelationRequest request, Long operatorUserId) {
    if (issueId.equals(request.issueToId())) {
      throw new IllegalArgumentException("同じチケット同士は関連付けできません");
    }
    Issue from = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(
        from.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    Issue to = getIssueEntity(request.issueToId());
    if (issueRelationRepository.existsByIssueFromIdAndIssueToIdAndRelationType(
        issueId, request.issueToId(), request.relationType())) {
      throw new ConflictException("同じ関連チケットが既に登録されています");
    }
    IssueRelation relation = new IssueRelation();
    relation.setIssueFrom(from);
    relation.setIssueTo(to);
    relation.setRelationType(request.relationType());
    return IssueRelationResponse.from(issueRelationRepository.save(relation));
  }

  @Transactional
  public void deleteRelation(Long issueId, Long relationId, Long operatorUserId) {
    Issue from = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(
        from.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    IssueRelation relation =
        issueRelationRepository
            .findById(relationId)
            .filter(
                r ->
                    r.getIssueFrom().getId().equals(issueId)
                        || r.getIssueTo().getId().equals(issueId))
            .orElseThrow(() -> new ResourceNotFoundException("関連チケットが見つかりません: " + relationId));
    issueRelationRepository.delete(relation);
  }

  @Transactional(readOnly = true)
  public List<IssueWatcherResponse> findWatchers(Long issueId, Long userId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    return issueWatcherRepository.findByIdIssueId(issueId).stream()
        .map(IssueWatcherResponse::from)
        .toList();
  }

  @Transactional
  public IssueWatcherResponse addWatcher(Long issueId, Long userId, Long operatorUserId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    User user = getUserEntity(userId);
    IssueWatcherId id = new IssueWatcherId(issueId, userId);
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

  @Transactional
  public void removeWatcher(Long issueId, Long userId, Long operatorUserId) {
    Issue issue = getIssueEntity(issueId);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    IssueWatcherId id = new IssueWatcherId(issueId, userId);
    IssueWatcher watcher =
        issueWatcherRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("ウォッチャーが見つかりません"));
    issueWatcherRepository.delete(watcher);
  }

  private void applyIssueFields(Issue issue, IssueRequest request) {
    Project project =
        projectRepository
            .findById(request.projectId())
            .orElseThrow(
                () -> new ResourceNotFoundException("プロジェクトが見つかりません: " + request.projectId()));
    Tracker tracker =
        trackerRepository
            .findById(request.trackerId())
            .orElseThrow(
                () -> new ResourceNotFoundException("トラッカーが見つかりません: " + request.trackerId()));
    IssueStatus status =
        issueStatusRepository
            .findById(request.statusId())
            .orElseThrow(
                () -> new ResourceNotFoundException("ステータスが見つかりません: " + request.statusId()));
    Priority priority =
        priorityRepository
            .findById(request.priorityId())
            .orElseThrow(
                () -> new ResourceNotFoundException("優先度が見つかりません: " + request.priorityId()));

    issue.setProject(project);
    issue.setTracker(tracker);
    issue.setStatus(status);
    issue.setPriority(priority);
    issue.setParent(request.parentId() != null ? getIssueEntity(request.parentId()) : null);
    issue.setVersion(request.versionId() != null ? getVersionEntity(request.versionId()) : null);
    issue.setSubject(request.subject());
    issue.setDescription(request.description());
    issue.setAssignee(request.assigneeId() != null ? getUserEntity(request.assigneeId()) : null);
    issue.setStartDate(request.startDate());
    issue.setDueDate(request.dueDate());
    issue.setEstimatedHours(request.estimatedHours());
    if (request.doneRatio() != null) {
      issue.setDoneRatio(request.doneRatio());
    }
  }

  private void recordDiff(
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

  private Issue getIssueEntity(Long id) {
    return issueRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("チケットが見つかりません: " + id));
  }

  private Version getVersionEntity(Long id) {
    return versionRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("バージョンが見つかりません: " + id));
  }

  private User getUserEntity(Long id) {
    return userRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + id));
  }
}
