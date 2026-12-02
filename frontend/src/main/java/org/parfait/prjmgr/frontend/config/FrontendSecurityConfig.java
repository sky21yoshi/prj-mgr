package org.parfait.prjmgr.frontend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** フロントエンドの CSRF 保護および HTTP セキュリティヘッダを設定するコンフィギュレーション。 */
@Configuration
@EnableWebSecurity
public class FrontendSecurityConfig {

  /**
   * セッションベースの CSRF トークン保護を有効化し、認証判定は既存のセッション管理へ委譲します。
   *
   * @param http HttpSecurity
   * @return 構成済みの SecurityFilterChain
   * @throws Exception 設定エラー時
   */
  @Bean
  public SecurityFilterChain frontendSecurityFilterChain(HttpSecurity http) throws Exception {
    // Spring Security は CSRF 保護とセキュリティヘッダ付与にのみ利用し、
    // 画面ごとの認証チェックは HttpSession と SessionAuthHelper による独自管理に委譲する
    http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
        .formLogin(form -> form.disable())
        .httpBasic(basic -> basic.disable())
        .logout(logout -> logout.disable());
    return http.build();
  }
}
