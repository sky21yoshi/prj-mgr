package org.parfait.prjmgr.frontend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueExportRowDto;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec.ParsedCsvResult;

/** {@link IssueCsvCodec} の RFC 4180・UTF-8 BOM・数式無害化／復元・日英ヘッダー両対応の単体テスト。 */
class IssueCsvCodecTest {

  private final IssueCsvCodec codec = new IssueCsvCodec();

  @Test
  void encodeExportOutputsUtf8BomJapaneseHeadersEscapesAndFormulaSanitization() {
    IssueExportRowDto row =
        new IssueExportRowDto(
            10L,
            "demo-project",
            "デモPJ",
            "Feature",
            "進行中",
            "高",
            "=SUM(A1:A2), \"引用\"",
            "1行目\n+2行目",
            "yamada",
            "開発チーム",
            "v1.0",
            5L,
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 15),
            LocalDate.of(2026, 12, 2),
            LocalDate.of(2026, 12, 14),
            new BigDecimal("4.50"),
            (short) 50,
            "admin",
            OffsetDateTime.of(2026, 12, 1, 9, 0, 0, 0, ZoneOffset.ofHours(9)),
            OffsetDateTime.of(2026, 12, 2, 10, 0, 0, 0, ZoneOffset.ofHours(9)));

    byte[] bytes = codec.encodeExport(List.of(row));

    // UTF-8 BOM が先頭に付与されていること
    assertThat(bytes[0]).isEqualTo((byte) 0xEF);
    assertThat(bytes[1]).isEqualTo((byte) 0xBB);
    assertThat(bytes[2]).isEqualTo((byte) 0xBF);

    String csvText = new String(bytes, 3, bytes.length - 3, StandardCharsets.UTF_8);
    assertThat(csvText)
        .startsWith(
            "ID,プロジェクト,トラッカー,ステータス,優先度,題名,説明,担当者,担当グループ,対象バージョン,親チケットID,開始予定日,期日,開始日,完了日,予定工数,進捗率,作成者,作成日時,更新日時\r\n");
    // 先頭 = のテキストセルが '= に無害化され、カンマとダブルクォートが RFC 4180 エスケープされていること
    assertThat(csvText).contains("\"'=SUM(A1:A2), \"\"引用\"\"\"");
    // 改行を含む説明文がダブルクォート囲みされていること
    assertThat(csvText).contains("\"1行目\n+2行目\"");

    // そのまま再インポート（ラウンドトリップ）した際に '= が元の = へ復元されること
    ParsedCsvResult parsed = codec.parseImport(bytes);
    assertThat(parsed.rows()).hasSize(1);
    assertThat(parsed.rows().get(0).subject()).isEqualTo("=SUM(A1:A2), \"引用\"");
    assertThat(parsed.rows().get(0).description()).isEqualTo("1行目\n+2行目");
    assertThat(parsed.rows().get(0).startDate()).isEqualTo("2026-12-01");
    assertThat(parsed.rows().get(0).dueDate()).isEqualTo("2026-12-15");
    assertThat(parsed.rows().get(0).actualStartDate()).isEqualTo("2026-12-02");
    assertThat(parsed.rows().get(0).actualEndDate()).isEqualTo("2026-12-14");
    assertThat(parsed.rows().get(0).estimatedHours()).isEqualTo("4.5");
  }

  @Test
  void parseImportSupportsEnglishHeadersWithoutBomAndRestoresFormulaPrefixes() {
    String csv =
        "id,project,tracker,status,priority,subject,description,done_ratio\n"
            + ",demo-project,Issue,新規,通常,'@mention,\"'=formula\nline2\",25\n";

    ParsedCsvResult parsed = codec.parseImport(csv.getBytes(StandardCharsets.UTF_8));
    assertThat(parsed.presentColumns())
        .containsExactlyInAnyOrder(
            "id",
            "project",
            "tracker",
            "status",
            "priority",
            "subject",
            "description",
            "doneRatio");
    assertThat(parsed.rows()).hasSize(1);
    assertThat(parsed.rows().get(0).rowNumber()).isEqualTo(2);
    assertThat(parsed.rows().get(0).subject()).isEqualTo("@mention");
    assertThat(parsed.rows().get(0).description()).isEqualTo("=formula\nline2");
    assertThat(parsed.rows().get(0).doneRatio()).isEqualTo("25");
  }

  @Test
  void parseImportRejectsEmptyHeaderOnlyAndOverRowLimit() {
    assertThatThrownBy(() -> codec.parseImport(new byte[0]))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("空");

    assertThatThrownBy(
            () -> codec.parseImport("プロジェクト,トラッカー,題名\n".getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("ヘッダー行のみ");

    StringBuilder overLimit = new StringBuilder("プロジェクト,トラッカー,題名\n");
    for (int i = 0; i < 501; i++) {
      overLimit.append("demo,Feature,題名").append(i).append('\n');
    }
    assertThatThrownBy(
            () -> codec.parseImport(overLimit.toString().getBytes(StandardCharsets.UTF_8)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("500行");
  }

  @Test
  void encodeTemplateProducesParseableUtf8BomCsv() {
    byte[] template = codec.encodeTemplate("my-proj");
    assertThat(template[0]).isEqualTo((byte) 0xEF);
    ParsedCsvResult parsed = codec.parseImport(template);
    assertThat(parsed.rows()).hasSize(1);
    assertThat(parsed.rows().get(0).projectIdentifier()).isEqualTo("my-proj");
  }
}
