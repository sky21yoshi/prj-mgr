package org.parfait.prjmgr.backend.service;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Git コミットメッセージからチケット番号参照（{@code #123}）およびクローズ用キーワード（{@code fixes #123}, {@code closes #123},
 * {@code resolves #123} 等）を抽出するパーサ。
 */
@Component
public class CommitMessageParser {

  /** 識別子や英数字の直後を除く {@code #正の整数} 参照パターン。 */
  private static final Pattern ISSUE_REF_PATTERN =
      Pattern.compile("(?<![A-Za-z0-9_])#([1-9][0-9]*)");

  /** クローズ用キーワード（大文字小文字非区別・コロン有無許容）＋ {@code #正の整数} パターン。 */
  private static final Pattern CLOSE_KEYWORD_PATTERN =
      Pattern.compile(
          "(?i)\\b(?:fix|fixes|fixed|close|closes|closed|resolve|resolves|resolved)\\s*:?\\s*#([1-9][0-9]*)");

  /**
   * コミットメッセージ解析結果。
   *
   * @param referencedIssueIds メッセージ内で参照されたすべてのチケット ID（出現順・重複排除）
   * @param closingIssueIds クローズ用キーワード付きで指定されたチケット ID（出現順・重複排除）
   */
  public record ParseResult(Set<Long> referencedIssueIds, Set<Long> closingIssueIds) {}

  /**
   * コミットメッセージを解析し、参照チケット ID 集合およびクローズ対象チケット ID 集合を返します。
   *
   * @param message コミットメッセージ
   * @return 解析結果
   */
  public ParseResult parse(String message) {
    if (message == null || message.isBlank()) {
      return new ParseResult(Set.of(), Set.of());
    }
    Set<Long> referenced = new LinkedHashSet<>();
    Matcher refMatcher = ISSUE_REF_PATTERN.matcher(message);
    while (refMatcher.find()) {
      Long id = parseLongSafely(refMatcher.group(1));
      if (id != null) {
        referenced.add(id);
      }
    }

    Set<Long> closing = new LinkedHashSet<>();
    Matcher closeMatcher = CLOSE_KEYWORD_PATTERN.matcher(message);
    while (closeMatcher.find()) {
      Long id = parseLongSafely(closeMatcher.group(1));
      if (id != null) {
        closing.add(id);
        referenced.add(id);
      }
    }

    return new ParseResult(
        Collections.unmodifiableSet(referenced), Collections.unmodifiableSet(closing));
  }

  private Long parseLongSafely(String digits) {
    try {
      long value = Long.parseLong(digits);
      return value > 0 ? value : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
