package org.parfait.prjmgr.frontend.web;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.web.context.request.RequestContextHolder;

/** Frontend 共通のメッセージ解決ヘルパー（標準 {@link MessageSource} ベース）。 */
public class MessageResolver {

  private static final MessageResolver DEFAULT_INSTANCE = createDefaultInstance();
  private static volatile MessageResolver activeInstance = DEFAULT_INSTANCE;

  private final MessageSource messageSource;

  /**
   * コンストラクタ。
   *
   * @param messageSource Spring 管理の {@link MessageSource}
   */
  public MessageResolver(MessageSource messageSource) {
    this(messageSource, true);
  }

  private MessageResolver(MessageSource messageSource, boolean registerAsActive) {
    this.messageSource = messageSource;
    if (registerAsActive) {
      setActiveInstance(this);
    }
  }

  private static void setActiveInstance(MessageResolver instance) {
    activeInstance = instance;
  }

  /**
   * アクティブインスタンス（未初期化時は既定インスタンス）を用いて現在のリクエストロケールでメッセージを解決します。
   *
   * @param key メッセージキー
   * @param args プレースホルダー引数
   * @return 解決されたメッセージ文字列（未定義キー時はキー自体）
   */
  public static String msg(String key, Object... args) {
    return activeInstance.get(key, args);
  }

  /**
   * 指定された言語コード（{@code ja} / {@code en}）でメッセージを解決します。
   *
   * <p>ログイン直後やプロフィール言語変更直後のように、セッション上のユーザー言語が更新された直後のフラッシュメッセージ解決に使用します。
   *
   * @param language 言語コード（{@code null}・未対応値は {@link Locale#JAPANESE}）
   * @param key メッセージキー
   * @param args プレースホルダー引数
   * @return 解決されたメッセージ文字列（未定義キー時はキー自体）
   */
  public static String msgForLanguage(String language, String key, Object... args) {
    return activeInstance.get(key, localeForLanguage(language), args);
  }

  /**
   * 言語コード文字列を対応ロケール（{@code ja} / {@code en}）へ変換します。
   *
   * @param language 言語コード
   * @return 正規化されたロケール
   */
  public static Locale localeForLanguage(String language) {
    if (language != null && "en".equalsIgnoreCase(language.trim())) {
      return Locale.ENGLISH;
    }
    return Locale.JAPANESE;
  }

  /**
   * 標準 {@link MessageSource} から {@link MessageResolver} を生成します。
   *
   * @param messageSource メッセージソース
   * @return 生成した {@link MessageResolver}
   */
  public static MessageResolver of(MessageSource messageSource) {
    return messageSource != null ? new MessageResolver(messageSource, false) : DEFAULT_INSTANCE;
  }

  /**
   * 単体テスト等の非 Spring DI 環境向け既定インスタンスを返します。
   *
   * @return クラスパス上の {@code messages*.properties} を UTF-8 で読み込む既定インスタンス
   */
  public static MessageResolver defaultInstance() {
    return DEFAULT_INSTANCE;
  }

  /**
   * 現在のリクエストロケール（HTTP リクエスト外・{@code en} 以外は {@code ja}）でメッセージを解決します。
   *
   * @param key メッセージキー
   * @param args プレースホルダー引数
   * @return 解決されたメッセージ文字列（未定義キー時はキー自体）
   */
  public String get(String key, Object... args) {
    return get(key, currentRequestLocale(), args);
  }

  /**
   * 指定ロケールでメッセージを解決します。未定義キーや例外時はキー文字列をそのまま返却します。
   *
   * @param key メッセージキー
   * @param locale 対象ロケール
   * @param args プレースホルダー引数
   * @return 解決されたメッセージ文字列
   */
  public String get(String key, Locale locale, Object... args) {
    if (key == null) {
      return "";
    }
    Locale target = normalizeLocale(locale);
    try {
      return messageSource.getMessage(key, args, key, target);
    } catch (NoSuchMessageException ex) {
      return key;
    }
  }

  /**
   * HTTP リクエストコンテキスト上の現在ロケールを {@code ja} / {@code en} へ正規化して返します。
   *
   * <p>リクエスト外スレッドや未設定時は OS 既定ロケールに依存せず {@link Locale#JAPANESE} を返します。
   *
   * @return 正規化されたロケール
   */
  public static Locale currentRequestLocale() {
    if (RequestContextHolder.getRequestAttributes() == null) {
      return Locale.JAPANESE;
    }
    return normalizeLocale(LocaleContextHolder.getLocale());
  }

  /** サポート対象ロケール（{@code ja} / {@code en}）へ正規化します。 */
  public static Locale normalizeLocale(Locale locale) {
    if (locale != null && "en".equalsIgnoreCase(locale.getLanguage())) {
      return Locale.ENGLISH;
    }
    return Locale.JAPANESE;
  }

  private static MessageResolver createDefaultInstance() {
    ResourceBundleMessageSource source = new ResourceBundleMessageSource();
    source.setBasename("messages");
    source.setDefaultEncoding("UTF-8");
    source.setFallbackToSystemLocale(false);
    source.setUseCodeAsDefaultMessage(true);
    return new MessageResolver(source);
  }
}
