package org.parfait.prjmgr.backend.util;

import java.util.Locale;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.stereotype.Component;

/** Backend 共通のメッセージ解決ヘルパー。 */
@Component
public class MessageResolver {

  private static final MessageResolver DEFAULT_INSTANCE = createDefaultInstance();
  private static volatile MessageResolver activeInstance = DEFAULT_INSTANCE;

  private final MessageSource messageSource;

  /**
   * コンストラクタ。
   *
   * @param messageSource Spring 管理の {@link MessageSource}
   */
  @Autowired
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
   * Spring 管理のアクティブインスタンス（未初期化時は既定インスタンス）を用いて現在ロケールでメッセージを解決します。
   *
   * <p>既存単体テストが直接 {@code new} するサービスのコンストラクタ互換を維持しながら、本番実行時は Spring {@link MessageSource} と {@link
   * LocaleContextHolder}（{@code Accept-Language}）で日英切り替えます。
   *
   * @param key メッセージキー
   * @param args プレースホルダー引数
   * @return 解決されたメッセージ文字列（未定義キー時はキー自体）
   */
  public static String msg(String key, Object... args) {
    return activeInstance.get(key, args);
  }

  /**
   * {@link MessageSource} から {@link MessageResolver} を生成します。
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
   * 現在のリクエストロケール（{@code en} 以外は {@code ja} へ正規化）でメッセージを解決します。
   *
   * @param key メッセージキー
   * @param args プレースホルダー引数
   * @return 解決されたメッセージ文字列（未定義キー時はキー自体）
   */
  public String get(String key, Object... args) {
    return get(key, normalizeLocale(LocaleContextHolder.getLocale()), args);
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
