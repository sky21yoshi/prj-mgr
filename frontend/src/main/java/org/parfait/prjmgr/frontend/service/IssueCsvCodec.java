package org.parfait.prjmgr.frontend.service;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueCsvImportRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueExportRowDto;
import org.springframework.stereotype.Service;

/**
 * チケット CSV のエンコード（エクスポート・テンプレート生成）およびデコード（インポート解析）を行うサービス。
 *
 * <p>RFC 4180 準拠のエスケープ・パース、UTF-8 BOM 処理、日英ヘッダー両対応、および数式インジェクション対策（エクスポート時の先頭 {@code '}
 * 付与およびインポート時の先頭 {@code '} 1 文字復元）を提供します。
 */
@Service
public class IssueCsvCodec {

  /** CSV インポートで許容する最大データ行数。 */
  public static final int MAX_IMPORT_ROWS = 500;

  /** CSV インポートで許容する最大ファイルサイズ（5 MB）。 */
  public static final long MAX_IMPORT_FILE_SIZE_BYTES = 5L * 1024L * 1024L;

  private static final byte[] UTF8_BOM = new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

  private static final List<String> EXPORT_HEADERS =
      List.of(
          "ID", "プロジェクト", "トラッカー", "ステータス", "優先度", "題名", "説明", "担当者", "担当グループ", "対象バージョン",
          "親チケットID", "開始予定日", "期日", "開始日", "完了日", "予定工数", "進捗率", "作成者", "作成日時", "更新日時");

  private static final Map<String, String> HEADER_TO_CANONICAL = buildHeaderMap();

  /**
   * CSV 解析結果を保持するレコード。
   *
   * @param presentColumns CSV ヘッダーに存在した正規化列名集合
   * @param rows 解析済みデータ行一覧
   */
  public record ParsedCsvResult(Set<String> presentColumns, List<IssueCsvImportRowDto> rows) {}

  /**
   * エクスポート行リストを UTF-8 BOM 付き RFC 4180 CSV バイト列へ変換します。
   *
   * @param rows エクスポート行 DTO 一覧
   * @return UTF-8 BOM 付き CSV バイト配列
   */
  public byte[] encodeExport(List<IssueExportRowDto> rows) {
    StringBuilder sb = new StringBuilder();
    appendCsvRow(sb, EXPORT_HEADERS);
    if (rows != null) {
      for (IssueExportRowDto row : rows) {
        List<String> cells =
            List.of(
                row.id() != null ? row.id().toString() : "",
                sanitizeFormula(row.projectIdentifier()),
                sanitizeFormula(row.trackerName()),
                sanitizeFormula(row.statusName()),
                sanitizeFormula(row.priorityName()),
                sanitizeFormula(row.subject()),
                sanitizeFormula(row.description()),
                sanitizeFormula(row.assigneeUsername()),
                sanitizeFormula(row.assigneeGroupName()),
                sanitizeFormula(row.versionName()),
                row.parentId() != null ? row.parentId().toString() : "",
                row.startDate() != null ? row.startDate().toString() : "",
                row.dueDate() != null ? row.dueDate().toString() : "",
                row.actualStartDate() != null ? row.actualStartDate().toString() : "",
                row.actualEndDate() != null ? row.actualEndDate().toString() : "",
                row.estimatedHours() != null
                    ? row.estimatedHours().stripTrailingZeros().toPlainString()
                    : "",
                String.valueOf(row.doneRatio()),
                sanitizeFormula(row.authorUsername()),
                row.createdAt() != null
                    ? row.createdAt().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                    : "",
                row.updatedAt() != null
                    ? row.updatedAt().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                    : "");
        appendCsvRow(sb, cells);
      }
    }
    return toUtf8BomBytes(sb.toString());
  }

