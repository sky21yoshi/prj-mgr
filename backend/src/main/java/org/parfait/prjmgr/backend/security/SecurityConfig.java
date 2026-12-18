package org.parfait.prjmgr.backend.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/** Spring Security の認証・認可設定。 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

  private final JwtAuthenticationFilter jwtAuthenticationFilter;

  /**
   * JWT 認証フィルタを受け取ってセキュリティ設定を生成します。
   *
   * @param jwtAuthenticationFilter JWT 認証フィルタ
   */
  public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
    this.jwtAuthenticationFilter = jwtAuthenticationFilter;
  }

  /**
   * REST API 向けのステートレスなセキュリティフィルタチェーンを構成します。
   *
   * @param http HttpSecurity
   * @return 構成済みの SecurityFilterChain
   * @throws Exception 設定エラー時
   */
  @Bean
  public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    // Cookie セッションを使わず Authorization ヘッダの JWT で認証するため、CSRF 保護を無効化し STATELESS に設定する
    http.csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        // 未認証アクセス時にログイン画面リダイレクトや 403 ではなく、明示的に 401 Unauthorized を返す
        .exceptionHandling(
            ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
        .authorizeHttpRequests(
            auth ->
                // ヘルスチェック・ログイン・ユーザー登録・署名検証付き GitHub Webhook のみ JWT 認証対象外とする
                auth.requestMatchers(
                        "/api/health",
                        "/api/auth/login",
                        "/api/auth/register",
                        "/actuator/health",
                        "/actuator/info",
                        "/webhooks/github/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        // フォーム認証フィルタより前段で JWT を検証し、以降の認可チェック前に SecurityContext を確立する
        .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }

  /**
   * パスワードのハッシュ化および照合に使用するエンコーダを登録します。
   *
   * @return ソルト付きストレッチングを行う {@link BCryptPasswordEncoder}
   */
  @Bean
  public PasswordEncoder passwordEncoder() {
    // レインボーテーブル対策のソルト生成と計算コスト調整（ストレッチング）を自動で行う BCrypt を採用する
    return new BCryptPasswordEncoder();
  }

  /**
   * Spring Security 標準の {@link AuthenticationManager} を Bean として公開します。
   *
   * @param configuration 認証設定
   * @return 構成済みの AuthenticationManager
   * @throws Exception 取得エラー時
   */
  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
      throws Exception {
    return configuration.getAuthenticationManager();
  }
}
