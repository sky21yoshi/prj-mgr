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
    OffsetDateTime updatedAt,
    boolean canManage) {

  /** 既存呼び出し元・テスト互換のための 9 引数コンストラクタ（canManage=false）。 */
  public ProjectResponse(
      Long id,
      Long parentId,
      String identifier,
      String name,
      String description,
      String status,
      boolean publicProject,
      OffsetDateTime createdAt,
      OffsetDateTime updatedAt) {
    this(
        id,
        parentId,
        identifier,
        name,
        description,
        status,
        publicProject,
        createdAt,
        updatedAt,
        false);
  }

  /** {@link Project} エンティティからレスポンス DTO を生成します（管理権限フラグは false）。 */
  public static ProjectResponse from(Project project) {
    return from(project, false);
  }

  /**
   * {@link Project} エンティティと管理権限フラグからレスポンス DTO を生成します。
   *
   * @param project プロジェクトエンティティ
   * @param canManage 対象プロジェクトの管理権限を持つ場合 {@code true}
   * @return プロジェクトレスポンス DTO
   */
  public static ProjectResponse from(Project project, boolean canManage) {
    return new ProjectResponse(
        project.getId(),
        project.getParent() != null ? project.getParent().getId() : null,
        project.getIdentifier(),
        project.getName(),
        project.getDescription(),
        project.getStatus(),
        project.isPublicProject(),
        project.getCreatedAt(),
        project.getUpdatedAt(),
        canManage);
  }
}
