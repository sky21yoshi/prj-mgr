package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.entity.Holiday;

/** カレンダー画面に表示する祝日・休日 DTO。 */
public record CalendarHolidayItem(Long id, LocalDate holidayDate, String name, String holidayType) {

  /**
   * {@link Holiday} エンティティからカレンダー用祝日 DTO を生成します。
   *
   * @param holiday 祝日エンティティ
   * @return カレンダー用祝日 DTO
   */
  public static CalendarHolidayItem from(Holiday holiday) {
    return new CalendarHolidayItem(
        holiday.getId(), holiday.getHolidayDate(), holiday.getName(), holiday.getHolidayType());
  }
}
