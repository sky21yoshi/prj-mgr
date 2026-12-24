package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;

/** 工数レポートの期間粒度別推移 1 行を表す DTO。 */
public record TimeReportPeriodRow(
    String periodKey, String periodLabel, BigDecimal hours, long entryCount) {}
