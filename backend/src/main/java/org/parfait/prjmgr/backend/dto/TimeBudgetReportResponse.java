package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;
import java.util.List;

/** 予定工数と累計実績工数の予実比較レポートレスポンス DTO。 */
public record TimeBudgetReportResponse(
    BigDecimal totalEstimatedHours,
    BigDecimal totalActualHours,
    BigDecimal unassignedIssueActualHours,
    BigDecimal totalVarianceHours,
    BigDecimal totalConsumptionRate,
    int overrunIssueCount,
    List<TimeBudgetProjectRow> projects,
    List<TimeBudgetIssueRow> issues) {}
