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
    String reqBody = formatPayload(body, request.getURI().getPath());
    ClientHttpResponse response = execution.execute(request, body);
    long elapsedMs = System.currentTimeMillis() - startMs;

    // BufferingClientHttpRequestFactory によりレスポンスストリームがキャッシュされるため、
    // ここで全バイトを読み取っても呼び出し元のデシリアライズ処理に影響しない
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

  /**
   * ログ出力用にペイロード文字列を整形し、認証系エンドポイントの内容はマスクします。
   *
   * @param bytes ペイロードのバイト列
   * @param path リクエストパス
   * @return ログ出力用の整形済み文字列
   */
  private String formatPayload(byte[] bytes, String path) {
    if (bytes == null || bytes.length == 0) {
      return "<empty>";
    }
    // 認証系・パスワード初期化 API は平文パスワードや JWT が含まれるため、機密情報漏洩防止のためマスクする
    if (path != null && (path.startsWith("/api/auth/") || path.endsWith("/reset-password"))) {
      return "<masked>";
    }
    String text = new String(bytes, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim();
    // 大容量レスポンスによるログ肥大化を防ぐため一定文字数で打ち切る
    if (text.length() > MAX_PAYLOAD_LENGTH) {
      return text.substring(0, MAX_PAYLOAD_LENGTH) + "...(truncated)";
    }
    return text;
  }
}
