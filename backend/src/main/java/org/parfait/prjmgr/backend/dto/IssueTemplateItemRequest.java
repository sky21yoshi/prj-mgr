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
    @NotNull(message = "トラッカーは必須です") Long trackerId,
    @NotNull(message = "ステータスは必須です") Long statusId,
    @NotNull(message = "優先度は必須です") Long priorityId,
    @NotBlank(message = "明細の題名は必須です") @Size(max = 255, message = "明細の題名は255文字以内で入力してください")
        String subject,
    String description,
    @DecimalMin(value = "0.0", message = "予定工数は0以上で入力してください")
        @Digits(integer = 6, fraction = 2, message = "予定工数は整数部6桁・小数部2桁以内で入力してください")
        BigDecimal estimatedHours) {}
