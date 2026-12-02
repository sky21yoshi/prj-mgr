package org.parfait.prjmgr.backend.service;

import java.util.List;
import org.parfait.prjmgr.backend.dto.UserResponse;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.entity.UserGroupMember;
import org.parfait.prjmgr.backend.entity.UserGroupMemberId;
import org.parfait.prjmgr.backend.exception.ConflictException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.UserGroupMemberRepository;
import org.parfait.prjmgr.backend.repository.UserGroupRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ユーザーおよびグループ管理に関するビジネスロジックを提供するサービス。 */
@Service
public class UserService {

  private final UserRepository userRepository;
  private final UserGroupRepository userGroupRepository;
  private final UserGroupMemberRepository userGroupMemberRepository;
  private final AuthorizationService authorizationService;

  public UserService(
      UserRepository userRepository,
      UserGroupRepository userGroupRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      AuthorizationService authorizationService) {
    this.userRepository = userRepository;
    this.userGroupRepository = userGroupRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
    this.authorizationService = authorizationService;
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
            .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + id));
    return UserResponse.from(user);
  }

  /**
   * 登録されている全ユーザーグループの一覧を取得します。
   *
   * @return ユーザーグループ一覧
   */
  @Transactional(readOnly = true)
  public List<UserGroup> findAllGroups() {
    return userGroupRepository.findAll();
  }

  /**
   * 新規ユーザーグループを作成します。システム管理者権限が必要です。
   *
   * @param name グループ名
   * @param description グループの説明
   * @param operatorUserId 操作実行ユーザーのID
   * @return 作成されたユーザーグループ
   */
  @Transactional
  public UserGroup createGroup(String name, String description, Long operatorUserId) {
    // グループ作成はシステム管理者のみ許可する
    authorizationService.requireSystemAdmin(operatorUserId);
    if (userGroupRepository.existsByName(name)) {
      throw new ConflictException("グループ名は既に存在します: " + name);
    }
    UserGroup group = new UserGroup();
    group.setName(name);
    group.setDescription(description);
    return userGroupRepository.save(group);
  }

  /**
   * ユーザーをグループに追加します。システム管理者権限が必要です。
   *
   * <p>既にメンバーである場合は重複登録を行わず、冪等に処理します。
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
            .orElseThrow(() -> new ResourceNotFoundException("グループが見つかりません: " + groupId));
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + userId));
    UserGroupMemberId id = new UserGroupMemberId(groupId, userId);
    // 未登録の場合のみ関連レコードを作成する（冪等性の確保）
    if (!userGroupMemberRepository.existsById(id)) {
      UserGroupMember member = new UserGroupMember();
      member.setId(id);
      member.setGroup(group);
      member.setUser(user);
      userGroupMemberRepository.save(member);
    }
  }
}
