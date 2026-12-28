package org.parfait.prjmgr.backend.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.parfait.prjmgr.backend.dto.ChangePasswordRequest;
import org.parfait.prjmgr.backend.dto.GroupMemberResponse;
import org.parfait.prjmgr.backend.dto.PasswordResetResponse;
import org.parfait.prjmgr.backend.dto.UpdateProfileRequest;
import org.parfait.prjmgr.backend.dto.UserGroupResponse;
import org.parfait.prjmgr.backend.dto.UserProfileResponse;
import org.parfait.prjmgr.backend.dto.UserProfileResponse.ProjectRoleSummary;
import org.parfait.prjmgr.backend.dto.UserProfileResponse.RoleSummary;
import org.parfait.prjmgr.backend.dto.UserResponse;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.entity.UserGroupMember;
import org.parfait.prjmgr.backend.entity.UserGroupMemberId;
import org.parfait.prjmgr.backend.exception.ConflictException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.UserGroupMemberRepository;
import org.parfait.prjmgr.backend.repository.UserGroupRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ユーザーおよびグループ管理に関するビジネスロジックを提供するサービス。 */
@Service
public class UserService {

  private static final Logger log = LoggerFactory.getLogger(UserService.class);
  private static final String UPPER_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
  private static final String LOWER_CHARS = "abcdefghijkmnopqrstuvwxyz";
  private static final String DIGIT_CHARS = "23456789";
  private static final String ALL_TEMP_PASSWORD_CHARS = UPPER_CHARS + LOWER_CHARS + DIGIT_CHARS;
  private static final int TEMP_PASSWORD_LENGTH = 12;

  private final UserRepository userRepository;
  private final UserGroupRepository userGroupRepository;
  private final UserGroupMemberRepository userGroupMemberRepository;
  private final IssueRepository issueRepository;
  private final ProjectMemberRepository projectMemberRepository;
  private final RoleRepository roleRepository;
  private final AuthorizationService authorizationService;
  private final PasswordEncoder passwordEncoder;
  private final SecureRandom secureRandom = new SecureRandom();

  public UserService(
      UserRepository userRepository,
      UserGroupRepository userGroupRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      IssueRepository issueRepository,
      ProjectMemberRepository projectMemberRepository,
      RoleRepository roleRepository,
      AuthorizationService authorizationService,
      PasswordEncoder passwordEncoder) {
    this.userRepository = userRepository;
    this.userGroupRepository = userGroupRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.issueRepository = issueRepository;
    this.projectMemberRepository = projectMemberRepository;
    this.roleRepository = roleRepository;
    this.authorizationService = authorizationService;
    this.passwordEncoder = passwordEncoder;
  }

  /**
   * 登録されている全ユーザーの一覧を取得します。
   *
   * @return ユーザー一覧
   */
  @Transactional(readOnly = true)
  public List<UserResponse> findAllUsers() {
    return userRepository.findAll().stream().map(UserResponse::from).toList();
  }

  /**
   * 指定されたIDのユーザー情報を取得します。
   *
   * @param id ユーザーID
   * @return ユーザー情報
   */
  @Transactional(readOnly = true)
  public UserResponse findUser(Long id) {
    User user =
        userRepository
            .findById(id)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", id)));
    return UserResponse.from(user);
  }

