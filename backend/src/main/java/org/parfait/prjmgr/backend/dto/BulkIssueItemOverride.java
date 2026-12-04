package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * テンプレート一括チケット登録時の明細単位オーバーライド指定 DTO。
 *
 * @param templateItemId 対象テンプレート明細 ID
 * @param included 起票対象フラグ（{@code false} の場合はスキップ、未指定時は {@code true}）
 * @param subject 上書き後の題名（任意）
 * @param assigneeId 個別担当者ユーザー ID（任意）
 * @param estimatedHours 個別予定工数（任意）
 */
public record BulkIssueItemOverride(
    @NotNull(message = "テンプレート明細IDは必須です") Long templateItemId,
    Boolean included,
    String subject,
    Long assigneeId,
    BigDecimal estimatedHours) {}
