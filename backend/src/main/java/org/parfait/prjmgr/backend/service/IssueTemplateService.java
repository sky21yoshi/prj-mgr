package org.parfait.prjmgr.backend.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.parfait.prjmgr.backend.dto.BulkIssueCreateRequest;
import org.parfait.prjmgr.backend.dto.BulkIssueCreateResponse;
import org.parfait.prjmgr.backend.dto.IssueRequest;
import org.parfait.prjmgr.backend.dto.IssueResponse;
import org.parfait.prjmgr.backend.dto.IssueTemplateItemRequest;
import org.parfait.prjmgr.backend.dto.IssueTemplateRequest;
import org.parfait.prjmgr.backend.dto.IssueTemplateResponse;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.IssueTemplate;
import org.parfait.prjmgr.backend.entity.IssueTemplateItem;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.IssueTemplateRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** チケットテンプレート管理およびテンプレートからの一括チケット起票を担当するサービス。 */
@Service
public class IssueTemplateService {

  private static final Logger log = LoggerFactory.getLogger(IssueTemplateService.class);

  private final IssueTemplateRepository templateRepository;
  private final ProjectRepository projectRepository;
  private final TrackerRepository trackerRepository;
  private final IssueStatusRepository statusRepository;
  private final PriorityRepository priorityRepository;
  private final UserRepository userRepository;
  private final VersionRepository versionRepository;
  private final IssueRepository issueRepository;
  private final AuthorizationService authorizationService;
  private final IssueService issueService;

  public IssueTemplateService(
      IssueTemplateRepository templateRepository,
      ProjectRepository projectRepository,
      TrackerRepository trackerRepository,
      IssueStatusRepository statusRepository,
      PriorityRepository priorityRepository,
      UserRepository userRepository,
      VersionRepository versionRepository,
      IssueRepository issueRepository,
      AuthorizationService authorizationService,
      IssueService issueService) {
    this.templateRepository = templateRepository;
    this.projectRepository = projectRepository;
    this.trackerRepository = trackerRepository;
    this.statusRepository = statusRepository;
    this.priorityRepository = priorityRepository;
    this.userRepository = userRepository;
    this.versionRepository = versionRepository;
    this.issueRepository = issueRepository;
    this.authorizationService = authorizationService;
    this.issueService = issueService;
  }

  /**
   * 閲覧権限に応じたチケットテンプレート一覧を取得します。
   *
   * @param projectId 対象プロジェクト ID（任意）
   * @param activeOnly 有効なもののみ取得する場合は {@code true}
   * @param userId 操作ユーザー ID
   * @return テンプレート一覧
   */
  @Transactional(readOnly = true)
  public List<IssueTemplateResponse> listTemplates(
      Long projectId, boolean activeOnly, Long userId) {
    List<IssueTemplate> templates;
    if (projectId != null) {
      Project project = getProjectEntity(projectId);
      authorizationService.requireProjectView(project, userId);
      templates = templateRepository.findForProject(projectId, activeOnly);
    } else if (authorizationService.isSystemAdmin(userId)) {
      templates = templateRepository.findAllFiltered(activeOnly);
    } else {
      List<Long> memberProjectIds = authorizationService.findMemberProjectIds(userId);
      templates =
          memberProjectIds.isEmpty()
              ? templateRepository.findPublicOrGlobal(activeOnly)
              : templateRepository.findVisibleForUser(memberProjectIds, activeOnly);
    }
    return templates.stream().map(IssueTemplateResponse::from).toList();
  }

  /**
   * 指定されたテンプレートの詳細を取得します。
   *
   * @param id テンプレート ID
   * @param userId 操作ユーザー ID
   * @return テンプレート詳細
   */
  @Transactional(readOnly = true)
  public IssueTemplateResponse findTemplate(Long id, Long userId) {
    IssueTemplate template = getTemplateEntity(id);
    if (template.getProject() != null) {
      authorizationService.requireProjectView(template.getProject(), userId);
    }
    return IssueTemplateResponse.from(template);
  }

  /**
   * 新しいチケットテンプレートを登録します。
   *
   * @param request 作成リクエスト
   * @param operatorUserId 操作ユーザー ID
   * @return 作成されたテンプレート
   */
  @Transactional
  public IssueTemplateResponse createTemplate(IssueTemplateRequest request, Long operatorUserId) {
    requireTemplateManagePermission(request.projectId(), operatorUserId);
    User creator = getUserEntity(operatorUserId);

    IssueTemplate template = new IssueTemplate();
    template.setCreatedBy(creator);
    applyTemplateFields(template, request);
    IssueTemplate saved = templateRepository.save(template);
    log.info(
        "チケットテンプレートを作成しました: templateId={}, projectId={}, operatorUserId={}",
        saved.getId(),
        saved.getProject() != null ? saved.getProject().getId() : null,
        operatorUserId);
    return IssueTemplateResponse.from(saved);
  }

  /**
   * 既存のチケットテンプレートを更新します。
   *
   * @param id テンプレート ID
   * @param request 更新リクエスト
   * @param operatorUserId 操作ユーザー ID
   * @return 更新後のテンプレート
   */
  @Transactional
  public IssueTemplateResponse updateTemplate(
      Long id, IssueTemplateRequest request, Long operatorUserId) {
    IssueTemplate template = getTemplateEntity(id);
    Long oldProjectId = template.getProject() != null ? template.getProject().getId() : null;
    requireTemplateManagePermission(oldProjectId, operatorUserId);
    if (!Objects.equals(oldProjectId, request.projectId())) {
      requireTemplateManagePermission(request.projectId(), operatorUserId);
    }
    applyTemplateFields(template, request);
    IssueTemplate saved = templateRepository.save(template);
    log.info("チケットテンプレートを更新しました: templateId={}, operatorUserId={}", saved.getId(), operatorUserId);
    return IssueTemplateResponse.from(saved);
  }

