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
    @NotNull(message = "{validation.project.id.required}") Long projectId,
    Long issueId,
    @NotBlank(message = "{validation.timeEntry.activity.required}") @Size(max = 64)
        String activityName,
    @NotNull(message = "{validation.timeEntry.spentOn.required}") LocalDate spentOn,
    @NotNull(message = "{validation.timeEntry.hours.required}")
        @DecimalMin(value = "0.0", message = "{validation.timeEntry.hours.min}")
        @Digits(integer = 6, fraction = 2, message = "{validation.timeEntry.hours.digits}")
        BigDecimal hours,
    @Size(max = 512) String comments) {}
