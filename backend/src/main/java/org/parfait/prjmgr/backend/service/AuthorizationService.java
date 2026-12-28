package org.parfait.prjmgr.backend.service;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** プロジェクトメンバーシップおよびロール権限に基づく認可チェックを提供するサービス。 */
@Service
public class AuthorizationService {

  private final UserRepository userRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final ProjectRepository projectRepository;

  public AuthorizationService(
      UserRepository userRepository,
      ProjectMemberRepository projectMemberRepository,
      ProjectRepository projectRepository) {
    this.userRepository = userRepository;
    this.projectMemberRepository = projectMemberRepository;
    this.projectRepository = projectRepository;
  }

  /**
   * 対象ユーザーがシステム管理者であることを検証します。
   *
   * @param userId 検証対象のユーザーID
   * @throws AccessDeniedException システム管理者でない場合
   */
  @Transactional(readOnly = true)
  public void requireSystemAdmin(Long userId) {
    if (!isSystemAdmin(userId)) {
      throw new AccessDeniedException(MessageResolver.msg("authz.error.adminRequired"));
    }
  }

  /**
   * プロジェクトの閲覧権限を検証します。
   *
   * <p>公開プロジェクト、システム管理者、またはプロジェクトメンバーのいずれかに該当する場合に閲覧を許可します。
   *
   * @param project 対象プロジェクト
   * @param userId 検証対象のユーザーID
   * @throws AccessDeniedException 閲覧権限がない場合
   */
  @Transactional(readOnly = true)
  public void requireProjectView(Project project, Long userId) {
    // 公開プロジェクトおよびシステム管理者はメンバーシップ不要で閲覧可能
    if (project.isPublicProject() || isSystemAdmin(userId)) {
      return;
    }
    if (!projectMemberRepository.existsByProjectIdAndUserId(project.getId(), userId)) {
      throw new AccessDeniedException(MessageResolver.msg("authz.error.projectViewDenied"));
    }
  }

  /**
   * 指定プロジェクトで特定のロール権限を持つことを検証します。
   *
   * <p>システム管理者はすべてのプロジェクト権限チェックをバイパスします。
   *
   * @param projectId 対象プロジェクトID
   * @param userId 検証対象のユーザーID
   * @param permission 必要な権限識別子
   * @throws AccessDeniedException プロジェクトメンバーでない、または必要な権限を持たない場合
   */
  @Transactional(readOnly = true)
  public void requireProjectPermission(Long projectId, Long userId, String permission) {
    // システム管理者は全プロジェクトに対して全権限を持つためバイパスする
    if (isSystemAdmin(userId)) {
      return;
    }
    ProjectMember member =
        projectMemberRepository
            .findByProjectIdAndUserId(projectId, userId)
            .orElseThrow(
                () ->
                    new AccessDeniedException(MessageResolver.msg("authz.error.notProjectMember")));
    // メンバーに割り当てられたいずれかのロールが対象権限を含んでいれば許可する
    boolean hasPermission =
        member.getRoles().stream().anyMatch(role -> role.getPermissions().contains(permission));
    if (!hasPermission) {
      throw new AccessDeniedException(
          MessageResolver.msg("authz.error.permissionRequired", permission));
    }
  }

  /**
   * 指定プロジェクトで特定のロール権限を持つかを判定します（例外を送出しません）。
   *
   * <p>システム管理者は全プロジェクトに対して {@code true} を返します。
   *
   * @param projectId 対象プロジェクトID
   * @param userId 判定対象のユーザーID
   * @param permission 必要な権限識別子
   * @return 権限を保持している場合は {@code true}
   */
  @Transactional(readOnly = true)
  public boolean hasProjectPermission(Long projectId, Long userId, String permission) {
    if (isSystemAdmin(userId)) {
      return true;
    }
    return projectMemberRepository
        .findByProjectIdAndUserId(projectId, userId)
        .map(
            member ->
                member.getRoles().stream()
                    .anyMatch(role -> role.getPermissions().contains(permission)))
        .orElse(false);
  }

  /**
   * 指定ユーザーがいずれかの指定権限を保持しているプロジェクト ID 集合を 1 クエリで一括取得します（N+1 回避）。
   *
   * @param userId 判定対象のユーザー ID
   * @param permissions いずれかを満たすべき権限コード集合
   * @return 該当プロジェクト ID 集合
   */
  @Transactional(readOnly = true)
  public Set<Long> findProjectIdsWithAnyPermission(Long userId, Collection<String> permissions) {
    Set<Long> result = new HashSet<>();
    for (ProjectMember member : projectMemberRepository.findByUserId(userId)) {
      boolean matched =
          member.getRoles().stream()
              .anyMatch(role -> role.getPermissions().stream().anyMatch(permissions::contains));
      if (matched) {
        result.add(member.getProject().getId());
      }
    }
    return result;
  }

  /**
   * 指定ユーザーが閲覧可能なプロジェクト一覧を DB 側で絞り込んで取得します（全件メモリロード回避）。
   *
   * @param userId 判定対象のユーザー ID
   * @return 閲覧可能なプロジェクト一覧（ID 昇順）
   */
  @Transactional(readOnly = true)
  public List<Project> findAccessibleProjects(Long userId) {
    if (isSystemAdmin(userId)) {
      return projectRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
    }
    List<Long> memberProjectIds = findMemberProjectIds(userId);
    if (memberProjectIds.isEmpty()) {
      return projectRepository.findByPublicProjectTrueOrderByIdAsc();
    }
    return projectRepository.findAccessibleProjects(memberProjectIds);
  }

  /**
   * 指定ユーザーが閲覧可能なプロジェクト ID 集合を取得します。
   *
   * @param userId 判定対象のユーザー ID
   * @return 閲覧可能なプロジェクト ID 集合（ID 昇順）
   */
  @Transactional(readOnly = true)
  public Set<Long> findAccessibleProjectIds(Long userId) {
    Set<Long> ids = new LinkedHashSet<>();
    for (Project project : findAccessibleProjects(userId)) {
      ids.add(project.getId());
    }
    return ids;
  }

  /**
   * 指定ユーザーがシステム管理者であるかを返します。
   *
   * @param userId 判定対象のユーザーID
   * @return システム管理者であれば {@code true}
   */
  @Transactional(readOnly = true)
  public boolean isSystemAdmin(Long userId) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));
    return user.isAdmin();
  }

  /**
   * 指定ユーザーがメンバーとして所属しているプロジェクトID一覧を返します。
   *
   * @param userId 対象ユーザーID
   * @return 所属プロジェクトIDのリスト
   */
  @Transactional(readOnly = true)
  public List<Long> findMemberProjectIds(Long userId) {
    return projectMemberRepository.findByUserId(userId).stream()
        .map(m -> m.getProject().getId())
        .toList();
  }
}
