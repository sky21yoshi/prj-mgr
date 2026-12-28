package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 祝日・休日登録／更新リクエスト DTO。 */
public record HolidayRequest(
    @NotNull(message = "{validation.holiday.date.required}") LocalDate holidayDate,
    @NotBlank(message = "{validation.name.required}")
        @Size(max = 128, message = "{validation.name.size128}")
        String name,
    String holidayType) {}
