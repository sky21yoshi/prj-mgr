package org.parfait.prjmgr.backend.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.parfait.prjmgr.backend.dto.ProjectMemberRequest;
import org.parfait.prjmgr.backend.dto.ProjectMemberResponse;
import org.parfait.prjmgr.backend.dto.ProjectRequest;
import org.parfait.prjmgr.backend.dto.ProjectResponse;
import org.parfait.prjmgr.backend.dto.VersionRequest;
import org.parfait.prjmgr.backend.dto.VersionResponse;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.Version;
import org.parfait.prjmgr.backend.exception.ConflictException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.repository.VersionRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** プロジェクト・メンバー・バージョン管理のビジネスロジックを提供するサービス。 */
@Service
public class ProjectService {

  private static final Logger log = LoggerFactory.getLogger(ProjectService.class);
  private static final Set<String> ALLOWED_VERSION_STATUSES = Set.of("OPEN", "LOCKED", "CLOSED");
  private static final List<String> ADMIN_PERMISSIONS =
      List.of(
          "PROJECT_MANAGE", "ISSUE_VIEW", "ISSUE_CREATE", "ISSUE_EDIT", "ISSUE_DELETE", "TIME_LOG");

  private final ProjectRepository projectRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final VersionRepository versionRepository;
  private final UserRepository userRepository;
  private final RoleRepository roleRepository;
  private final AuthorizationService authorizationService;

  public ProjectService(
      ProjectRepository projectRepository,
      ProjectMemberRepository projectMemberRepository,
      VersionRepository versionRepository,
      UserRepository userRepository,
      RoleRepository roleRepository,
      AuthorizationService authorizationService) {
    this.projectRepository = projectRepository;
    this.projectMemberRepository = projectMemberRepository;
    this.versionRepository = versionRepository;
    this.userRepository = userRepository;
    this.roleRepository = roleRepository;
    this.authorizationService = authorizationService;
  }

  /**
   * ユーザーが閲覧可能なプロジェクト一覧を取得します。
   *
   * <p>システム管理者は全プロジェクト、一般ユーザーは公開プロジェクトおよび自身が所属するプロジェクトのみを取得します。
   *
   * @param userId 閲覧実行ユーザーのID
   * @return 閲覧可能なプロジェクト一覧
   */
  @Transactional(readOnly = true)
  public List<ProjectResponse> findAllProjects(Long userId) {
    return authorizationService.findAccessibleProjects(userId).stream()
        .map(ProjectResponse::from)
        .toList();
  }

  /**
   * 指定されたIDのプロジェクト詳細を取得します。
   *
   * @param id プロジェクトID
   * @param userId 閲覧実行ユーザーのID
   * @return プロジェクト情報
   */
  @Transactional(readOnly = true)
  public ProjectResponse findProject(Long id, Long userId) {
    Project project = getProjectEntity(id);
    authorizationService.requireProjectView(project, userId);
    boolean canManage = authorizationService.hasProjectPermission(id, userId, "PROJECT_MANAGE");
    return ProjectResponse.from(project, canManage);
  }

