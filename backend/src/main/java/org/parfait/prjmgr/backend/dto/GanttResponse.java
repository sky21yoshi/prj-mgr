package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.util.List;

/** ガントチャート描画データ一式を返却するルートレスポンス DTO。 */
public record GanttResponse(
    LocalDate today,
    LocalDate rangeStart,
    LocalDate rangeEnd,
    int totalCount,
    int maxItems,
    boolean truncated,
    List<GanttIssueItem> items,
    List<GanttMilestoneItem> milestones,
    List<GanttHolidayItem> holidays) {}
