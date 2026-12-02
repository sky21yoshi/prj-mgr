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

  @Transactional(readOnly = true)
  public List<UserResponse> findAllUsers() {
    return userRepository.findAll().stream().map(UserResponse::from).toList();
  }

  @Transactional(readOnly = true)
  public UserResponse findUser(Long id) {
    User user =
        userRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + id));
    return UserResponse.from(user);
  }

  @Transactional(readOnly = true)
  public List<UserGroup> findAllGroups() {
    return userGroupRepository.findAll();
  }

  @Transactional
  public UserGroup createGroup(String name, String description, Long operatorUserId) {
    authorizationService.requireSystemAdmin(operatorUserId);
    if (userGroupRepository.existsByName(name)) {
      throw new ConflictException("グループ名は既に存在します: " + name);
    }
    UserGroup group = new UserGroup();
    group.setName(name);
    group.setDescription(description);
    return userGroupRepository.save(group);
  }

  @Transactional
  public void addUserToGroup(Long groupId, Long userId, Long operatorUserId) {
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
    if (!userGroupMemberRepository.existsById(id)) {
      UserGroupMember member = new UserGroupMember();
      member.setId(id);
      member.setGroup(group);
      member.setUser(user);
      userGroupMemberRepository.save(member);
    }
  }
}
