package org.parfait.prjmgr.frontend.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** 検索結果のタイトルやスニペットに対して、HTML エスケープを先に行った上で検索語を {@code <mark>} で安全に強調表示するヘルパー。 */
@Component
public class SearchHighlightHelper {

  /**
   * プレーンテキストを HTML エスケープしたうえで、指定キーワードに一致する箇所を {@code <mark class="search-highlight">} で囲みます。
   *
   * @param text 対象プレーンテキスト
   * @param terms 強調表示するキーワード一覧
   * @return 安全にエスケープ・強調表示された HTML 文字列
   */
  public String highlight(String text, List<String> terms) {
    if (text == null || text.isEmpty()) {
      return "";
    }
    if (terms == null || terms.isEmpty()) {
      return HtmlUtils.htmlEscape(text);
    }

    // 長い語を優先してマッチさせ、重なりによる部分一致崩れを防ぐ
    List<String> validTerms = new ArrayList<>();
    for (String t : terms) {
      if (t != null && !t.isBlank()) {
        validTerms.add(t.trim());
      }
    }
    if (validTerms.isEmpty()) {
      return HtmlUtils.htmlEscape(text);
    }
    validTerms.sort(Comparator.comparingInt(String::length).reversed());

    StringBuilder regexBuilder = new StringBuilder();
    for (int i = 0; i < validTerms.size(); i++) {
      if (i > 0) {
        regexBuilder.append('|');
      }
      regexBuilder.append(Pattern.quote(validTerms.get(i)));
    }

    Pattern pattern =
        Pattern.compile(regexBuilder.toString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    Matcher matcher = pattern.matcher(text);

    StringBuilder result = new StringBuilder();
    int lastEnd = 0;
    while (matcher.find()) {
      if (matcher.start() > lastEnd) {
        result.append(HtmlUtils.htmlEscape(text.substring(lastEnd, matcher.start())));
      }
      result.append("<mark class=\"search-highlight\">");
      result.append(HtmlUtils.htmlEscape(matcher.group()));
      result.append("</mark>");
      lastEnd = matcher.end();
    }
    if (lastEnd < text.length()) {
      result.append(HtmlUtils.htmlEscape(text.substring(lastEnd)));
    }
    return result.toString();
  }
}