  /**
   * 指定されたチケットテンプレートを削除します。
   *
   * @param id テンプレート ID
   * @param operatorUserId 操作ユーザー ID
   */
  @Transactional
  public void deleteTemplate(Long id, Long operatorUserId) {
    IssueTemplate template = getTemplateEntity(id);
    Long projectId = template.getProject() != null ? template.getProject().getId() : null;
    requireTemplateManagePermission(projectId, operatorUserId);
    templateRepository.delete(template);
    log.info("チケットテンプレートを削除しました: templateId={}, operatorUserId={}", id, operatorUserId);
  }

  /**
   * テンプレート内の全明細から複数チケットを単一トランザクションで一括起票します。
   *
   * @param templateId テンプレート ID
   * @param request 一括起票リクエスト
   * @param operatorUserId 実行ユーザー ID
   * @return 作成結果（件数および作成チケット一覧）
   */
  @Transactional
  public BulkIssueCreateResponse bulkCreateIssues(
      Long templateId, BulkIssueCreateRequest request, Long operatorUserId) {
    authorizationService.requireProjectPermission(
        request.projectId(), operatorUserId, "ISSUE_CREATE");
    IssueTemplate template = getTemplateEntity(templateId);
    if (!template.isActive()) {
      throw new IllegalArgumentException("無効化されたテンプレートは一括登録に使用できません");
    }
    if (template.getProject() != null
        && !template.getProject().getId().equals(request.projectId())) {
      throw new AccessDeniedException("他プロジェクト専用のテンプレートは使用できません");
    }
    // 存在チェックおよびプロジェクト整合チェックを全件作成前に実施
    getProjectEntity(request.projectId());
    if (request.versionId() != null) {
      Version version =
          versionRepository
              .findById(request.versionId())
              .orElseThrow(
                  () -> new ResourceNotFoundException("バージョンが見つかりません: " + request.versionId()));
      if (!version.getProject().getId().equals(request.projectId())) {
        throw new IllegalArgumentException("指定されたバージョンは対象プロジェクトに属していません");
      }
    }
    if (request.parentId() != null && !issueRepository.existsById(request.parentId())) {
      throw new ResourceNotFoundException("親チケットが見つかりません: " + request.parentId());
    }

    List<IssueResponse> created = new ArrayList<>();
    for (IssueTemplateItem item : template.getItems()) {
      IssueRequest issueReq =
          new IssueRequest(
              request.projectId(),
              item.getTracker().getId(),
              item.getStatus().getId(),
              item.getPriority().getId(),
              request.parentId(),
              request.versionId(),
              item.getSubject(),
              item.getDescription(),
              request.assigneeId(),
              request.assigneeGroupId(),
              null,
              null,
              item.getEstimatedHours(),
              (short) 0,
              null);
      created.add(issueService.createIssue(issueReq, operatorUserId));
    }
    log.info(
        "テンプレートから一括チケット登録を完了しました: templateId={}, projectId={}, createdCount={}, operatorUserId={}",
        templateId,
        request.projectId(),
        created.size(),
        operatorUserId);
    return new BulkIssueCreateResponse(created.size(), created);
  }

  private void requireTemplateManagePermission(Long projectId, Long operatorUserId) {
    if (projectId == null) {
      authorizationService.requireSystemAdmin(operatorUserId);
    } else {
      getProjectEntity(projectId);
      authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");
    }
  }

  private void applyTemplateFields(IssueTemplate template, IssueTemplateRequest request) {
    Project project = request.projectId() != null ? getProjectEntity(request.projectId()) : null;
    template.setProject(project);
    template.setName(request.name().trim());
    template.setDescription(request.description());
    template.setActive(request.active() == null || request.active());

    List<IssueTemplateItem> newItems = new ArrayList<>();
    int seq = 1;
    for (IssueTemplateItemRequest itemReq : request.items()) {
      IssueTemplateItem item = new IssueTemplateItem();
      item.setDisplayOrder(itemReq.displayOrder() != null ? itemReq.displayOrder() : seq);
      item.setTracker(getTrackerEntity(itemReq.trackerId()));
      item.setStatus(getStatusEntity(itemReq.statusId()));
      item.setPriority(getPriorityEntity(itemReq.priorityId()));
      item.setSubject(itemReq.subject().trim());
      item.setDescription(itemReq.description());
      item.setEstimatedHours(itemReq.estimatedHours());
      newItems.add(item);
      seq++;
    }
    template.replaceItems(newItems);
  }

  private IssueTemplate getTemplateEntity(Long id) {
    return templateRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("チケットテンプレートが見つかりません: " + id));
  }

  private Project getProjectEntity(Long id) {
    return projectRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("プロジェクトが見つかりません: " + id));
  }

  private Tracker getTrackerEntity(Long id) {
    return trackerRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("トラッカーが見つかりません: " + id));
  }

  private IssueStatus getStatusEntity(Long id) {
    return statusRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("ステータスが見つかりません: " + id));
  }

  private Priority getPriorityEntity(Long id) {
    return priorityRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("優先度が見つかりません: " + id));
  }

  private User getUserEntity(Long id) {
    return userRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + id));
  }
}
