package org.parfait.prjmgr.frontend.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/** バックエンドへの REST API 通信内容をデバッグログに出力するインターセプタ。 */
public class RestClientLoggingInterceptor implements ClientHttpRequestInterceptor {

  private static final Logger log = LoggerFactory.getLogger(RestClientLoggingInterceptor.class);
  private static final int MAX_PAYLOAD_LENGTH = 2000;
  private static final Pattern SENSITIVE_JSON_FIELD_PATTERN =
      Pattern.compile(
          "(?i)(\"(?:[^\"]*(?:password|secret|token|webhookPath)[^\"]*)\"\\s*:\\s*\")(?:\\\\.|[^\"\\\\])*(\")");
  private static final Pattern WEBHOOK_PATH_PATTERN =
      Pattern.compile("/webhooks/github/[A-Za-z0-9_-]+");

  /**
   * バックエンドへの HTTP リクエスト／レスポンスの所要時間およびペイロードをデバッグログに記録します。
   *
   * @param request 送信する HTTP リクエスト
   * @param body リクエストボディのバイト列
   * @param execution 次のインターセプタまたは実際の HTTP 実行処理
   * @return 受信した HTTP レスポンス
   * @throws IOException 通信またはレスポンスボディ読み取り時に I/O エラーが発生した場合
   */
  @Override
  public ClientHttpResponse intercept(
      HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
    // デバッグログ無効時はボディ読み取りのオーバーヘッドを避けるため即座に後続処理へ委譲する
    if (!log.isDebugEnabled()) {
      return execution.execute(request, body);
    }

    long startMs = System.currentTimeMillis();
    String path = request.getURI().getPath();
    String reqBody = formatPayload(body, path, request.getHeaders().getContentType());
    ClientHttpResponse response = execution.execute(request, body);
    long elapsedMs = System.currentTimeMillis() - startMs;

    String resBody;
    MediaType responseContentType = response.getHeaders().getContentType();
    if (isBinaryPath(path) || isBinaryContentType(responseContentType)) {
      resBody = "<binary omitted>";
    } else {
      // BufferingClientHttpRequestFactory によりレスポンスストリームがキャッシュされるため、
      // ここで全バイトを読み取っても呼び出し元のデシリアライズ処理に影響しない
      byte[] resBytes = response.getBody().readAllBytes();
      resBody = formatPayload(resBytes, path, responseContentType);
    }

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

  /**
   * ログ出力用にペイロード文字列を整形し、バイナリ応答の省略および機密情報のマスキングを行います。
   *
   * @param bytes ペイロードのバイト列
   * @param path リクエストパス
   * @param contentType コンテンツ種別（任意）
   * @return ログ出力用の整形済み文字列
   */
  static String formatPayload(byte[] bytes, String path, MediaType contentType) {
    if (bytes == null || bytes.length == 0) {
      return "<empty>";
    }
    if (isBinaryPath(path) || isBinaryContentType(contentType)) {
      return "<binary omitted>";
    }
    // 認証系・パスワード初期化 API は平文パスワードや JWT が含まれるため、機密情報漏洩防止のためマスクする
    if (path != null && (path.startsWith("/api/auth/") || path.endsWith("/reset-password"))) {
      return "<masked>";
    }
    String text = new String(bytes, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim();
    text = maskSensitiveJsonFields(text);
    // 大容量レスポンスによるログ肥大化を防ぐため一定文字数で打ち切る
    if (text.length() > MAX_PAYLOAD_LENGTH) {
      return text.substring(0, MAX_PAYLOAD_LENGTH) + "...(truncated)";
    }
    return text;
  }

  /** JSON ペイロード内の機密キー（password / secret / token / webhookPath）および Webhook パスをマスクします。 */
  static String maskSensitiveJsonFields(String text) {
    String masked = SENSITIVE_JSON_FIELD_PATTERN.matcher(text).replaceAll("$1***$2");
    return WEBHOOK_PATH_PATTERN.matcher(masked).replaceAll("/webhooks/github/***");
  }

  private static boolean isBinaryPath(String path) {
    if (path == null) {
      return false;
    }
    return path.endsWith("/download") || path.contains("/export");
  }

  private static boolean isBinaryContentType(MediaType contentType) {
    if (contentType == null) {
      return false;
    }
    String mime =
        contentType.getType().toLowerCase(Locale.ROOT)
            + "/"
            + contentType.getSubtype().toLowerCase(Locale.ROOT);
    if (mime.startsWith("multipart/")) {
      return true;
    }
    return !(mime.equals("application/json")
        || mime.equals("application/problem+json")
        || mime.startsWith("text/")
        || mime.equals("application/x-www-form-urlencoded"));
  }
}
