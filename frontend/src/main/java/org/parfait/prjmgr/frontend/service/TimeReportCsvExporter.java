package org.parfait.prjmgr.frontend.service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetIssueRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetReportDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportBreakdownRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportPeriodRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportSummaryDto;
import org.springframework.stereotype.Service;

/** 工数集計レポートおよび予実比較レポートを UTF-8（BOM 付き）CSV へ出力するサービス。 */
@Service
public class TimeReportCsvExporter {

  private static final byte[] UTF8_BOM = new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
  private static final Pattern SIGNED_NUMBER = Pattern.compile("^[+-]?\\d+(\\.\\d+)?$");

  /**
   * 多軸集計・期間推移レポートの CSV バイト列（UTF-8 BOM 付き）を生成します。
   *
   * @param summary 多軸集計レスポンス
   * @return UTF-8 BOM 付き CSV バイト配列
   */
  public byte[] exportSummaryCsv(TimeReportSummaryDto summary) {
    StringBuilder sb = new StringBuilder();
    sb.append("区分,項目,工数(時間),件数,構成比(%)\r\n");
    if (summary != null) {
      if (summary.breakdowns() != null) {
        for (TimeReportBreakdownRowDto row : summary.breakdowns()) {
          sb.append(cell("内訳"))
              .append(',')
              .append(cell(row.label()))
              .append(',')
              .append(numCell(row.hours()))
              .append(',')
              .append(row.entryCount())
              .append(',')
              .append(numCell(row.ratioPercent()))
              .append("\r\n");
        }
      }
      if (summary.periods() != null) {
        for (TimeReportPeriodRowDto row : summary.periods()) {
          sb.append(cell("期間推移"))
              .append(',')
              .append(cell(row.periodLabel()))
              .append(',')
              .append(numCell(row.hours()))
              .append(',')
              .append(row.entryCount())
              .append(',')
              .append("")
              .append("\r\n");
        }
      }
      sb.append(cell("合計"))
          .append(',')
          .append(cell(summary.fromDate() + "〜" + summary.toDate()))
          .append(',')
          .append(numCell(summary.totalHours()))
          .append(',')
          .append(summary.totalEntries())
          .append(',')
          .append("100.0")
          .append("\r\n");
    }
    return withBom(sb.toString());
  }

  /**
   * 予実比較レポートの CSV バイト列（UTF-8 BOM 付き）を生成します。
   *
   * @param report 予実比較レスポンス
   * @return UTF-8 BOM 付き CSV バイト配列
   */
  public byte[] exportBudgetCsv(TimeBudgetReportDto report) {
    StringBuilder sb = new StringBuilder();
    sb.append("チケットID,プロジェクト,トラッカー,ステータス,バージョン,題名,予定工数(時間),実績工数(時間),差異(時間),消化率(%),超過,親チケット\r\n");
    if (report != null && report.issues() != null) {
      for (TimeBudgetIssueRowDto row : report.issues()) {
        sb.append(row.issueId())
            .append(',')
            .append(cell(row.projectName()))
            .append(',')
            .append(cell(row.trackerName()))
            .append(',')
            .append(cell(row.statusName()))
            .append(',')
            .append(cell(row.versionName()))
            .append(',')
            .append(cell(row.subject()))
            .append(',')
            .append(numCell(row.estimatedHours()))
            .append(',')
            .append(numCell(row.actualHours()))
            .append(',')
            .append(numCell(row.varianceHours()))
            .append(',')
            .append(numCell(row.consumptionRate()))
            .append(',')
            .append(row.overrun() ? "超過" : "")
            .append(',')
            .append(row.hasChildren() ? "親" : "")
            .append("\r\n");
      }
    }
    return withBom(sb.toString());
  }

  private byte[] withBom(String csv) {
    byte[] body = csv.getBytes(StandardCharsets.UTF_8);
    byte[] out = new byte[UTF8_BOM.length + body.length];
    System.arraycopy(UTF8_BOM, 0, out, 0, UTF8_BOM.length);
    System.arraycopy(body, 0, out, UTF8_BOM.length, body.length);
    return out;
  }

  private String numCell(BigDecimal value) {
    return value != null ? value.toPlainString() : "";
  }

  private String cell(String raw) {
    if (raw == null) {
      return "";
    }
    String safe = sanitizeFormula(raw);
    boolean needsQuote =
        safe.contains(",") || safe.contains("\"") || safe.contains("\n") || safe.contains("\r");
    if (!needsQuote) {
      return safe;
    }
    return "\"" + safe.replace("\"", "\"\"") + "\"";
  }

  private String sanitizeFormula(String value) {
    if (value.isEmpty() || SIGNED_NUMBER.matcher(value).matches()) {
      return value;
    }
    char first = value.charAt(0);
    if (first == '='
        || first == '+'
        || first == '-'
        || first == '@'
        || first == '\t'
        || first == '\r') {
      return "'" + value;
    }
    return value;
  }
}
