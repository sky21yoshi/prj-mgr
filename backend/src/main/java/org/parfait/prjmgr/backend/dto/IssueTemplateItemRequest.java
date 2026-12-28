package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * チケットテンプレート明細の作成・更新リクエスト DTO。
 *
 * @param displayOrder 表示・生成順（未指定時は 1 始まり連番）
 * @param trackerId トラッカー ID
 * @param statusId 初期ステータス ID
 * @param priorityId 優先度 ID
 * @param subject チケット題名
 * @param description チケット説明
 * @param estimatedHours 予定工数
 */
public record IssueTemplateItemRequest(
    Integer displayOrder,
    @NotNull(message = "{validation.tracker.required}") Long trackerId,
    @NotNull(message = "{validation.status.required}") Long statusId,
    @NotNull(message = "{validation.priority.required}") Long priorityId,
    @NotBlank(message = "{validation.template.item.subject.required}")
        @Size(max = 255, message = "{validation.template.item.subject.size}")
        String subject,
    String description,
    @DecimalMin(value = "0.0", message = "{validation.issue.estimatedHours.min}")
        @Digits(integer = 6, fraction = 2, message = "{validation.issue.estimatedHours.digits}")
        BigDecimal estimatedHours) {}
