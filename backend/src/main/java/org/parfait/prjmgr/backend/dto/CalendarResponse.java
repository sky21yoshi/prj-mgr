package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.util.List;

/** カレンダー描画用データの集約レスポンス DTO。 */
public record CalendarResponse(
    String view,
    LocalDate today,
    LocalDate baseDate,
    int year,
    int month,
    LocalDate periodStart,
    LocalDate periodEnd,
    LocalDate gridStart,
    LocalDate gridEnd,
    int totalCount,
    int limit,
    boolean truncated,
    List<CalendarIssueItem> items,
    List<CalendarMilestoneItem> milestones,
    List<CalendarHolidayItem> holidays) {}
