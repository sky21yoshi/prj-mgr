package org.parfait.prjmgr.backend.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

/**
 * REST API のリクエストおよびレスポンス内容をデバッグログに出力するフィルタ。
 *
 * <p>Spring Security などの他フィルタより前段（{@link Ordered#HIGHEST_PRECEDENCE}）で実行し、 認証エラーを含むすべての API
 * リクエストの所要時間と入出力を記録します。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class HttpLoggingFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(HttpLoggingFilter.class);
  private static final int MAX_PAYLOAD_LENGTH = 2000;

  /**
   * ログ出力対象外とするリクエストを判定します。
   *
   * <p>DEBUG ログが無効な場合や {@code /api} 以外のパスではボディのキャッシュ負荷を避けるためスキップします。
   *
   * @param request HTTP リクエスト
   * @return フィルタを適用しない場合は {@code true}
   */
  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !log.isDebugEnabled() || !request.getRequestURI().startsWith("/api");
  }

  /**
   * リクエスト・レスポンスをキャッシュラッパーで包み、処理結果と所要時間をデバッグログへ出力します。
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
    // リクエスト/レスポンスのボディストリームは通常1度しか読めないため、キャッシュ可能なラッパーで包む
    ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(request);
    ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);

    long startMs = System.currentTimeMillis();
    try {
      filterChain.doFilter(requestWrapper, responseWrapper);
    } finally {
      long elapsedMs = System.currentTimeMillis() - startMs;
      String query = request.getQueryString() != null ? "?" + request.getQueryString() : "";
      String reqBody =
          extractPayload(requestWrapper.getContentAsByteArray(), request.getRequestURI());
      String resBody =
          extractPayload(responseWrapper.getContentAsByteArray(), request.getRequestURI());

      log.debug(
          "[API IN] {} {}{} -> status={} ({}ms) reqBody={} resBody={}",
          request.getMethod(),
          request.getRequestURI(),
          query,
          responseWrapper.getStatus(),
          elapsedMs,
          reqBody,
          resBody);

      // ラッパーにバッファリングされたレスポンスボディを実際の HTTP レスポンスへ書き戻す
      responseWrapper.copyBodyToResponse();
    }
  }

  /**
   * バイト配列からログ出力用の文字列を抽出します。
   *
   * @param bytes リクエストまたはレスポンスのバイト配列
   * @param uri リクエスト URI
   * @return 整形・マスク済みのペイロード文字列
   */
  private String extractPayload(byte[] bytes, String uri) {
    if (bytes == null || bytes.length == 0) {
      return "<empty>";
    }
    // 認証系エンドポイントおよびパスワード初期化 API は平文パスワードや JWT を含むためマスクする
    if (uri.startsWith("/api/auth/") || uri.endsWith("/reset-password")) {
      return "<masked>";
    }
    String text = new String(bytes, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim();
    if (text.length() > MAX_PAYLOAD_LENGTH) {
      return text.substring(0, MAX_PAYLOAD_LENGTH) + "...(truncated)";
    }
    return text;
  }
}
