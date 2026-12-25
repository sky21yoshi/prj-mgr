package org.parfait.prjmgr.frontend.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanMoveResponseDto;

/** {@link BackendApiClient} の HTTP PATCH 送信および通信エラー変換テスト。 */
class BackendApiClientTest {

  @Test
  void moveKanbanIssueStatusSendsPatchRequestSuccessfully() throws Exception {
    AtomicReference<String> capturedMethod = new AtomicReference<>();
    AtomicReference<String> capturedAuth = new AtomicReference<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/kanban/issues/42/status",
        exchange -> {
          capturedMethod.set(exchange.getRequestMethod());
          capturedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
          byte[] responseBody =
              ("{\"issueId\":42,\"statusId\":3,\"statusName\":\"進行中\","
                      + "\"closed\":false,\"doneRatio\":50,\"overdue\":false,"
                      + "\"changed\":true,\"parentRefreshRequired\":false}")
                  .getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().set("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, responseBody.length);
          try (OutputStream os = exchange.getResponseBody()) {
            os.write(responseBody);
          }
        });
    server.start();
    try {
      String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
      BackendApiClient client = new BackendApiClient(new ObjectMapper(), baseUrl);

      KanbanMoveResponseDto result = client.moveKanbanIssueStatus("test-jwt", 42L, 3L);

      assertThat(capturedMethod.get()).isEqualTo("PATCH");
      assertThat(capturedAuth.get()).isEqualTo("Bearer test-jwt");
      assertThat(result.issueId()).isEqualTo(42L);
      assertThat(result.statusId()).isEqualTo(3L);
      assertThat(result.statusName()).isEqualTo("進行中");
      assertThat(result.closed()).isFalse();
      assertThat(result.doneRatio()).isEqualTo((short) 50);
      assertThat(result.overdue()).isFalse();
      assertThat(result.changed()).isTrue();
      assertThat(result.parentRefreshRequired()).isFalse();
    } finally {
      server.stop(0);
    }
  }

  @Test
  void wrapsResourceAccessExceptionAs503BackendApiException() throws IOException {
    // 一時的にエフェメラルポートを確保して即停止し、未待ち受けポート番号を取得する
    HttpServer tempServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    int closedPort = tempServer.getAddress().getPort();
    tempServer.stop(0);

    String baseUrl = "http://127.0.0.1:" + closedPort;
    BackendApiClient client = new BackendApiClient(new ObjectMapper(), baseUrl);

    assertThatThrownBy(() -> client.listProjects("test-jwt"))
        .isInstanceOf(BackendApiException.class)
        .satisfies(
            ex -> {
              BackendApiException apiEx = (BackendApiException) ex;
              assertThat(apiEx.getStatusCode()).isEqualTo(503);
              assertThat(apiEx.getMessage()).contains("バックエンドサーバーに接続できませんでした");
            });

    assertThatThrownBy(() -> client.deleteNews("test-jwt", 1L))
        .isInstanceOf(BackendApiException.class)
        .satisfies(
            ex -> {
              BackendApiException apiEx = (BackendApiException) ex;
              assertThat(apiEx.getStatusCode()).isEqualTo(503);
              assertThat(apiEx.getMessage()).contains("バックエンドサーバーに接続できませんでした");
            });
  }
}
