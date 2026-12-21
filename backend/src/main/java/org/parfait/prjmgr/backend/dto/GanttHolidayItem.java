package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.entity.Holiday;

/** ガントチャート描画用の軽量祝日・休日 DTO。 */
public record GanttHolidayItem(LocalDate date, String name, String holidayType) {

  /** {@link Holiday} エンティティからガントチャート用祝日 DTO を生成します。 */
  public static GanttHolidayItem from(Holiday holiday) {
    return new GanttHolidayItem(
        holiday.getHolidayDate(), holiday.getName(), holiday.getHolidayType());
  }
}
