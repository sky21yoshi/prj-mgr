package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;

/** プロジェクト単位の予実比較サマリー 1 行を表す DTO。 */
public record TimeBudgetProjectRow(
    Long projectId,
    String projectName,
    BigDecimal estimatedHours,
    BigDecimal actualHours,
    BigDecimal unassignedIssueActualHours,
    BigDecimal varianceHours,
    BigDecimal consumptionRate,
    boolean overrun) {}
