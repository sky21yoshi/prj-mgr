package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

/** 作業時間（工数）記録リクエスト DTO。 */
public record TimeEntryRequest(
    @NotNull(message = "プロジェクトIDは必須です") Long projectId,
    Long issueId,
    @NotBlank(message = "作業分類は必須です") @Size(max = 64) String activityName,
    @NotNull(message = "作業日は必須です") LocalDate spentOn,
    @NotNull(message = "作業時間は必須です")
        @DecimalMin(value = "0.0", message = "作業時間は0以上で指定してください")
        @Digits(integer = 6, fraction = 2, message = "作業時間は整数部6桁・小数部2桁以内で指定してください")
        BigDecimal hours,
    @Size(max = 512) String comments) {}
