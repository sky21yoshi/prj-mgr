package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;

/** 工数レポートの集計軸別内訳 1 行を表す DTO。 */
public record TimeReportBreakdownRow(
    String key, String label, BigDecimal hours, long entryCount, BigDecimal ratioPercent) {}
