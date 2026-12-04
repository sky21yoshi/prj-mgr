package org.parfait.prjmgr.frontend.service;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.commonmark.Extension;
import org.commonmark.ext.autolink.AutolinkExtension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Service;

/**
 * GitHub Flavored Markdown（GFM）相当のテキストを安全な HTML へ変換・サニタイズする共通サービス。
 *
 * <p>詳細画面のサーバーサイド描画と入力画面のプレビュー API の双方から本サービスを呼び出すことで、 変換規則およびセキュリティ規則の完全な一貫性を保証します。
 */
@Service
public class MarkdownRenderer {

  private static final Pattern SAFE_CODE_CLASS_PATTERN =
      Pattern.compile("^language-[a-zA-Z0-9_-]+$");

  private final Parser parser;
  private final HtmlRenderer htmlRenderer;
  private final Safelist safelist;

  /** コンストラクタ。GFM 拡張付きパーサー・レンダラーおよび許可リスト型サニタイザーを初期化します。 */
  public MarkdownRenderer() {
    List<Extension> extensions =
        List.of(
            TablesExtension.create(),
            StrikethroughExtension.create(),
            TaskListItemsExtension.create(),
            AutolinkExtension.create());
    this.parser = Parser.builder().extensions(extensions).build();
    // 日本語文章および既存プレーンテキストの単一改行を保持するため softbreak を <br /> とする
    this.htmlRenderer = HtmlRenderer.builder().extensions(extensions).softbreak("<br />\n").build();
    this.safelist = buildSafelist();
  }

  /**
   * マークダウン原文を安全な HTML 文字列へ変換します。
   *
   * @param markdown マークダウン原文（null または空白のみの場合は空文字を返却）
   * @return 許可リストでサニタイズ済みの HTML 文字列
   */
  public String render(String markdown) {
    if (markdown == null || markdown.isBlank()) {
      return "";
    }
    Node documentNode = parser.parse(markdown);
    String rawHtml = htmlRenderer.render(documentNode);
    Document.OutputSettings outputSettings = new Document.OutputSettings().prettyPrint(false);
    String cleaned = Jsoup.clean(rawHtml, "", safelist, outputSettings);

    Document parsed = Jsoup.parseBodyFragment(cleaned);
    parsed.outputSettings(outputSettings);
    sanitizeLinks(parsed);
    sanitizeImages(parsed);
    sanitizeInputs(parsed);
    sanitizeCodeClasses(parsed);
    return parsed.body().html();
  }

  private static Safelist buildSafelist() {
    return Safelist.none()
        .addTags(
            "h1",
            "h2",
            "h3",
            "h4",
            "h5",
            "h6",
            "p",
            "br",
            "hr",
            "strong",
            "b",
            "em",
            "i",
            "del",
            "s",
            "code",
            "pre",
            "blockquote",
            "ul",
            "ol",
            "li",
            "table",
            "thead",
            "tbody",
            "tr",
            "th",
            "td",
            "a",
            "img",
            "input",
            "details",
            "summary")
        .addAttributes("a", "href", "title")
        .addAttributes("img", "src", "alt", "title")
        .addAttributes("th", "align")
        .addAttributes("td", "align")
        .addAttributes("code", "class")
        .addAttributes("input", "type", "checked", "disabled")
        .addAttributes("details", "open")
        .addAttributes("ol", "start");
  }

  private static void sanitizeLinks(Document doc) {
    for (Element anchor : doc.select("a")) {
      String href = anchor.attr("href");
      if (isSafeLinkUrl(href)) {
        anchor.attr("href", href.trim());
        anchor.attr("target", "_blank");
        anchor.attr("rel", "noopener noreferrer");
      } else {
        anchor.removeAttr("href");
        anchor.removeAttr("target");
        anchor.removeAttr("rel");
      }
    }
  }

  private static void sanitizeImages(Document doc) {
    for (Element img : doc.select("img")) {
      String src = img.attr("src");
      if (isSameSiteRelativeUrl(src)) {
        img.attr("src", src.trim());
        img.attr("loading", "lazy");
      } else {
        // 外部ドメイン画像および危険スキームの画像は埋め込み表示を禁止する
        img.remove();
      }
    }
  }

  private static void sanitizeInputs(Document doc) {
    for (Element input : doc.select("input")) {
      if ("checkbox".equalsIgnoreCase(input.attr("type"))) {
        input.attr("type", "checkbox");
        // タスクリストは閲覧専用として常に無効化する
        input.attr("disabled", "");
      } else {
        input.remove();
      }
    }
  }

  private static void sanitizeCodeClasses(Document doc) {
    for (Element code : doc.select("code[class]")) {
      String className = code.attr("class").trim();
      if (!SAFE_CODE_CLASS_PATTERN.matcher(className).matches()) {
        code.removeAttr("class");
      }
    }
  }

  private static boolean isSafeLinkUrl(String url) {
    if (url == null) {
      return false;
    }
    String trimmed = url.trim();
    if (trimmed.isEmpty() || containsControlChar(trimmed)) {
      return false;
    }
    String lower = trimmed.toLowerCase(Locale.ROOT);
    if (lower.startsWith("http://")
        || lower.startsWith("https://")
        || lower.startsWith("mailto:")) {
      return true;
    }
    if (trimmed.startsWith("#")) {
      return true;
    }
    return isSameSiteRelativeUrl(trimmed);
  }

  private static boolean isSameSiteRelativeUrl(String url) {
    if (url == null) {
      return false;
    }
    String trimmed = url.trim();
    if (trimmed.isEmpty() || containsControlChar(trimmed)) {
      return false;
    }
    // プロトコル相対 URL（//example.com/...）やバックスラッシュを拒否する
    if (trimmed.startsWith("//") || trimmed.indexOf('\\') >= 0) {
      return false;
    }
    // スキーム指定（http:, https:, data:, javascript: 等）をすべて拒否する
    int colonIndex = trimmed.indexOf(':');
    int slashIndex = trimmed.indexOf('/');
    int queryIndex = trimmed.indexOf('?');
    int hashIndex = trimmed.indexOf('#');
    if (colonIndex >= 0) {
      int firstDelimiter = minPositive(slashIndex, minPositive(queryIndex, hashIndex));
      if (firstDelimiter < 0 || colonIndex < firstDelimiter) {
        return false;
      }
    }
    return true;
  }

  private static int minPositive(int a, int b) {
    if (a < 0) {
      return b;
    }
    if (b < 0) {
      return a;
    }
    return Math.min(a, b);
  }

  private static boolean containsControlChar(String value) {
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      if (ch <= 0x1F || ch == 0x7F) {
        return true;
      }
    }
    return false;
  }
}
