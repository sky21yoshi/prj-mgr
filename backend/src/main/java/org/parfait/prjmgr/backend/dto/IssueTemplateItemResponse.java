package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;
import org.parfait.prjmgr.backend.entity.IssueTemplateItem;

/**
 * チケットテンプレート明細のレスポンス DTO。
 *
 * @param id 明細 ID
 * @param displayOrder 表示順
 * @param trackerId トラッカー ID
 * @param trackerName トラッカー名
 * @param statusId ステータス ID
 * @param statusName ステータス名
 * @param priorityId 優先度 ID
 * @param priorityName 優先度名
 * @param subject 題名
 * @param description 説明
 * @param estimatedHours 予定工数
 */
public record IssueTemplateItemResponse(
    Long id,
    int displayOrder,
    Long trackerId,
    String trackerName,
    Long statusId,
    String statusName,
    Long priorityId,
    String priorityName,
    String subject,
    String description,
    BigDecimal estimatedHours) {

  /**
   * エンティティからレスポンス DTO を生成します。
   *
   * @param item テンプレート明細エンティティ
   * @return レスポンス DTO
   */
  public static IssueTemplateItemResponse from(IssueTemplateItem item) {
    return new IssueTemplateItemResponse(
        item.getId(),
        item.getDisplayOrder(),
        item.getTracker().getId(),
        item.getTracker().getName(),
        item.getStatus().getId(),
        item.getStatus().getName(),
        item.getPriority().getId(),
        item.getPriority().getName(),
        item.getSubject(),
        item.getDescription(),
        item.getEstimatedHours());
  }
}
