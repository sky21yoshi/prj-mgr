package org.parfait.prjmgr.frontend.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** {@link MarkdownRenderer} の GFM 変換・サニタイズ・画像制限・リンク保護の単体テスト。 */
class MarkdownRendererTest {

  private MarkdownRenderer renderer;

  @BeforeEach
  void setUp() {
    renderer = new MarkdownRenderer();
  }

  @Test
  void returnsEmptyStringForNullOrBlankInput() {
    assertThat(renderer.render(null)).isEmpty();
    assertThat(renderer.render("")).isEmpty();
    assertThat(renderer.render("   \n\t  ")).isEmpty();
  }

  @Test
  void rendersGfmSyntaxCorrectly() {
    String markdown =
        """
        # 見出し1
        ## 見出し2

        **太字** と *斜体* と ~~取り消し線~~ と `inlineCode()`

        - 箇条書き1
        - 箇条書き2

        1. 番号1
        2. 番号2

        - [ ] 未完了タスク
        - [x] 完了タスク

        > 引用テキスト

        ```java
        System.out.println("hello");
        ```

        | 列A | 列B |
        | --- | --- |
        | 値1 | 値2 |

        ---
        """;

    String html = renderer.render(markdown);

    assertThat(html)
        .contains("<h1>見出し1</h1>")
        .contains("<h2>見出し2</h2>")
        .contains("<strong>太字</strong>")
        .contains("<em>斜体</em>")
        .contains("<del>取り消し線</del>")
        .contains("<code>inlineCode()</code>")
        .contains("<ul>")
        .contains("<ol>")
        .contains("type=\"checkbox\"")
        .contains("disabled")
        .contains("<blockquote>")
        .contains("<pre><code class=\"language-java\">")
        .contains("<table>")
        .contains("<th>列A</th>")
        .contains("<td>値1</td>")
        .contains("<hr>");
  }

  @Test
  void preservesSingleLineBreakForPlainTextCompatibility() {
    String html = renderer.render("1行目\n2行目");
    assertThat(html).contains("1行目<br>");
    assertThat(html).contains("2行目");
  }

  @Test
  void allowsSafeHtmlTagsAndStripsDangerousElementsAndAttributes() {
    String input =
        """
        <details open><summary>詳細</summary>本文<br>改行</details>
        <script>alert('xss')</script>
        <iframe src="https://evil.example"></iframe>
        <p onclick="alert(1)" style="color:red">安全テキスト</p>
        <input type="text" value="ng">
        """;

    String html = renderer.render(input);

    assertThat(html)
        .contains("<details open>")
        .contains("<summary>詳細</summary>")
        .contains("<br>")
        .contains("安全テキスト")
        .doesNotContain("<script")
        .doesNotContain("alert(")
        .doesNotContain("<iframe")
        .doesNotContain("onclick")
        .doesNotContain("style=")
        .doesNotContain("type=\"text\"");
  }

  @Test
  void enforcesNewTabAndNoopenerOnSafeLinksAndNeutralizesDangerousSchemes() {
    String input =
        """
        [外部](https://example.com/docs)
        [相対](/issues/12)
        [危険1](javascript:alert(1))
        [危険2](data:text/html,<script>alert(1)</script>)
        """;

    String html = renderer.render(input);

    assertThat(html)
        .contains("href=\"https://example.com/docs\" target=\"_blank\" rel=\"noopener noreferrer\"")
        .contains("href=\"/issues/12\" target=\"_blank\" rel=\"noopener noreferrer\"")
        .doesNotContain("javascript:")
        .doesNotContain("data:text/html");
  }

  @Test
  void allowsOnlySameSiteRelativeImagesAndRemovesExternalOrDangerousImages() {
    String input =
        """
        ![内部画像1](/images/sample.png)
        ![内部画像2](assets/diagram.png)
        ![外部HTTPS](https://evil.example/track.png)
        ![外部HTTP](http://evil.example/track.png)
        ![プロトコル相対](//evil.example/track.png)
        ![データURI](data:image/png;base64,iVBORw0KGgo=)
        <img src="data:image/svg+xml;base64,PHN2Zz4=">
        <img src="/images/raw.png" onerror="alert(1)">
        """;

    String html = renderer.render(input);

    assertThat(html)
        .contains("src=\"/images/sample.png\"")
        .contains("src=\"assets/diagram.png\"")
        .contains("src=\"/images/raw.png\"")
        .contains("loading=\"lazy\"")
        .doesNotContain("https://evil.example")
        .doesNotContain("http://evil.example")
        .doesNotContain("//evil.example")
        .doesNotContain("data:image")
        .doesNotContain("onerror");
  }
}
