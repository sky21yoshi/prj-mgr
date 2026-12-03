package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueTemplate;

/**
 * チケットテンプレートのレスポンス DTO。
 *
 * @param id テンプレート ID
 * @param projectId 対象プロジェクト ID（グローバル時は null）
 * @param projectName 対象プロジェクト名（グローバル時は null）
 * @param name テンプレート名
 * @param description 説明
 * @param active 有効フラグ
 * @param createdById 作成者ユーザー ID
 * @param createdByName 作成者表示名
 * @param items 明細リスト
 * @param createdAt 作成日時
 * @param updatedAt 更新日時
 */
public record IssueTemplateResponse(
    Long id,
    Long projectId,
    String projectName,
    String name,
    String description,
    boolean active,
    Long createdById,
    String createdByName,
    List<IssueTemplateItemResponse> items,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {

  /**
   * エンティティからレスポンス DTO を生成します。
   *
   * @param template テンプレートエンティティ
   * @return レスポンス DTO
   */
  public static IssueTemplateResponse from(IssueTemplate template) {
    List<IssueTemplateItemResponse> itemResponses =
        template.getItems().stream().map(IssueTemplateItemResponse::from).toList();
    return new IssueTemplateResponse(
        template.getId(),
        template.getProject() != null ? template.getProject().getId() : null,
        template.getProject() != null ? template.getProject().getName() : null,
        template.getName(),
        template.getDescription(),
        template.isActive(),
        template.getCreatedBy().getId(),
        template.getCreatedBy().getDisplayName(),
        itemResponses,
        template.getCreatedAt(),
        template.getUpdatedAt());
  }
}
