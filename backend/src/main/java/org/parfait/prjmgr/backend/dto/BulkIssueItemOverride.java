package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * テンプレート一括チケット登録時の明細単位オーバーライド指定 DTO。
 *
 * @param templateItemId 対象テンプレート明細 ID
 * @param included 起票対象フラグ（{@code false} の場合はスキップ、未指定時は {@code true}）
 * @param subject 上書き後の題名（任意）
 * @param assigneeId 個別担当者ユーザー ID（任意、{@code assigneeGroupId}・{@code clearAssignee=true} と同時指定不可）
 * @param assigneeGroupId 個別担当グループ ID（任意、{@code assigneeId}・{@code clearAssignee=true} と同時指定不可）
 * @param clearAssignee 共通担当者を引き継がず未割り当てにする場合は {@code true}（任意）
 * @param estimatedHours 個別予定工数（任意）
 */
public record BulkIssueItemOverride(
    @NotNull(message = "{validation.template.itemId.required}") Long templateItemId,
    Boolean included,
    String subject,
    Long assigneeId,
    Long assigneeGroupId,
    Boolean clearAssignee,
    @DecimalMin(value = "0.0", message = "{validation.issue.estimatedHours.min}")
        @Digits(integer = 6, fraction = 2, message = "{validation.issue.estimatedHours.digits}")
        BigDecimal estimatedHours) {

  /** 既存呼び出し元との後方互換用コンストラクタ。 */
  public BulkIssueItemOverride(
      Long templateItemId,
      Boolean included,
      String subject,
      Long assigneeId,
      BigDecimal estimatedHours) {
    this(templateItemId, included, subject, assigneeId, null, null, estimatedHours);
  }
}