  /**
   * 登録されている全ユーザーグループの一覧を所属メンバー一覧付きで名称昇順取得します。
   *
   * @return ユーザーグループ詳細一覧
   */
  @Transactional(readOnly = true)
  public List<UserGroupResponse> findAllGroups() {
    List<UserGroup> groups = userGroupRepository.findAllByOrderByNameAscIdAsc();
    List<UserGroupMember> allMembers = userGroupMemberRepository.findAll();
    Map<Long, List<GroupMemberResponse>> membersByGroupId = new HashMap<>();
    for (UserGroupMember member : allMembers) {
      Long groupId = member.getId().getGroupId();
      membersByGroupId
          .computeIfAbsent(groupId, k -> new ArrayList<>())
          .add(GroupMemberResponse.from(member.getUser()));
    }
    Comparator<GroupMemberResponse> memberOrder =
        Comparator.comparing(
                GroupMemberResponse::displayName, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(GroupMemberResponse::userId);
    return groups.stream()
        .map(
            g -> {
              List<GroupMemberResponse> members =
                  new ArrayList<>(membersByGroupId.getOrDefault(g.getId(), List.of()));
              members.sort(memberOrder);
              return UserGroupResponse.from(g, members);
            })
        .toList();
  }

  /**
   * 新規ユーザーグループを作成します。システム管理者権限が必要です。
   *
   * @param name グループ名
   * @param description グループの説明
   * @param operatorUserId 操作実行ユーザーのID
   * @return 作成されたユーザーグループ詳細
   */
  @Transactional
  public UserGroupResponse createGroup(String name, String description, Long operatorUserId) {
    // グループ作成はシステム管理者のみ許可する
    authorizationService.requireSystemAdmin(operatorUserId);
    String normalizedName = normalizeGroupName(name);
    if (userGroupRepository.existsByName(normalizedName)) {
      throw new ConflictException(MessageResolver.msg("group.error.nameExists", normalizedName));
    }
    UserGroup group = new UserGroup();
    group.setName(normalizedName);
    group.setDescription(normalizeDescription(description));
    UserGroup saved = userGroupRepository.save(group);
    return UserGroupResponse.from(saved, List.of());
  }

  /**
   * 既存のユーザーグループ（名称・説明）を更新します。システム管理者権限が必要です。
   *
   * @param groupId 更新対象グループ ID
   * @param name 新しいグループ名
   * @param description 新しい説明
   * @param operatorUserId 操作実行ユーザーの ID
   * @return 更新後のユーザーグループ詳細
   */
  @Transactional
  public UserGroupResponse updateGroup(
      Long groupId, String name, String description, Long operatorUserId) {
    authorizationService.requireSystemAdmin(operatorUserId);
    UserGroup group =
        userGroupRepository
            .findById(groupId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("group.error.notFound", groupId)));
    String normalizedName = normalizeGroupName(name);
    userGroupRepository
        .findByName(normalizedName)
        .ifPresent(
            other -> {
              if (!other.getId().equals(groupId)) {
                throw new ConflictException(
                    MessageResolver.msg("group.error.nameExists", normalizedName));
              }
            });
    group.setName(normalizedName);
    group.setDescription(normalizeDescription(description));
    UserGroup saved = userGroupRepository.save(group);
    List<GroupMemberResponse> members =
        userGroupMemberRepository.findByIdGroupId(groupId).stream()
            .map(m -> GroupMemberResponse.from(m.getUser()))
            .sorted(
                Comparator.comparing(
                        GroupMemberResponse::displayName,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(GroupMemberResponse::userId))
            .toList();
    return UserGroupResponse.from(saved, members);
  }

  /**
   * ユーザーグループを削除します。既存チケットの担当グループ参照は自動的に解除（null 化）されます。
   *
   * @param groupId 削除対象グループ ID
   * @param operatorUserId 操作実行ユーザーの ID
   */
  @Transactional
  public void deleteGroup(Long groupId, Long operatorUserId) {
    authorizationService.requireSystemAdmin(operatorUserId);
    UserGroup group =
        userGroupRepository
            .findById(groupId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("group.error.notFound", groupId)));
    // チケットの担当グループ参照を解除し、メンバー紐付けを削除した上でグループを削除する
    issueRepository.clearAssigneeGroupByGroupId(groupId);
    userGroupMemberRepository.deleteByIdGroupId(groupId);
    userGroupRepository.delete(group);
    log.info("管理者がグループを削除しました: operatorUserId={}, groupId={}", operatorUserId, groupId);
  }

