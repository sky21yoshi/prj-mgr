package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;

/** 工数集計レスポンス DTO。 */
public record TimeSummaryResponse(BigDecimal totalHours, long entryCount) {}
