package org.parfait.prjmgr.frontend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link SearchHighlightHelper} の単体テスト。 */
class SearchHighlightHelperTest {

  private final SearchHighlightHelper helper = new SearchHighlightHelper();

  @Test
  void highlightsMultipleTermsCaseInsensitively() {
    String html = helper.highlight("Spring Boot の Authentication 設計", List.of("boot", "AUTH"));
    assertThat(html)
        .isEqualTo(
            "Spring <mark class=\"search-highlight\">Boot</mark> の "
                + "<mark class=\"search-highlight\">Auth</mark>entication 設計");
  }

  @Test
  void escapesHtmlAndPreventsXssEvenWhenScriptTagIsMatched() {
    String html = helper.highlight("<script>alert('xss')</script> テスト", List.of("<script>", "テスト"));
    assertThat(html).doesNotContain("<script>");
    assertThat(html)
        .contains("<mark class=\"search-highlight\">&lt;script&gt;</mark>")
        .contains("<mark class=\"search-highlight\">テスト</mark>");
  }

  @Test
  void returnsEmptyForNullOrBlankInput() {
    assertThat(helper.highlight(null, List.of("a"))).isEmpty();
    assertThat(helper.highlight("", List.of("a"))).isEmpty();
  }
}
