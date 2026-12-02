package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.Version;

/** バージョンレスポンス DTO。 */
public record VersionResponse(
    Long id,
    Long projectId,
    String name,
    String description,
    LocalDate dueDate,
    String status,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {

  /** {@link Version} エンティティからレスポンス DTO を生成します。 */
  public static VersionResponse from(Version version) {
    return new VersionResponse(
        version.getId(),
        version.getProject().getId(),
        version.getName(),
        version.getDescription(),
        version.getDueDate(),
        version.getStatus(),
        version.getCreatedAt(),
        version.getUpdatedAt());
  }
}
