package org.parfait.prjmgr.frontend.web;

import java.util.Locale;
import java.util.Map;
import org.springframework.context.MessageSource;

/**
 * 工数作業分類の DB 保存値（不変の日本語文字列）を現在ロケールの表示ラベルへ変換するヘルパー。
 *
 * <p>未知の自由入力値が指定された場合は元の値をそのまま返却します。
 */
public class ActivityLabelHelper {

  private static final Map<String, String> ACTIVITY_KEY_MAP =
      Map.of(
          "開発", "timeEntry.activity.dev",
          "設計", "timeEntry.activity.design",
          "調査", "timeEntry.activity.research",
          "レビュー", "timeEntry.activity.review",
          "テスト", "timeEntry.activity.test");

  private static final ActivityLabelHelper DEFAULT_INSTANCE =
      new ActivityLabelHelper(MessageResolver.defaultInstance());

  private final MessageResolver messages;

  /**
   * コンストラクタ。
   *
   * @param messages メッセージ解決ヘルパー
   */
  public ActivityLabelHelper(MessageResolver messages) {
    this.messages = messages;
  }

  /**
   * 既定インスタンス（非 Spring DI 環境・静的サービス向け）を返します。
   *
   * @return 既定の {@link ActivityLabelHelper}
   */
  public static ActivityLabelHelper defaultInstance() {
    return DEFAULT_INSTANCE;
  }

  /**
   * 現在のリクエストロケールを用いて DB 保存値を表示ラベルへ変換します。
   *
   * @param dbValue DB に保存された作業分類文字列
   * @return 表示用ラベル（未定義値は {@code dbValue} そのまま）
   */
  public static String labelOf(String dbValue) {
    if (dbValue == null || dbValue.isBlank()) {
      return "";
    }
    String key = ACTIVITY_KEY_MAP.get(dbValue.trim());
    if (key == null) {
      return dbValue;
    }
    return MessageResolver.msg(key);
  }

  /**
   * 標準 {@link MessageSource} から {@link ActivityLabelHelper} を生成します。
   *
   * @param messageSource メッセージソース
   * @return 生成した {@link ActivityLabelHelper}
   */
  public static ActivityLabelHelper of(MessageSource messageSource) {
    return new ActivityLabelHelper(MessageResolver.of(messageSource));
  }

  /**
   * DB 保存値を現在ロケールの表示ラベルへ変換します。
   *
   * @param dbValue DB に保存された作業分類文字列
   * @return 表示用ラベル（未定義値は {@code dbValue} そのまま）
   */
  public String label(String dbValue) {
    return label(dbValue, MessageResolver.currentRequestLocale());
  }

  /**
   * DB 保存値を指定ロケールの表示ラベルへ変換します。
   *
   * @param dbValue DB に保存された作業分類文字列
   * @param locale 対象ロケール
   * @return 表示用ラベル（未定義値は {@code dbValue} そのまま）
   */
  public String label(String dbValue, Locale locale) {
    if (dbValue == null || dbValue.isBlank()) {
      return "";
    }
    String key = ACTIVITY_KEY_MAP.get(dbValue.trim());
    if (key == null) {
      return dbValue;
    }
    return messages.get(key, locale);
  }
}
