package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;
import org.parfait.prjmgr.backend.entity.UserGroup;

/** 所属メンバー一覧を含むユーザーグループ詳細レスポンス DTO。 */
public record UserGroupResponse(
    Long id,
    String name,
    String description,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    List<GroupMemberResponse> members) {

  /**
   * {@link UserGroup} エンティティと所属メンバー一覧からレスポンス DTO を生成します。
   *
   * @param group ユーザーグループエンティティ
   * @param members 所属メンバー一覧
   * @return グループ詳細レスポンス DTO
   */
  public static UserGroupResponse from(UserGroup group, List<GroupMemberResponse> members) {
    return new UserGroupResponse(
        group.getId(),
        group.getName(),
        group.getDescription(),
        group.getCreatedAt(),
        group.getUpdatedAt(),
        members != null ? members : List.of());
  }
}