  /**
   * 新規プロジェクトを作成し、作成者をプロジェクト管理者メンバーとして自動登録します。
   *
   * @param request プロジェクト作成リクエスト
   * @param creatorUserId 作成者のユーザーID
   * @return 作成されたプロジェクト情報
   */
  @Transactional
  public ProjectResponse createProject(ProjectRequest request, Long creatorUserId) {
    if (projectRepository.existsByIdentifier(request.identifier())) {
      throw new ConflictException(
          MessageResolver.msg("project.error.identifierExists", request.identifier()));
    }
    if (request.parentId() != null) {
      Project candidateParent = getProjectEntity(request.parentId());
      authorizationService.requireProjectView(candidateParent, creatorUserId);
    }
    User creator =
        userRepository
            .findById(creatorUserId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", creatorUserId)));

    Project project = new Project();
    applyProjectFields(project, request);
    Project saved = projectRepository.save(project);

    // 作成者が直後からプロジェクトを管理できるよう、管理者ロールでメンバー登録する
    Role adminRole = getOrCreateProjectAdminRole();
    ProjectMember member = new ProjectMember();
    member.setProject(saved);
    member.setUser(creator);
    member.setRoles(Set.of(adminRole));
    projectMemberRepository.save(member);

    log.info(
        "プロジェクトを作成しました: projectId={}, identifier={}, creatorUserId={}",
        saved.getId(),
        saved.getIdentifier(),
        creatorUserId);
    return ProjectResponse.from(saved, true);
  }

  /**
   * プロジェクト情報を更新します。対象プロジェクトの {@code PROJECT_MANAGE} 権限が必要です。
   *
   * @param id プロジェクトID
   * @param request プロジェクト更新リクエスト
   * @param operatorUserId 操作実行ユーザーのID
   * @return 更新されたプロジェクト情報
   */
  @Transactional
  public ProjectResponse updateProject(Long id, ProjectRequest request, Long operatorUserId) {
    Project project = getProjectEntity(id);
    authorizationService.requireProjectPermission(id, operatorUserId, "PROJECT_MANAGE");
    // 識別子を変更する場合は他のプロジェクトと重複していないか確認する
    if (!project.getIdentifier().equals(request.identifier())
        && projectRepository.existsByIdentifier(request.identifier())) {
      throw new ConflictException(
          MessageResolver.msg("project.error.identifierExists", request.identifier()));
    }
    // 循環参照（自己参照および 2 段以上の祖先循環）を防ぐ
    if (request.parentId() != null) {
      if (request.parentId().equals(id)) {
        throw new IllegalArgumentException(MessageResolver.msg("project.error.selfParent"));
      }
      Project candidateParent = getProjectEntity(request.parentId());
      authorizationService.requireProjectView(candidateParent, operatorUserId);
      validateNoProjectCycle(id, candidateParent);
    }
    applyProjectFields(project, request);
    ProjectResponse updated = ProjectResponse.from(projectRepository.save(project), true);
    log.info("プロジェクトを更新しました: projectId={}, operatorUserId={}", id, operatorUserId);
    return updated;
  }

  /**
   * プロジェクトを削除します。対象プロジェクトの {@code PROJECT_MANAGE} 権限が必要です。
   *
   * @param id プロジェクトID
   * @param operatorUserId 操作実行ユーザーのID
   */
  @Transactional
  public void deleteProject(Long id, Long operatorUserId) {
    Project project = getProjectEntity(id);
    authorizationService.requireProjectPermission(id, operatorUserId, "PROJECT_MANAGE");
    projectRepository.delete(project);
    log.info("プロジェクトを削除しました: projectId={}, operatorUserId={}", id, operatorUserId);
  }

  /**
   * 指定プロジェクトのメンバー一覧を取得します。
   *
   * @param projectId プロジェクトID
   * @param userId 閲覧実行ユーザーのID
   * @return プロジェクトメンバー一覧
   */
  @Transactional(readOnly = true)
  public List<ProjectMemberResponse> findMembers(Long projectId, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    return projectMemberRepository.findByProjectId(projectId).stream()
        .map(ProjectMemberResponse::from)
        .toList();
  }

  /**
   * プロジェクトメンバーの登録またはロール更新（Upsert）を行います。
   *
   * <p>対象プロジェクトの {@code PROJECT_MANAGE} 権限が必要です。
   *
   * @param projectId プロジェクトID
   * @param request メンバー登録・更新リクエスト
   * @param operatorUserId 操作実行ユーザーのID
   * @return 登録または更新されたメンバー情報
   */
  @Transactional
  public ProjectMemberResponse upsertMember(
      Long projectId, ProjectMemberRequest request, Long operatorUserId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");
    User user =
        userRepository
            .findById(request.userId())
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", request.userId())));
    Set<Role> roles = new HashSet<>(roleRepository.findAllById(request.roleIds()));
    // 取得件数とリクエストID件数を比較し、存在しないロールIDが含まれていないか検証する
    if (roles.size() != request.roleIds().size()) {
      throw new ResourceNotFoundException(MessageResolver.msg("role.error.someNotFound"));
    }

    // 既存メンバーがいればロールを差し替え、未登録なら新規メンバーとして作成する
    ProjectMember member =
        projectMemberRepository
            .findByProjectIdAndUserId(projectId, request.userId())
            .orElseGet(
                () -> {
                  ProjectMember created = new ProjectMember();
                  created.setProject(project);
                  created.setUser(user);
                  return created;
                });
    member.setRoles(roles);
    return ProjectMemberResponse.from(projectMemberRepository.save(member));
  }

  /**
   * プロジェクトから指定メンバーを削除します。対象プロジェクトの {@code PROJECT_MANAGE} 権限が必要です。
   *
   * @param projectId プロジェクトID
   * @param userId 削除対象ユーザーのID
   * @param operatorUserId 操作実行ユーザーのID
   */
  @Transactional
  public void removeMember(Long projectId, Long userId, Long operatorUserId) {
    getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");
    ProjectMember member =
        projectMemberRepository
            .findByProjectIdAndUserId(projectId, userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("project.error.memberNotFound")));
    projectMemberRepository.delete(member);
  }

