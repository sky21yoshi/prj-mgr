package org.parfait.prjmgr.frontend.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.Locale;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

/** Frontend のロケール解決（ログインユーザー設定優先＋未ログイン時 {@code ?lang=} 切替）設定。 */
@Configuration
public class WebI18nConfig implements WebMvcConfigurer {

  /** 未ログイン時の言語選択をセッションに保持する属性キー。 */
  public static final String GUEST_LOCALE_SESSION_KEY = "PRJ_MGR_GUEST_LOCALE";

  /**
   * ユーザー言語設定および未ログイン時セッション言語を考慮する {@link LocaleResolver} を登録します。
   *
   * @return 構成済みの {@link LocaleResolver}
   */
  @Bean
  public LocaleResolver localeResolver() {
    return new UserAwareLocaleResolver();
  }

  /**
   * {@code ?lang=ja} / {@code ?lang=en} パラメータでロケールを切り替えるインターセプタを登録します。
   *
   * @return {@link LocaleChangeInterceptor}
   */
  @Bean
  public LocaleChangeInterceptor localeChangeInterceptor() {
    LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
    interceptor.setParamName("lang");
    return interceptor;
  }

  @Override
  public void addInterceptors(@NonNull InterceptorRegistry registry) {
    registry.addInterceptor(localeChangeInterceptor());
  }

  /** ログインユーザーの {@code language} を優先し、未ログイン時はセッション属性を参照するリゾルバ。 */
  static class UserAwareLocaleResolver implements LocaleResolver {

    @Override
    @NonNull
    public Locale resolveLocale(@NonNull HttpServletRequest request) {
      HttpSession session = request.getSession(false);
      if (session != null) {
        Object userObj = session.getAttribute(SessionAuthHelper.SESSION_USER_KEY);
        if (userObj instanceof UserDto user && user.language() != null) {
          return normalizeLocale(user.language());
        }
        Object guestLang = session.getAttribute(GUEST_LOCALE_SESSION_KEY);
        if (guestLang instanceof String lang) {
          return normalizeLocale(lang);
        }
      }
      return Locale.JAPANESE;
    }

    @Override
    public void setLocale(
        @NonNull HttpServletRequest request,
        @Nullable HttpServletResponse response,
        @Nullable Locale locale) {
      String normalized =
          (locale != null && "en".equalsIgnoreCase(locale.getLanguage())) ? "en" : "ja";
      request.getSession(true).setAttribute(GUEST_LOCALE_SESSION_KEY, normalized);
    }

    private Locale normalizeLocale(String language) {
      if ("en".equalsIgnoreCase(language.trim())) {
        return Locale.ENGLISH;
      }
      return Locale.JAPANESE;
    }
  }
}
