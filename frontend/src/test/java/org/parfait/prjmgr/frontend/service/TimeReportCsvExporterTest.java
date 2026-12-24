package org.parfait.prjmgr.frontend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetIssueRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetReportDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportBreakdownRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportPeriodRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportSummaryDto;

/** {@link TimeReportCsvExporter} の BOM・日本語列・数式インジェクション無害化テスト。 */
class TimeReportCsvExporterTest {

  private final TimeReportCsvExporter exporter = new TimeReportCsvExporter();

  @Test
  void exportsSummaryCsvWithUtf8BomAndSanitizesFormulaCells() {
    TimeReportSummaryDto summary =
        new TimeReportSummaryDto(
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 31),
            "PROJECT",
            "MONTHLY",
            new BigDecimal("10.00"),
            2L,
            List.of(
                new TimeReportBreakdownRowDto(
                    "1", "=SUM(A1:A2)", new BigDecimal("10.00"), 2L, new BigDecimal("100.0"))),
            List.of(new TimeReportPeriodRowDto("2026-12", "2026-12", new BigDecimal("10.00"), 2L)));

    byte[] bytes = exporter.exportSummaryCsv(summary);
    assertThat(bytes[0]).isEqualTo((byte) 0xEF);
    assertThat(bytes[1]).isEqualTo((byte) 0xBB);
    assertThat(bytes[2]).isEqualTo((byte) 0xBF);

    String text = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
    assertThat(text).contains("区分,項目,工数(時間),件数,構成比(%)");
    assertThat(text).contains("'=SUM(A1:A2)");
    assertThat(text).contains("期間推移,2026-12,10.00,2");
  }

  @Test
  void exportsBudgetCsvPreservingNegativeVarianceAndSanitizingSubject() {
    TimeBudgetReportDto report =
        new TimeBudgetReportDto(
            new BigDecimal("10.00"),
            new BigDecimal("7.50"),
            BigDecimal.ZERO,
            new BigDecimal("-2.50"),
            new BigDecimal("75.0"),
            0,
            List.of(),
            List.of(
                new TimeBudgetIssueRowDto(
                    5L,
                    1L,
                    "デモPJ",
                    "Feature",
                    "進行中",
                    "v1.0",
                    "@danger,題名",
                    new BigDecimal("10.00"),
                    new BigDecimal("7.50"),
                    new BigDecimal("-2.50"),
                    new BigDecimal("75.0"),
                    false,
                    false)));

    byte[] bytes = exporter.exportBudgetCsv(report);
    String text = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
    assertThat(text).contains("\"'@danger,題名\"");
    assertThat(text).contains(",-2.50,75.0,");
  }
}
