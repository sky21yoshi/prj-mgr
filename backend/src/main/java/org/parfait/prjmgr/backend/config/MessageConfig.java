package org.parfait.prjmgr.backend.config;

import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

/** Backend の国際化（i18n）ロケール解決および Bean Validation メッセージ統合設定。 */
@Configuration
public class MessageConfig {

  /**
   * {@code Accept-Language} ヘッダーからロケールを解決する {@link LocaleResolver} を登録します。
   *
   * <p>既定ロケールは日本語（{@code ja}）、サポート対象は日本語（{@code ja}）および英語（{@code en}）とします。
   *
   * @return 構成済みの {@link AcceptHeaderLocaleResolver}
   */
  @Bean
  public LocaleResolver localeResolver() {
    AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
    resolver.setDefaultLocale(Locale.JAPANESE);
    resolver.setSupportedLocales(List.of(Locale.JAPANESE, Locale.ENGLISH));
    return resolver;
  }

  /**
   * Jakarta Bean Validation のメッセージ解決先を Spring の {@link MessageSource} へ統合します。
   *
   * @param messageSource アプリケーションのメッセージソース
   * @return 統合済みの {@link LocalValidatorFactoryBean}
   */
  @Bean
  public LocalValidatorFactoryBean getValidator(MessageSource messageSource) {
    LocalValidatorFactoryBean bean = new LocalValidatorFactoryBean();
    bean.setValidationMessageSource(messageSource);
    return bean;
  }
}