  /**
   * 指定プロジェクトのバージョン一覧を期日順で取得します。
   *
   * @param projectId プロジェクトID
   * @param userId 閲覧実行ユーザーのID
   * @return バージョン一覧
   */
  @Transactional(readOnly = true)
  public List<VersionResponse> findVersions(Long projectId, Long userId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectView(project, userId);
    return versionRepository.findByProjectIdOrderByDueDateAscIdAsc(projectId).stream()
        .map(VersionResponse::from)
        .toList();
  }

  /**
   * プロジェクトに新規バージョンを作成します。対象プロジェクトの {@code PROJECT_MANAGE} 権限が必要です。
   *
   * @param projectId プロジェクトID
   * @param request バージョン作成リクエスト
   * @param operatorUserId 操作実行ユーザーのID
   * @return 作成されたバージョン情報
   */
  @Transactional
  public VersionResponse createVersion(
      Long projectId, VersionRequest request, Long operatorUserId) {
    Project project = getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");
    if (versionRepository.existsByProjectIdAndName(projectId, request.name())) {
      throw new ConflictException(MessageResolver.msg("version.error.nameExists", request.name()));
    }
    Version version = new Version();
    version.setProject(project);
    version.setName(request.name());
    version.setDescription(request.description());
    version.setDueDate(request.dueDate());
    // ステータス未指定時はデフォルト値として "OPEN" を設定し、指定時は許可値のみ受け入れる
    String status =
        request.status() != null && !request.status().isBlank()
            ? normalizeAndValidateVersionStatus(request.status())
            : "OPEN";
    version.setStatus(status);
    return VersionResponse.from(versionRepository.save(version));
  }