  /**
   * 日本語ヘッダーとサンプル行を含むテンプレート CSV（UTF-8 BOM 付き）を生成します。
   *
   * @param sampleProjectIdentifier サンプル行に記載するプロジェクト識別子（未指定時は {@code demo-project}）
   * @return UTF-8 BOM 付きテンプレート CSV バイト配列
   */
  public byte[] encodeTemplate(String sampleProjectIdentifier) {
    String projectId =
        (sampleProjectIdentifier != null && !sampleProjectIdentifier.isBlank())
            ? sampleProjectIdentifier
            : "demo-project";
    StringBuilder sb = new StringBuilder();
    appendCsvRow(
        sb,
        List.of(
            "ID", "プロジェクト", "トラッカー", "ステータス", "優先度", "題名", "説明", "担当者", "担当グループ", "対象バージョン",
            "親チケットID", "開始予定日", "期日", "開始日", "完了日", "予定工数", "進捗率"));
    appendCsvRow(
        sb,
        List.of(
            "",
            projectId,
            "Feature",
            "新規",
            "通常",
            "サンプルチケット題名",
            "ここに説明を記載します（改行も可能）",
            "",
            "",
            "",
            "",
            "2026-12-01",
            "2026-12-15",
            "",
            "",
            "4.0",
            "0"));
    return toUtf8BomBytes(sb.toString());
  }

  /**
   * アップロードされた CSV バイト列を UTF-8（BOM 有無両対応）として解析し、インポート用行一覧へ変換します。
   *
   * @param bytes CSV ファイルのバイト配列
   * @return 正規化列名集合およびデータ行一覧
   * @throws IllegalArgumentException 空ファイル・不正 UTF-8・ヘッダー不正・行数上限超過などの場合
   */
  public ParsedCsvResult parseImport(byte[] bytes) {
    if (bytes == null || bytes.length == 0) {
      throw new IllegalArgumentException("CSVファイルが空です。");
    }
    if (bytes.length > MAX_IMPORT_FILE_SIZE_BYTES) {
      throw new IllegalArgumentException("CSVファイルのサイズが上限（5MB）を超えています。");
    }
    String text = decodeStrictUtf8(bytes);
    if (!text.isEmpty() && text.charAt(0) == '\uFEFF') {
      text = text.substring(1);
    }
    if (text.isBlank()) {
      throw new IllegalArgumentException("CSVファイルにデータが含まれていません。");
    }

    List<ParsedRecord> records = parseRfc4180(text);
    if (records.isEmpty()) {
      throw new IllegalArgumentException("CSVファイルにヘッダー行がありません。");
    }

    List<String> rawHeaders = records.get(0).fields();
    Map<Integer, String> columnIndexToKey = new LinkedHashMap<>();
    Set<String> presentColumns = new LinkedHashSet<>();
    for (int i = 0; i < rawHeaders.size(); i++) {
      String header = rawHeaders.get(i) != null ? rawHeaders.get(i).trim() : "";
      if (header.isEmpty()) {
        continue;
      }
      String canonical = resolveCanonicalColumn(header);
      if (canonical != null) {
        columnIndexToKey.put(i, canonical);
        presentColumns.add(canonical);
      }
    }
    if (presentColumns.isEmpty()) {
      throw new IllegalArgumentException("認識できる列ヘッダーが見つかりません。テンプレートCSVの列名を確認してください。");
    }

    List<IssueCsvImportRowDto> rows = new ArrayList<>();
    for (int r = 1; r < records.size(); r++) {
      ParsedRecord rec = records.get(r);
      if (isCompletelyBlankRow(rec.fields())) {
        continue;
      }
      if (rows.size() >= MAX_IMPORT_ROWS) {
        throw new IllegalArgumentException("CSVのデータ行数が上限（" + MAX_IMPORT_ROWS + "行）を超えています。");
      }
      Map<String, String> values = new LinkedHashMap<>();
      for (Map.Entry<Integer, String> entry : columnIndexToKey.entrySet()) {
        int colIdx = entry.getKey();
        String rawVal = colIdx < rec.fields().size() ? rec.fields().get(colIdx) : "";
        values.put(entry.getValue(), rawVal);
      }
      rows.add(
          new IssueCsvImportRowDto(
              rec.startLineNumber(),
              trimOrEmpty(values.get("id")),
              restoreFormulaText(trimOrEmpty(values.get("project"))),
              restoreFormulaText(trimOrEmpty(values.get("tracker"))),
              restoreFormulaText(trimOrEmpty(values.get("status"))),
              restoreFormulaText(trimOrEmpty(values.get("priority"))),
              restoreFormulaText(trimOrEmpty(values.get("subject"))),
              restoreFormulaText(
                  values.get("description") != null ? values.get("description") : ""),
              restoreFormulaText(trimOrEmpty(values.get("assignee"))),
              restoreFormulaText(trimOrEmpty(values.get("assigneeGroup"))),
              restoreFormulaText(trimOrEmpty(values.get("version"))),
              trimOrEmpty(values.get("parentId")),
              trimOrEmpty(values.get("startDate")),
              trimOrEmpty(values.get("dueDate")),
              trimOrEmpty(values.get("actualStartDate")),
              trimOrEmpty(values.get("actualEndDate")),
              trimOrEmpty(values.get("estimatedHours")),
              trimOrEmpty(values.get("doneRatio"))));
    }

    if (rows.isEmpty()) {
      throw new IllegalArgumentException("ヘッダー行のみでデータ行が存在しません。");
    }
    return new ParsedCsvResult(presentColumns, rows);
  }

