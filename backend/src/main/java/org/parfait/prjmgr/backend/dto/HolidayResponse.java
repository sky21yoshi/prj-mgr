package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.Holiday;

/** 祝日・休日マスタ管理用レスポンス DTO。 */
public record HolidayResponse(
    Long id,
    LocalDate holidayDate,
    String name,
    String holidayType,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {

  /** {@link Holiday} エンティティからレスポンス DTO を生成します。 */
  public static HolidayResponse from(Holiday holiday) {
    return new HolidayResponse(
        holiday.getId(),
        holiday.getHolidayDate(),
        holiday.getName(),
        holiday.getHolidayType(),
        holiday.getCreatedAt(),
        holiday.getUpdatedAt());
  }
}
