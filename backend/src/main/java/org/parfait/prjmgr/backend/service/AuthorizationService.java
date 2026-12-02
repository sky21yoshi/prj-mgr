package org.parfait.prjmgr.backend.service;

import java.util.List;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** プロジェクトメンバーシップおよびロール権限に基づく認可チェックを提供するサービス。 */
@Service
public class AuthorizationService {

  private final UserRepository userRepository;
  private final ProjectMemberRepository projectMemberRepository;

  public AuthorizationService(
      UserRepository userRepository, ProjectMemberRepository projectMemberRepository) {
    this.userRepository = userRepository;
    this.projectMemberRepository = projectMemberRepository;
  }

  /** システム管理者であることを検証します。 */
  @Transactional(readOnly = true)
  public void requireSystemAdmin(Long userId) {
    if (!isSystemAdmin(userId)) {
      throw new AccessDeniedException("システム管理者権限が必要です");
    }
  }

  /** プロジェクトの閲覧権限（公開プロジェクト、メンバー、またはシステム管理者）を検証します。 */
  @Transactional(readOnly = true)
  public void requireProjectView(Project project, Long userId) {
    if (project.isPublicProject() || isSystemAdmin(userId)) {
      return;
    }
    if (!projectMemberRepository.existsByProjectIdAndUserId(project.getId(), userId)) {
      throw new AccessDeniedException("このプロジェクトを閲覧する権限がありません");
    }
  }

  /** 指定プロジェクトで特定のロール権限（またはシステム管理者権限）を持つことを検証します。 */
  @Transactional(readOnly = true)
  public void requireProjectPermission(Long projectId, Long userId, String permission) {
    if (isSystemAdmin(userId)) {
      return;
    }
    ProjectMember member =
        projectMemberRepository
            .findByProjectIdAndUserId(projectId, userId)
            .orElseThrow(() -> new AccessDeniedException("このプロジェクトのメンバーではありません"));
    boolean hasPermission =
        member.getRoles().stream().anyMatch(role -> role.getPermissions().contains(permission));
    if (!hasPermission) {
      throw new AccessDeniedException("必要な権限がありません: " + permission);
    }
  }

  /** 指定ユーザーがシステム管理者であるかを返します。 */
  @Transactional(readOnly = true)
  public boolean isSystemAdmin(Long userId) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + userId));
    return user.isAdmin();
  }

  /** 指定ユーザーが所属しているプロジェクト ID 一覧を返します。 */
  @Transactional(readOnly = true)
  public List<Long> findMemberProjectIds(Long userId) {
    return projectMemberRepository.findByUserId(userId).stream()
        .map(m -> m.getProject().getId())
        .toList();
  }
}
