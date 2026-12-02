package org.parfait.prjmgr.frontend.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/** バックエンドへの REST API 通信内容をデバッグログに出力するインターセプタ。 */
public class RestClientLoggingInterceptor implements ClientHttpRequestInterceptor {

  private static final Logger log = LoggerFactory.getLogger(RestClientLoggingInterceptor.class);
  private static final int MAX_PAYLOAD_LENGTH = 2000;

  @Override
  public ClientHttpResponse intercept(
      HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
    if (!log.isDebugEnabled()) {
      return execution.execute(request, body);
    }

    long startMs = System.currentTimeMillis();
    String reqBody = formatPayload(body, request.getURI().getPath());
    ClientHttpResponse response = execution.execute(request, body);
    long elapsedMs = System.currentTimeMillis() - startMs;

    byte[] resBytes = response.getBody().readAllBytes();
    String resBody = formatPayload(resBytes, request.getURI().getPath());

    log.debug(
        "[API OUT] {} {} -> status={} ({}ms) reqBody={} resBody={}",
        request.getMethod(),
        request.getURI(),
        response.getStatusCode().value(),
        elapsedMs,
        reqBody,
        resBody);

    return response;
  }

  private String formatPayload(byte[] bytes, String path) {
    if (bytes == null || bytes.length == 0) {
      return "<empty>";
    }
    if (path != null && path.startsWith("/api/auth/")) {
      return "<masked>";
    }
    String text = new String(bytes, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim();
    if (text.length() > MAX_PAYLOAD_LENGTH) {
      return text.substring(0, MAX_PAYLOAD_LENGTH) + "...(truncated)";
    }
    return text;
  }
}