  /**
   * 既存のバージョン情報を更新します。対象プロジェクトの {@code PROJECT_MANAGE} 権限が必要です。
   *
   * @param projectId プロジェクトID
   * @param versionId バージョンID
   * @param request バージョン更新リクエスト
   * @param operatorUserId 操作実行ユーザーのID
   * @return 更新されたバージョン情報
   */
  @Transactional
  public VersionResponse updateVersion(
      Long projectId, Long versionId, VersionRequest request, Long operatorUserId) {
    getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");
    // 別プロジェクトに属するバージョンIDが指定された場合も NotFound として扱う
    Version version =
        versionRepository
            .findById(versionId)
            .filter(v -> v.getProject().getId().equals(projectId))
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("version.error.notFound", versionId)));
    if (!version.getName().equals(request.name())
        && versionRepository.existsByProjectIdAndName(projectId, request.name())) {
      throw new ConflictException(MessageResolver.msg("version.error.nameExists", request.name()));
    }
    version.setName(request.name());
    version.setDescription(request.description());
    version.setDueDate(request.dueDate());
    if (request.status() != null && !request.status().isBlank()) {
      version.setStatus(normalizeAndValidateVersionStatus(request.status()));
    }
    return VersionResponse.from(versionRepository.save(version));
  }

  /**
   * 既存バージョンのステータスのみを更新します。名称・説明・期日など他属性は変更しません。
   *
   * @param projectId プロジェクトID
   * @param versionId バージョンID
   * @param rawStatus 変更後ステータス（{@code OPEN} / {@code LOCKED} / {@code CLOSED}）
   * @param operatorUserId 操作実行ユーザーのID
   * @return 更新されたバージョン情報
   */
  @Transactional
  public VersionResponse updateVersionStatus(
      Long projectId, Long versionId, String rawStatus, Long operatorUserId) {
    getProjectEntity(projectId);
    authorizationService.requireProjectPermission(projectId, operatorUserId, "PROJECT_MANAGE");
    Version version =
        versionRepository
            .findById(versionId)
            .filter(v -> v.getProject().getId().equals(projectId))
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("version.error.notFound", versionId)));
    String normalizedStatus = normalizeAndValidateVersionStatus(rawStatus);
    version.setStatus(normalizedStatus);
    Version saved = versionRepository.save(version);
    log.info(
        "バージョンのステータスを更新しました: projectId={}, versionId={}, status={}, operatorUserId={}",
        projectId,
        versionId,
        normalizedStatus,
        operatorUserId);
    return VersionResponse.from(saved);
  }

  /** バージョンステータスの許可値検証・正規化を行います。 */
  private String normalizeAndValidateVersionStatus(String rawStatus) {
    if (rawStatus == null || rawStatus.isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("version.error.invalidStatus"));
    }
    String normalized = rawStatus.trim().toUpperCase(java.util.Locale.ROOT);
    if (!ALLOWED_VERSION_STATUSES.contains(normalized)) {
      throw new IllegalArgumentException(MessageResolver.msg("version.error.invalidStatus"));
    }
    return normalized;
  }

  /**
   * 「管理者」ロールを取得し、存在しない場合は全権限を付与して新規作成します。
   *
   * @return 管理者ロールエンティティ
   */
  private Role getOrCreateProjectAdminRole() {
    return roleRepository
        .findByName("管理者")
        .orElseGet(
            () -> {
              Role role = new Role();
              role.setName("管理者");
              role.setDescription("プロジェクトの全権限を持つロール");
              role.setPermissions(ADMIN_PERMISSIONS);
              role.setDisplayOrder(1);
              return roleRepository.save(role);
            });
  }

  /**
   * プロジェクトIDからエンティティを取得します。存在しない場合は例外を送出します。
   *
   * @param id プロジェクトID
   * @return プロジェクトエンティティ
   */
  private Project getProjectEntity(Long id) {
    return projectRepository
        .findById(id)
        .orElseThrow(
            () -> new ResourceNotFoundException(MessageResolver.msg("project.error.notFound", id)));
  }

  /**
   * リクエスト内容をプロジェクトエンティティへ反映します。
   *
   * @param project 反映先のプロジェクトエンティティ
   * @param request リクエストDTO
   */
  private void applyProjectFields(Project project, ProjectRequest request) {
    if (request.parentId() != null) {
      project.setParent(getProjectEntity(request.parentId()));
    } else {
      project.setParent(null);
    }
    project.setIdentifier(request.identifier());
    project.setName(request.name());
    project.setDescription(request.description());
    if (request.status() != null && !request.status().isBlank()) {
      project.setStatus(request.status());
    }
    if (request.publicProject() != null) {
      project.setPublicProject(request.publicProject());
    }
  }

  /**
   * 親プロジェクト設定により 2 段以上の循環参照が発生しないことを検証します。
   *
   * @param projectId 対象プロジェクト ID
   * @param candidateParent 親候補プロジェクト
   */
  private void validateNoProjectCycle(Long projectId, Project candidateParent) {
    Set<Long> visited = new HashSet<>();
    Project cursor = candidateParent;
    while (cursor != null) {
      Long cursorId = cursor.getId();
      if (projectId.equals(cursorId)) {
        throw new IllegalArgumentException(MessageResolver.msg("project.error.parentCycle"));
      }
      if (!visited.add(cursorId)) {
        break;
      }
      cursor = cursor.getParent();
    }
  }
}