  /**
   * テキストセルの数式インジェクション対策として、先頭が {@code =}, {@code +}, {@code -}, {@code @} の場合に先頭へ {@code '} を付与します。
   *
   * @param value 元の文字列
   * @return 無害化済み文字列（null の場合は空文字）
   */
  public String sanitizeFormula(String value) {
    if (value == null || value.isEmpty()) {
      return "";
    }
    char first = value.charAt(0);
    if (first == '=' || first == '+' || first == '-' || first == '@') {
      return "'" + value;
    }
    return value;
  }

  /**
   * エクスポート時の数式無害化と往復互換性を保つため、{@code '=}, {@code '+}, {@code '-}, {@code '@} で始まる文字列から先頭の {@code '}
   * を 1 文字除去します。
   *
   * @param value 取り込み文字列
   * @return 復元後文字列
   */
  public String restoreFormulaText(String value) {
    if (value == null || value.length() < 2 || value.charAt(0) != '\'') {
      return value != null ? value : "";
    }
    char second = value.charAt(1);
    if (second == '=' || second == '+' || second == '-' || second == '@') {
      return value.substring(1);
    }
    return value;
  }

  private void appendCsvRow(StringBuilder sb, List<String> cells) {
    for (int i = 0; i < cells.size(); i++) {
      if (i > 0) {
        sb.append(',');
      }
      sb.append(escapeCsvCell(cells.get(i)));
    }
    sb.append("\r\n");
  }

  private String escapeCsvCell(String cell) {
    if (cell == null) {
      return "";
    }
    boolean needsQuote =
        cell.indexOf(',') >= 0
            || cell.indexOf('"') >= 0
            || cell.indexOf('\n') >= 0
            || cell.indexOf('\r') >= 0;
    if (!needsQuote) {
      return cell;
    }
    return "\"" + cell.replace("\"", "\"\"") + "\"";
  }

  private byte[] toUtf8BomBytes(String content) {
    byte[] body = content.getBytes(StandardCharsets.UTF_8);
    byte[] result = new byte[UTF8_BOM.length + body.length];
    System.arraycopy(UTF8_BOM, 0, result, 0, UTF8_BOM.length);
    System.arraycopy(body, 0, result, UTF8_BOM.length, body.length);
    return result;
  }

