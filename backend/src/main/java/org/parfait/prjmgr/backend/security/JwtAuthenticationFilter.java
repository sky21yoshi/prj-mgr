package org.parfait.prjmgr.backend.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** リクエストヘッダの Bearer JWT を検証してセキュリティコンテキストを設定するフィルタ。 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

  private static final String BEARER_PREFIX = "Bearer ";

  private final JwtTokenProvider tokenProvider;
  private final CustomUserDetailsService userDetailsService;

  /**
   * トークンプロバイダとユーザー情報サービスを受け取ってフィルタを生成します。
   *
   * @param tokenProvider JWT トークンプロバイダ
   * @param userDetailsService ユーザー詳細読み込みサービス
   */
  public JwtAuthenticationFilter(
      JwtTokenProvider tokenProvider, CustomUserDetailsService userDetailsService) {
    this.tokenProvider = tokenProvider;
    this.userDetailsService = userDetailsService;
  }

  /**
   * Authorization ヘッダの Bearer トークンを検証し、有効な場合は認証情報を {@link SecurityContextHolder} へ設定します。
   *
   * @param request HTTP リクエスト
   * @param response HTTP レスポンス
   * @param filterChain フィルタチェーン
   * @throws ServletException サーブレット処理エラー時
   * @throws IOException 入出力エラー時
   */
  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (authHeader != null && authHeader.startsWith(BEARER_PREFIX)) {
      String token = authHeader.substring(BEARER_PREFIX.length()).trim();
      String username = tokenProvider.validateAndGetUsername(token);
      // すでに他のフィルタやテスト機構等で認証情報が設定済みの場合は再読み込みをスキップする
      if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
        try {
          UserDetails userDetails = userDetailsService.loadUserByUsername(username);
          // トークン発行後に無効化（active=false）されたアカウントでのアクセスを拒否するため有効状態を確認する
          if (userDetails.isEnabled()) {
            UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(
                    userDetails, null, userDetails.getAuthorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
          }
        } catch (UsernameNotFoundException ignored) {
          // トークン発行後に削除・改名されたユーザーの場合は認証情報を設定せず後続の認可フィルタへ委譲する
        }
      }
    }
    // トークン未指定・検証失敗時もここでは遮断せず、後続の認可フィルタ（AuthenticationEntryPoint）に判定を委ねる
    filterChain.doFilter(request, response);
  }
}
