package org.parfait.prjmgr.backend.dto;

import org.parfait.prjmgr.backend.entity.User;

/** グループ所属メンバー情報を表すレスポンス DTO。 */
public record GroupMemberResponse(
    Long userId, String username, String displayName, boolean active) {

  /**
   * {@link User} エンティティからグループメンバー DTO を生成します。
   *
   * @param user ユーザーエンティティ
   * @return グループメンバー DTO
   */
  public static GroupMemberResponse from(User user) {
    return new GroupMemberResponse(
        user.getId(), user.getUsername(), user.getDisplayName(), user.isActive());
  }
}
