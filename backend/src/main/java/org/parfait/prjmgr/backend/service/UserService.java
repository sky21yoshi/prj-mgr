package org.parfait.prjmgr.backend.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.parfait.prjmgr.backend.dto.PasswordResetResponse;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
  private final AuthorizationService authorizationService;
  private final PasswordEncoder passwordEncoder;
  private final SecureRandom secureRandom = new SecureRandom();

  public UserService(
      UserRepository userRepository,
      UserGroupRepository userGroupRepository,
      UserGroupMemberRepository userGroupMemberRepository,
      AuthorizationService authorizationService,
      PasswordEncoder passwordEncoder) {
    this.userRepository = userRepository;
    this.userGroupRepository = userGroupRepository;
    this.userGroupMemberRepository = userGroupMemberRepository;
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
      throw new IllegalArgumentException("自分自身のパスワードは初期化できません");
    }
    User target =
        userRepository
            .findById(targetUserId)
            .orElseThrow(() -> new ResourceNotFoundException("ユーザーが見つかりません: " + targetUserId));
    if (!target.isActive()) {
      throw new IllegalArgumentException("無効化されたユーザーのパスワードは初期化できません");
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
