package org.parfait.prjmgr.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.dto.WikiDiffLine;

/** {@link WikiDiffService} の行単位差分算出テスト。 */
class WikiDiffServiceTest {

  private final WikiDiffService service = new WikiDiffService();

  @Test
  void computesAddedRemovedAndEqualLines() {
    String from = "1行目\n2行目\n3行目";
    String to = "1行目\n2行目(修正)\n3行目\n4行目";

    List<WikiDiffLine> lines = service.computeLineDiff(from, to);

    assertThat(lines)
        .containsExactly(
            new WikiDiffLine(WikiDiffService.TYPE_EQUAL, 1, 1, "1行目"),
            new WikiDiffLine(WikiDiffService.TYPE_REMOVED, 2, null, "2行目"),
            new WikiDiffLine(WikiDiffService.TYPE_ADDED, null, 2, "2行目(修正)"),
            new WikiDiffLine(WikiDiffService.TYPE_EQUAL, 3, 3, "3行目"),
            new WikiDiffLine(WikiDiffService.TYPE_ADDED, null, 4, "4行目"));
  }

  @Test
  void normalizesCrlfAndHandlesEmptyTexts() {
    assertThat(service.computeLineDiff("", "")).isEmpty();
    assertThat(service.computeLineDiff(null, null)).isEmpty();

    List<WikiDiffLine> equal = service.computeLineDiff("a\r\nb", "a\nb");
    assertThat(equal)
        .allSatisfy(line -> assertThat(line.type()).isEqualTo(WikiDiffService.TYPE_EQUAL));

    List<WikiDiffLine> addedOnly = service.computeLineDiff("", "先頭行");
    assertThat(addedOnly)
        .containsExactly(new WikiDiffLine(WikiDiffService.TYPE_ADDED, null, 1, "先頭行"));

    List<WikiDiffLine> removedOnly = service.computeLineDiff("削除行", "");
    assertThat(removedOnly)
        .containsExactly(new WikiDiffLine(WikiDiffService.TYPE_REMOVED, 1, null, "削除行"));
  }
}
