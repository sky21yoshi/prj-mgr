package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;

/** チケット単位の予実比較明細 1 行を表す DTO。 */
public record TimeBudgetIssueRow(
    Long issueId,
    Long projectId,
    String projectName,
    String trackerName,
    String statusName,
    String versionName,
    String subject,
    BigDecimal estimatedHours,
    BigDecimal actualHours,
    BigDecimal varianceHours,
    BigDecimal consumptionRate,
    boolean overrun,
    boolean hasChildren) {}
