package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.entity.Role;

/** プロジェクトメンバーレスポンス DTO。 */
public record ProjectMemberResponse(
    Long id,
    Long projectId,
    Long userId,
    String username,
    String displayName,
    List<String> roleNames,
    OffsetDateTime createdAt) {

  /** {@link ProjectMember} エンティティからレスポンス DTO を生成します。 */
  public static ProjectMemberResponse from(ProjectMember member) {
    List<String> roles = member.getRoles().stream().map(Role::getName).sorted().toList();
    return new ProjectMemberResponse(
        member.getId(),
        member.getProject().getId(),
        member.getUser().getId(),
        member.getUser().getUsername(),
        member.getUser().getDisplayName(),
        roles,
        member.getCreatedAt());
  }
}
