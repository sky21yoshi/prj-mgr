package org.parfait.prjmgr.backend.service;

import java.util.Locale;

/** JPA Criteria / JPQL の LIKE 検索向けワイルドカードエスケープ共通ユーティリティ。 */
final class LikePatternUtils {

  /** LIKE 句で使用する共通エスケープ文字。 */
  static final char ESCAPE_CHAR = '\\';

  private LikePatternUtils() {}

  /**
   * LIKE ワイルドカード文字（{@code \}・{@code %}・{@code _}）をエスケープします。
   *
   * @param raw 入力文字列
   * @return エスケープ済み文字列
   */
  static String escapeLike(String raw) {
    if (raw == null) {
      return "";
    }
    return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  /**
   * 入力キーワードを小文字化・LIKE エスケープした部分一致パターン（{@code %...%}）へ変換します。
   *
   * @param keyword 検索キーワード
   * @return {@code %escaped%} 形式のパターン文字列
   */
  static String toContainsPattern(String keyword) {
    return "%" + escapeLike(keyword.trim().toLowerCase(Locale.ROOT)) + "%";
  }
}
