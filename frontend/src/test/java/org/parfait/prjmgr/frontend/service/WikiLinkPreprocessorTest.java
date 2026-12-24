package org.parfait.prjmgr.frontend.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** {@link WikiLinkPreprocessor} のリンク変換・コード保護・XSS サニタイズ連携テスト。 */
class WikiLinkPreprocessorTest {

  private final WikiLinkPreprocessor preprocessor = new WikiLinkPreprocessor();
  private final MarkdownRenderer renderer = new MarkdownRenderer();

  @Test
  void resolvesExistingAndMissingWikiLinksOutsideCodeBlocks() {
    String markdown =
        """
        詳細は [[議事録]] と [[未作成 ページ]] を参照。
        インラインコード `[[無視される]]` は変換しない。

        ```text
        [[コードフェンス内も無視]]
        ```
        """;

    String processed = preprocessor.preprocess(markdown, 7L, Map.of("議事録", 42L));

    assertThat(processed).contains("[議事録](/projects/7/wiki/42)");
    assertThat(processed).contains("[未作成 ページ](/projects/7/wiki/new?title=");
    assertThat(processed).contains("`[[無視される]]`");
    assertThat(processed).contains("[[コードフェンス内も無視]]");
  }

  @Test
  void sanitizesDangerousTitleWhenRenderedWithMarkdownRenderer() {
    String markdown = "テスト [[<script>alert(1)</script>]]";
    String processed = preprocessor.preprocess(markdown, 3L, Map.of());
    String html = renderer.render(processed);

    assertThat(html).doesNotContain("<script");
    assertThat(html).contains("/projects/3/wiki/new?title=");
  }
}
