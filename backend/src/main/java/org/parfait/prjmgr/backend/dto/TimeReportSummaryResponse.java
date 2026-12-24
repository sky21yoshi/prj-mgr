package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** 多軸工数集計および期間推移レポートのレスポンス DTO。 */
public record TimeReportSummaryResponse(
    LocalDate fromDate,
    LocalDate toDate,
    String groupBy,
    String granularity,
    BigDecimal totalHours,
    long totalEntries,
    List<TimeReportBreakdownRow> breakdowns,
    List<TimeReportPeriodRow> periods) {}