  /**
   * ユーザーをグループに追加します。システム管理者権限が必要です。
   *
   * @param groupId 対象グループID
   * @param userId 追加するユーザーのID
   * @param operatorUserId 操作実行ユーザーのID
   */
  @Transactional
  public void addUserToGroup(Long groupId, Long userId, Long operatorUserId) {
    // グループへのメンバー追加はシステム管理者のみ許可する
    authorizationService.requireSystemAdmin(operatorUserId);
    UserGroup group =
        userGroupRepository
            .findById(groupId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("group.error.notFound", groupId)));
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));
    if (!user.isActive()) {
      throw new IllegalArgumentException(MessageResolver.msg("group.error.cannotAddDisabledUser"));
    }
    UserGroupMemberId id = new UserGroupMemberId(groupId, userId);
    if (userGroupMemberRepository.existsById(id)) {
      throw new ConflictException(MessageResolver.msg("group.error.alreadyMember"));
    }
    UserGroupMember member = new UserGroupMember();
    member.setId(id);
    member.setGroup(group);
    member.setUser(user);
    userGroupMemberRepository.save(member);
  }

  /**
   * グループから指定ユーザーを除外します。システム管理者権限が必要です。
   *
   * @param groupId 対象グループ ID
   * @param userId 除外するユーザー ID
   * @param operatorUserId 操作実行ユーザーの ID
   */
  @Transactional
  public void removeUserFromGroup(Long groupId, Long userId, Long operatorUserId) {
    authorizationService.requireSystemAdmin(operatorUserId);
    if (!userGroupRepository.existsById(groupId)) {
      throw new ResourceNotFoundException(MessageResolver.msg("group.error.notFound", groupId));
    }
    UserGroupMemberId id = new UserGroupMemberId(groupId, userId);
    if (!userGroupMemberRepository.existsById(id)) {
      throw new ResourceNotFoundException(MessageResolver.msg("group.error.memberNotFound"));
    }
    userGroupMemberRepository.deleteById(id);
  }

  private String normalizeGroupName(String name) {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("group.error.nameRequired"));
    }
    String trimmed = name.trim();
    if (trimmed.length() > 128) {
      throw new IllegalArgumentException(MessageResolver.msg("group.error.nameSize"));
    }
    return trimmed;
  }

  private String normalizeDescription(String description) {
    if (description == null || description.isBlank()) {
      return null;
    }
    return description.trim();
  }

  /**
   * システム管理者権限により、他の有効ユーザーのパスワードをランダムな一時パスワードへ初期化します。
   *
   * @param targetUserId 初期化対象ユーザーのID
   * @param operatorUserId 操作実行ユーザーのID
   * @return 初期化結果および一度限りの一時パスワード
   */
  @Transactional
  public PasswordResetResponse resetPassword(Long targetUserId, Long operatorUserId) {
    authorizationService.requireSystemAdmin(operatorUserId);
    if (targetUserId.equals(operatorUserId)) {
      throw new IllegalArgumentException(MessageResolver.msg("user.error.cannotResetSelf"));
    }
    User target =
        userRepository
            .findById(targetUserId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", targetUserId)));
    if (!target.isActive()) {
      throw new IllegalArgumentException(MessageResolver.msg("user.error.cannotResetDisabled"));
    }
    String temporaryPassword = generateTemporaryPassword();
    target.setPasswordHash(passwordEncoder.encode(temporaryPassword));
    userRepository.save(target);
    // 平文の一時パスワードおよびハッシュ値は機密情報のためログへ出力しない
    log.info(
        "管理者がユーザーのパスワードを初期化しました: operatorUserId={}, targetUserId={}", operatorUserId, targetUserId);
    return new PasswordResetResponse(target.getId(), target.getUsername(), temporaryPassword);
  }

  /**
   * ログイン中ユーザー自身のプロフィールおよび参加プロジェクトのロール情報を取得します。
   *
   * @param userId 認証済みユーザーID
   * @return プロフィール統合レスポンス
   */
  @Transactional(readOnly = true)
  public UserProfileResponse getUserProfile(Long userId) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));
    List<Role> allRoles = roleRepository.findAllByOrderByDisplayOrderAsc();
    List<ProjectRoleSummary> projectRoles =
        projectMemberRepository.findByUserId(userId).stream()
            .sorted(Comparator.comparing(m -> m.getProject().getId()))
            .map(member -> buildProjectRoleSummary(member, user.isAdmin(), allRoles))
            .toList();
    return new UserProfileResponse(UserResponse.from(user), projectRoles);
  }

  /**
   * ログイン中ユーザー自身の基本情報およびシステム権限（降格のみ）を更新します。
   *
   * @param userId 認証済みユーザーID
   * @param request 更新リクエスト
   * @return 更新後のユーザー情報
   */
  @Transactional
  public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));

    // システム管理者権限への昇格は禁止し、管理者自身の降格または現状維持のみ許可する
    if (Boolean.TRUE.equals(request.admin()) && !user.isAdmin()) {
      throw new AccessDeniedException(MessageResolver.msg("user.error.cannotPromoteAdmin"));
    }
    if (Boolean.FALSE.equals(request.admin()) && user.isAdmin()) {
      if (userRepository.countByAdminTrueAndActiveTrue() <= 1) {
        throw new IllegalArgumentException(MessageResolver.msg("user.error.cannotDemoteLastAdmin"));
      }
      user.setAdmin(false);
    }

    String normalizedEmail = request.email().trim();
    userRepository
        .findByEmail(normalizedEmail)
        .ifPresent(
            other -> {
              if (!other.getId().equals(userId)) {
                throw new ConflictException(
                    MessageResolver.msg("auth.error.emailExists", normalizedEmail));
              }
            });

    user.setDisplayName(request.displayName().trim());
    user.setEmail(normalizedEmail);
    user.setLanguage(request.language().trim());
    return UserResponse.from(userRepository.save(user));
  }

  /**
   * ログイン中ユーザー自身のパスワードを変更します。
   *
   * @param userId 認証済みユーザーID
   * @param request パスワード変更リクエスト
   */
  @Transactional
  public void changePassword(Long userId, ChangePasswordRequest request) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));
    if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
      throw new IllegalArgumentException(MessageResolver.msg("user.error.currentPasswordInvalid"));
    }
    if (!request.newPassword().equals(request.confirmPassword())) {
      throw new IllegalArgumentException(MessageResolver.msg("user.error.passwordMismatch"));
    }
    user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    userRepository.save(user);
    log.info("ユーザーが自身のパスワードを変更しました: userId={}", userId);
  }

  /**
   * 参加プロジェクトに対して、現在保持している最上位ロールと同等以下の下位ロールを追加します。
   *
   * @param userId 認証済みユーザーID
   * @param projectId 対象プロジェクトID
   * @param roleId 追加するロールID
   * @return 更新後のプロジェクトロールサマリ
   */
  @Transactional
  public ProjectRoleSummary addProjectRole(Long userId, Long projectId, Long roleId) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));
    ProjectMember member =
        projectMemberRepository
            .findByProjectIdAndUserId(projectId, userId)
            .orElseThrow(
                () ->
                    new AccessDeniedException(MessageResolver.msg("authz.error.notProjectMember")));
    Role targetRole =
        roleRepository
            .findById(roleId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("role.error.notFound", roleId)));

    // 一般ユーザーは現在保持する最上位ロール（最小 displayOrder）より上位のロール追加を禁止する
    if (!user.isAdmin()) {
      if (member.getRoles().isEmpty()) {
        throw new AccessDeniedException(MessageResolver.msg("user.error.noCurrentRole"));
      }
      int minOrder =
          member.getRoles().stream()
              .mapToInt(Role::getDisplayOrder)
              .min()
              .orElse(Integer.MAX_VALUE);
      if (targetRole.getDisplayOrder() < minOrder) {
        throw new AccessDeniedException(MessageResolver.msg("user.error.cannotAddHigherRole"));
      }
    }

    // 既存ロールは削除せず、未保持の場合のみ追加する（冪等性の確保）
    boolean alreadyAssigned =
        member.getRoles().stream().anyMatch(role -> role.getId().equals(targetRole.getId()));
    if (!alreadyAssigned) {
      Set<Role> updatedRoles = new HashSet<>(member.getRoles());
      updatedRoles.add(targetRole);
      member.setRoles(updatedRoles);
      projectMemberRepository.save(member);
    }

    List<Role> allRoles = roleRepository.findAllByOrderByDisplayOrderAsc();
    return buildProjectRoleSummary(member, user.isAdmin(), allRoles);
  }

  /** 参加プロジェクトメンバー情報から保持ロールと追加可能ロールのサマリを構築します。 */
  private ProjectRoleSummary buildProjectRoleSummary(
      ProjectMember member, boolean isSystemAdmin, List<Role> allRoles) {
    List<RoleSummary> currentRoles =
        member.getRoles().stream()
            .sorted(Comparator.comparingInt(Role::getDisplayOrder).thenComparingLong(Role::getId))
            .map(r -> new RoleSummary(r.getId(), r.getName(), r.getDisplayOrder()))
            .toList();

    Set<Long> ownedRoleIds =
        member.getRoles().stream().map(Role::getId).collect(Collectors.toSet());

    List<RoleSummary> addableRoles;
    if (isSystemAdmin) {
      addableRoles =
          allRoles.stream()
              .filter(r -> !ownedRoleIds.contains(r.getId()))
              .map(r -> new RoleSummary(r.getId(), r.getName(), r.getDisplayOrder()))
              .toList();
    } else if (member.getRoles().isEmpty()) {
      addableRoles = List.of();
    } else {
      int minOrder =
          member.getRoles().stream()
              .mapToInt(Role::getDisplayOrder)
              .min()
              .orElse(Integer.MAX_VALUE);
      addableRoles =
          allRoles.stream()
              .filter(r -> !ownedRoleIds.contains(r.getId()) && r.getDisplayOrder() >= minOrder)
              .map(r -> new RoleSummary(r.getId(), r.getName(), r.getDisplayOrder()))
              .toList();
    }

    return new ProjectRoleSummary(
        member.getProject().getId(),
        member.getProject().getName(),
        member.getProject().getIdentifier(),
        currentRoles,
        addableRoles);
  }

  /**
   * 英大小文字および数字を含む予測困難な一時パスワードを生成します。
   *
   * @return 生成された一時パスワード
   */
  private String generateTemporaryPassword() {
    List<Character> chars = new ArrayList<>(TEMP_PASSWORD_LENGTH);
    chars.add(UPPER_CHARS.charAt(secureRandom.nextInt(UPPER_CHARS.length())));
    chars.add(LOWER_CHARS.charAt(secureRandom.nextInt(LOWER_CHARS.length())));
    chars.add(DIGIT_CHARS.charAt(secureRandom.nextInt(DIGIT_CHARS.length())));
    for (int i = chars.size(); i < TEMP_PASSWORD_LENGTH; i++) {
      chars.add(
          ALL_TEMP_PASSWORD_CHARS.charAt(secureRandom.nextInt(ALL_TEMP_PASSWORD_CHARS.length())));
    }
    Collections.shuffle(chars, secureRandom);
    StringBuilder sb = new StringBuilder(TEMP_PASSWORD_LENGTH);
    for (char c : chars) {
      sb.append(c);
    }
    return sb.toString();
  }
}
