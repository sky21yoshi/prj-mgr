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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** プロジェクト・メンバー・バージョン管理のビジネスロジックを提供するサービス。 */
@Service
public class ProjectService {

  private final ProjectRepository projectRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final VersionRepository versionRepository;
  private final UserRepository userRepository;
  private final RoleRepository roleRepository;

  public ProjectService(
      ProjectRepository projectRepository,
      ProjectMemberRepository projectMemberRepository,
      VersionRepository versionRepository,
      UserRepository userRepository,
      RoleRepository roleRepository) {
    this.projectRepository = projectRepository;
    this.projectMemberRepository = projectMemberRepository;
    this.versionRepository = versionRepository;
    this.userRepository = userRepository;
    this.roleRepository = roleRepository;
  }

  @Transactional(readOnly = true)
  public List<ProjectResponse> findAllProjects() {
    return projectRepository.findAll().stream().map(ProjectResponse::from).toList();
  }

  @Transactional(readOnly = true)
  public ProjectResponse findProject(Long id) {
    return ProjectResponse.from(getProjectEntity(id));
  }

  @Transactional
  public ProjectResponse createProject(ProjectRequest request) {
    if (projectRepository.existsByIdentifier(request.identifier())) {
      throw new ConflictException("プロジェクト識別子は既に使用されています: " + request.identifier());
    }
    Project project = new Project();
    applyProjectFields(project, request);
    return ProjectResponse.from(projectRepository.save(project));
  }

  @Transactional
  public ProjectResponse updateProject(Long id, ProjectRequest request) {
    Project project = getProjectEntity(id);
    if (!project.getIdentifier().equals(request.identifier())
        && projectRepository.existsByIdentifier(request.identifier())) {
      throw new ConflictException("プロジェクト識別子は既に使用されています: " + request.identifier());
    }
    if (request.parentId() != null && request.parentId().equals(id)) {
      throw new IllegalArgumentException("自分自身を親プロジェクトに設定できません");
    }
    applyProjectFields(project, request);
    return ProjectResponse.from(projectRepository.save(project));
  }

  @Transactional
  public void deleteProject(Long id) {
    Project project = getProjectEntity(id);
    projectRepository.delete(project);
  }

  @Transactional(readOnly = true)
  public List<ProjectMemberResponse> findMembers(Long projectId) {
    getProjectEntity(projectId);
    return projectMemberRepository.findByProjectId(projectId).stream()
        .map(ProjectMemberResponse::from)
        .toList();
  }

  @Transactional
  public ProjectMemberResponse upsertMember(Long projectId, ProjectMemberRequest request) {
    Project project = getProjectEntity(projectId);
    User user =
        userRepository
            .findById(request.userId())
            .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + request.userId()));
    Set<Role> roles = new HashSet<>(roleRepository.findAllById(request.roleIds()));
    if (roles.size() != request.roleIds().size()) {
      throw new ResourceNotFoundException("指定されたロールの一部が見つかりません");
    }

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

  @Transactional
  public void removeMember(Long projectId, Long userId) {
    ProjectMember member =
        projectMemberRepository
            .findByProjectIdAndUserId(projectId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("プロジェクトメンバーが見つかりません"));
    projectMemberRepository.delete(member);
  }

  @Transactional(readOnly = true)
  public List<VersionResponse> findVersions(Long projectId) {
    getProjectEntity(projectId);
    return versionRepository.findByProjectIdOrderByDueDateAscIdAsc(projectId).stream()
        .map(VersionResponse::from)
        .toList();
  }

  @Transactional
  public VersionResponse createVersion(Long projectId, VersionRequest request) {
    Project project = getProjectEntity(projectId);
    if (versionRepository.existsByProjectIdAndName(projectId, request.name())) {
      throw new ConflictException("同名のバージョンが既に存在します: " + request.name());
    }
    Version version = new Version();
    version.setProject(project);
    version.setName(request.name());
    version.setDescription(request.description());
    version.setDueDate(request.dueDate());
    version.setStatus(
        request.status() != null && !request.status().isBlank() ? request.status() : "OPEN");
    return VersionResponse.from(versionRepository.save(version));
  }

  @Transactional
  public VersionResponse updateVersion(Long projectId, Long versionId, VersionRequest request) {
    Version version =
        versionRepository
            .findById(versionId)
            .filter(v -> v.getProject().getId().equals(projectId))
            .orElseThrow(() -> new ResourceNotFoundException("バージョンが見つかりません: " + versionId));
    if (!version.getName().equals(request.name())
        && versionRepository.existsByProjectIdAndName(projectId, request.name())) {
      throw new ConflictException("同名のバージョンが既に存在します: " + request.name());
    }
    version.setName(request.name());
    version.setDescription(request.description());
    version.setDueDate(request.dueDate());
    if (request.status() != null && !request.status().isBlank()) {
      version.setStatus(request.status());
    }
    return VersionResponse.from(versionRepository.save(version));
  }

  private Project getProjectEntity(Long id) {
    return projectRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("プロジェクトが見つかりません: " + id));
  }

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
}
