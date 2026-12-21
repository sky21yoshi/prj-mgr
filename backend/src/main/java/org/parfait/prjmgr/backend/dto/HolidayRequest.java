package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** 祝日・休日登録／更新リクエスト DTO。 */
public record HolidayRequest(
    @NotNull(message = "日付は必須です") LocalDate holidayDate,
    @NotBlank(message = "名称は必須です") @Size(max = 128, message = "名称は128文字以内で入力してください") String name,
    String holidayType) {}