  private String decodeStrictUtf8(byte[] bytes) {
    CharsetDecoder decoder =
        StandardCharsets.UTF_8
            .newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT);
    try {
      return decoder.decode(ByteBuffer.wrap(bytes)).toString();
    } catch (CharacterCodingException ex) {
      throw new IllegalArgumentException("CSVファイルの文字コードが不正です。UTF-8（BOMあり／なし）で保存して再アップロードしてください。");
    }
  }

  private record ParsedRecord(int startLineNumber, List<String> fields) {}

  private List<ParsedRecord> parseRfc4180(String text) {
    List<ParsedRecord> records = new ArrayList<>();
    List<String> currentFields = new ArrayList<>();
    StringBuilder field = new StringBuilder();
    boolean inQuotes = false;
    int lineNumber = 1;
    int recordStartLine = 1;
    int len = text.length();

    for (int i = 0; i < len; i++) {
      char c = text.charAt(i);
      if (inQuotes) {
        if (c == '"') {
          if (i + 1 < len && text.charAt(i + 1) == '"') {
            field.append('"');
            i++;
          } else {
            inQuotes = false;
          }
        } else {
          if (c == '\r') {
            field.append('\n');
            if (i + 1 < len && text.charAt(i + 1) == '\n') {
              i++;
            }
            lineNumber++;
          } else if (c == '\n') {
            field.append('\n');
            lineNumber++;
          } else {
            field.append(c);
          }
        }
      } else {
        if (c == '"' && field.isEmpty()) {
          inQuotes = true;
        } else if (c == ',') {
          currentFields.add(field.toString());
          field.setLength(0);
        } else if (c == '\r' || c == '\n') {
          if (c == '\r' && i + 1 < len && text.charAt(i + 1) == '\n') {
            i++;
          }
          currentFields.add(field.toString());
          field.setLength(0);
          records.add(new ParsedRecord(recordStartLine, currentFields));
          currentFields = new ArrayList<>();
          lineNumber++;
          recordStartLine = lineNumber;
        } else {
          field.append(c);
        }
      }
    }

    if (inQuotes) {
      throw new IllegalArgumentException(
          "行" + recordStartLine + ": ダブルクォートが閉じられていません。CSV形式を確認してください。");
    }
    if (!field.isEmpty() || !currentFields.isEmpty()) {
      currentFields.add(field.toString());
      records.add(new ParsedRecord(recordStartLine, currentFields));
    }
    return records;
  }

  private boolean isCompletelyBlankRow(List<String> fields) {
    for (String f : fields) {
      if (f != null && !f.isBlank()) {
        return false;
      }
    }
    return true;
  }

  private String trimOrEmpty(String value) {
    return value != null ? value.trim() : "";
  }

  private String resolveCanonicalColumn(String header) {
    String exact = HEADER_TO_CANONICAL.get(header);
    if (exact != null) {
      return exact;
    }
    return HEADER_TO_CANONICAL.get(header.toLowerCase(Locale.ROOT));
  }

  private static Map<String, String> buildHeaderMap() {
    Map<String, String> map = new LinkedHashMap<>();
    map.put("ID", "id");
    map.put("id", "id");
    map.put("issue_id", "id");

    map.put("プロジェクト", "project");
    map.put("project", "project");
    map.put("project_identifier", "project");

    map.put("トラッカー", "tracker");
    map.put("tracker", "tracker");
    map.put("tracker_name", "tracker");

    map.put("ステータス", "status");
    map.put("status", "status");
    map.put("status_name", "status");

    map.put("優先度", "priority");
    map.put("priority", "priority");
    map.put("priority_name", "priority");

    map.put("題名", "subject");
    map.put("subject", "subject");
    map.put("title", "subject");

    map.put("説明", "description");
    map.put("description", "description");

    map.put("担当者", "assignee");
    map.put("assignee", "assignee");
    map.put("assignee_username", "assignee");

    map.put("担当グループ", "assigneeGroup");
    map.put("assignee_group", "assigneeGroup");
    map.put("group", "assigneeGroup");

    map.put("対象バージョン", "version");
    map.put("version", "version");
    map.put("version_name", "version");

    map.put("親チケットID", "parentId");
    map.put("parent_id", "parentId");
    map.put("parent", "parentId");

    map.put("開始予定日", "startDate");
    map.put("start_date", "startDate");
    map.put("planned_start_date", "startDate");

    map.put("期日", "dueDate");
    map.put("due_date", "dueDate");

    map.put("開始日", "actualStartDate");
    map.put("actual_start_date", "actualStartDate");

    map.put("完了日", "actualEndDate");
    map.put("actual_end_date", "actualEndDate");
    map.put("completed_date", "actualEndDate");

    map.put("予定工数", "estimatedHours");
    map.put("estimated_hours", "estimatedHours");

    map.put("進捗率", "doneRatio");
    map.put("done_ratio", "doneRatio");

    map.put("作成者", "author");
    map.put("author", "author");
    map.put("author_username", "author");

    map.put("作成日時", "createdAt");
    map.put("created_at", "createdAt");

    map.put("更新日時", "updatedAt");
    map.put("updated_at", "updatedAt");
    return Map.copyOf(map);
  }
}
