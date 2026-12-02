package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.User;

/** ユーザー情報レスポンス DTO。 */
public record UserResponse(
    Long id,
    String username,
    String email,
    String displayName,
    String language,
    boolean admin,
    boolean active,
    OffsetDateTime createdAt) {

  public static UserResponse from(User user) {
    return new UserResponse(
        user.getId(),
        user.getUsername(),
        user.getEmail(),
        user.getDisplayName(),
        user.getLanguage(),
        user.isAdmin(),
        user.isActive(),
        user.getCreatedAt());
  }
}
