package org.parfait.prjmgr.frontend.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Wiki 本文中の {@code [[ページタイトル]]} 記法を標準マークダウンリンクへ変換するプリプロセッサ。
 *
 * <p>フェンスコードブロック（```` ``` ````）およびインラインコード（{@code `...`}）内は変換せず保持します。 変換後のマークダウンを既存の {@link
 * MarkdownRenderer} へ渡すことで XSS サニタイズを一貫適用します。
 */
@Service
public class WikiLinkPreprocessor {

  private static final Pattern WIKI_LINK_PATTERN = Pattern.compile("\\[\\[([^\\[\\]\\r\\n]+)]]");

  /**
   * マークダウン原文内の {@code [[ページタイトル]]} をプロジェクト内 Wiki リンクへ変換します。
   *
   * @param markdown マークダウン原文
   * @param projectId 所属プロジェクト ID
   * @param titleToId 同一プロジェクト内のページタイトル → ID マップ
   * @return 変換後マークダウン文字列
   */
  public String preprocess(String markdown, Long projectId, Map<String, Long> titleToId) {
    if (markdown == null || markdown.isEmpty()) {
      return "";
    }
    Map<String, Long> lookup = titleToId != null ? titleToId : Map.of();
    String[] lines = markdown.replace("\r\n", "\n").replace("\r", "\n").split("\n", -1);
    StringBuilder out = new StringBuilder(markdown.length());
    boolean inFence = false;
    String fenceMarker = null;

    for (int i = 0; i < lines.length; i++) {
      if (i > 0) {
        out.append('\n');
      }
      String line = lines[i];
      String stripped = line.stripLeading();
      if (!inFence) {
        if (stripped.startsWith("```")) {
          inFence = true;
          fenceMarker = "```";
          out.append(line);
          continue;
        }
        if (stripped.startsWith("~~~")) {
          inFence = true;
          fenceMarker = "~~~";
          out.append(line);
          continue;
        }
        out.append(replaceOutsideInlineCode(line, projectId, lookup));
      } else {
        out.append(line);
        if (fenceMarker != null && stripped.startsWith(fenceMarker)) {
          inFence = false;
          fenceMarker = null;
        }
      }
    }
    return out.toString();
  }

  private String replaceOutsideInlineCode(
      String line, Long projectId, Map<String, Long> titleToId) {
    if (!line.contains("[[")) {
      return line;
    }
    StringBuilder result = new StringBuilder(line.length());
    int pos = 0;
    int len = line.length();
    while (pos < len) {
      int tick = line.indexOf('`', pos);
      if (tick == -1) {
        result.append(replaceWikiLinks(line.substring(pos), projectId, titleToId));
        break;
      }
      if (tick > pos) {
        result.append(replaceWikiLinks(line.substring(pos, tick), projectId, titleToId));
      }
      int tickEnd = tick;
      while (tickEnd < len && line.charAt(tickEnd) == '`') {
        tickEnd++;
      }
      int ticksLen = tickEnd - tick;
      String delim = line.substring(tick, tickEnd);
      int close = line.indexOf(delim, tickEnd);
      if (close == -1) {
        // 閉じバッククォートが無い場合は残りをそのまま出力
        result.append(line.substring(tick));
        break;
      }
      result.append(line, tick, close + ticksLen);
      pos = close + ticksLen;
    }
    return result.toString();
  }

  private String replaceWikiLinks(String segment, Long projectId, Map<String, Long> titleToId) {
    Matcher matcher = WIKI_LINK_PATTERN.matcher(segment);
    StringBuilder sb = new StringBuilder(segment.length());
    while (matcher.find()) {
      String rawTitle = matcher.group(1).trim();
      if (rawTitle.isEmpty()) {
        matcher.appendReplacement(sb, Matcher.quoteReplacement(matcher.group(0)));
        continue;
      }
      Long targetId = titleToId.get(rawTitle);
      String url;
      if (targetId != null) {
        url = "/projects/" + projectId + "/wiki/" + targetId;
      } else {
        String encoded = URLEncoder.encode(rawTitle, StandardCharsets.UTF_8);
        url = "/projects/" + projectId + "/wiki/new?title=" + encoded;
      }
      String label = escapeLinkLabel(rawTitle);
      matcher.appendReplacement(sb, Matcher.quoteReplacement("[" + label + "](" + url + ")"));
    }
    matcher.appendTail(sb);
    return sb.toString();
  }

  private String escapeLinkLabel(String text) {
    return text.replace("[", "\\[").replace("]", "\\]");
  }
}
