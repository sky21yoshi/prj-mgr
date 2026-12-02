package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.Project;

/** プロジェクトレスポンス DTO。 */
public record ProjectResponse(
    Long id,
    Long parentId,
    String identifier,
    String name,
    String description,
    String status,
    boolean publicProject,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {

  /** {@link Project} エンティティからレスポンス DTO を生成します。 */
  public static ProjectResponse from(Project project) {
    return new ProjectResponse(
        project.getId(),
        project.getParent() != null ? project.getParent().getId() : null,
        project.getIdentifier(),
        project.getName(),
        project.getDescription(),
        project.getStatus(),
        project.isPublicProject(),
        project.getCreatedAt(),
        project.getUpdatedAt());
  }
}
