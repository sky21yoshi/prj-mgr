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

/** REST API のリクエストおよびレスポンス内容をデバッグログに出力するフィルタ。 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class HttpLoggingFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(HttpLoggingFilter.class);
  private static final int MAX_PAYLOAD_LENGTH = 2000;

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !log.isDebugEnabled() || !request.getRequestURI().startsWith("/api");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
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

      responseWrapper.copyBodyToResponse();
    }
  }

  private String extractPayload(byte[] bytes, String uri) {
    if (bytes == null || bytes.length == 0) {
      return "<empty>";
    }
    if (uri.startsWith("/api/auth/")) {
      return "<masked>";
    }
    String text = new String(bytes, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim();
    if (text.length() > MAX_PAYLOAD_LENGTH) {
      return text.substring(0, MAX_PAYLOAD_LENGTH) + "...(truncated)";
    }
    return text;
  }
}
