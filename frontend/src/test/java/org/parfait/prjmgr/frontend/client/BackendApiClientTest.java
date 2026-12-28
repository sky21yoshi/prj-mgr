package org.parfait.prjmgr.frontend.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanMoveResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.LoginRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.web.UnauthorizedSessionException;
import org.springframework.http.MediaType;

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

  @Test
  void searchIssuesEncodesTemplateBracesAndAmpersandWithoutParameterInjection() throws Exception {
    AtomicReference<String> capturedRawQuery = new AtomicReference<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/issues",
        exchange -> {
          capturedRawQuery.set(exchange.getRequestURI().getRawQuery());
          byte[] responseBody =
              "{\"content\":[],\"page\":0,\"size\":20,\"totalElements\":0,\"totalPages\":0}"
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

      PageDto<IssueDto> page =
          client.searchIssues(
              "test-jwt",
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              null,
              "{test}&size=9999",
              null,
              0,
              20);

      assertThat(page).isNotNull();
      assertThat(capturedRawQuery.get()).contains("size=20");
      assertThat(capturedRawQuery.get()).doesNotContain("&size=9999");
      assertThat(capturedRawQuery.get()).contains("%7Btest%7D%26size%3D9999");
    } finally {
      server.stop(0);
    }
  }

  @Test
  void remainingSevenMethodsEncodeTemplateBracesAndAmpersandSafely() throws Exception {
    Map<String, String> capturedQueries = new ConcurrentHashMap<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    Map<String, String> responses =
        Map.of(
            "/api/search",
            "{\"query\":\"x\",\"titleOnly\":false,\"types\":[],\"totalCount\":0,"
                + "\"facetCounts\":{},\"page\":0,\"size\":20,\"totalPages\":0,\"items\":[]}",
            "/api/news",
            "{\"content\":[],\"page\":0,\"size\":20,\"totalElements\":0,\"totalPages\":0}",
            "/api/projects/10/wiki",
            "[]",
            "/api/calendar",
            "{\"view\":\"month\",\"year\":2026,\"month\":12,\"startDate\":\"2026-12-01\","
                + "\"endDate\":\"2026-12-31\",\"today\":\"2026-12-28\",\"totalCount\":0,"
                + "\"truncated\":false,\"limit\":500,\"issues\":[],\"versions\":[],\"holidays\":[]}",
            "/api/kanban",
            "{\"totalCount\":0,\"truncated\":false,\"limit\":500,\"includeClosed\":false,"
                + "\"columns\":[]}",
            "/api/time-entries/report/summary",
            "{\"fromDate\":\"2026-12-01\",\"toDate\":\"2026-12-31\",\"groupBy\":\"USER\","
                + "\"granularity\":\"MONTH\",\"totalHours\":0,\"totalCount\":0,"
                + "\"groups\":[],\"series\":[]}",
            "/api/activities",
            "{\"fromDate\":\"2026-12-01\",\"toDate\":\"2026-12-31\",\"totalCount\":0,"
                + "\"truncated\":false,\"limit\":50,\"days\":[]}");
    responses.forEach(
        (path, json) ->
            server.createContext(
                path,
                exchange -> {
                  capturedQueries.put(path, exchange.getRequestURI().getRawQuery());
                  byte[] body = json.getBytes(StandardCharsets.UTF_8);
                  exchange.getResponseHeaders().set("Content-Type", "application/json");
                  exchange.sendResponseHeaders(200, body.length);
                  try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                  }
                }));
    server.start();
    try {
      String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
      BackendApiClient client = new BackendApiClient(new ObjectMapper(), baseUrl);
      String malicious = "{test}&size=9999";

      client.globalSearch("test-jwt", malicious, List.of(malicious), null, false, 0, 20);
      client.listNews("test-jwt", malicious, null, malicious, 0, 20);
      client.listWikiPages("test-jwt", 10L, malicious);
      client.getCalendar(
          "test-jwt",
          malicious,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          null,
          malicious,
          null);
      client.getKanban("test-jwt", null, null, null, null, null, null, null, malicious, null, null);
      client.getTimeReportSummary(
          "test-jwt", null, null, malicious, null, null, malicious, malicious);
      client.getActivities("test-jwt", null, List.of(malicious), null, null, null);

      for (String path : responses.keySet()) {
        assertThat(capturedQueries.get(path))
            .as("rawQuery for %s", path)
            .isNotNull()
            .contains("%7Btest%7D%26size%3D9999")
            .doesNotContain("&size=9999");
      }
    } finally {
      server.stop(0);
    }
  }

  @Test
  void loggingInterceptorMasksSensitiveJsonFieldsAndOmitsBinary() {
    String json =
        "{\"currentPassword\":\"OldPass!123\",\"accessToken\":\"ghp_Secret999\","
            + "\"webhookSecret\":\"whsec_111\",\"webhookPath\":\"/webhooks/github/wh-secret-token-123\","
            + "\"note\":\"path=/webhooks/github/raw-token-999\",\"owner\":\"octocat\"}";
    String masked =
        RestClientLoggingInterceptor.formatPayload(
            json.getBytes(StandardCharsets.UTF_8),
            "/api/projects/1/repository",
            MediaType.APPLICATION_JSON);
    assertThat(masked)
        .doesNotContain("OldPass!123")
        .doesNotContain("ghp_Secret999")
        .doesNotContain("whsec_111")
        .doesNotContain("wh-secret-token-123")
        .doesNotContain("raw-token-999")
        .contains("\"owner\":\"octocat\"")
        .contains("\"currentPassword\":\"***\"")
        .contains("\"accessToken\":\"***\"")
        .contains("\"webhookSecret\":\"***\"")
        .contains("\"webhookPath\":\"***\"")
        .contains("/webhooks/github/***");

    byte[] binary = new byte[] {1, 2, 3};
    assertThat(
            RestClientLoggingInterceptor.formatPayload(
                binary, "/api/issues/1/attachments/2/download", MediaType.APPLICATION_PDF))
        .isEqualTo("<binary omitted>");
    assertThat(
            RestClientLoggingInterceptor.formatPayload(
                binary, "/api/projects", MediaType.APPLICATION_OCTET_STREAM))
        .isEqualTo("<binary omitted>");
  }

  @Test
  void converts401ToUnauthorizedSessionExceptionExceptOnLogin() throws Exception {
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/",
        exchange -> {
          byte[] body =
              "{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"認証エラー\"}"
                  .getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().set("Content-Type", "application/json");
          exchange.sendResponseHeaders(401, body.length);
          try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
          }
        });
    server.start();
    try {
      String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
      BackendApiClient client = new BackendApiClient(new ObjectMapper(), baseUrl);

      // 認証済み API の 401 は UnauthorizedSessionException として送出されること（BUG-M1）
      assertThatThrownBy(() -> client.listProjects("expired-jwt"))
          .isInstanceOf(UnauthorizedSessionException.class);

      // ログイン API の 401 は画面表示用に BackendApiException(401) のまま送出されること
      assertThatThrownBy(() -> client.login(new LoginRequest("alice", "wrong")))
          .isInstanceOf(BackendApiException.class)
          .satisfies(ex -> assertThat(((BackendApiException) ex).getStatusCode()).isEqualTo(401));
    } finally {
      server.stop(0);
    }
  }

  @Test
  void getMastersCachesResponseWithinTtl() throws Exception {
    AtomicInteger callCount = new AtomicInteger(0);
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/masters",
        exchange -> {
          callCount.incrementAndGet();
          byte[] body =
              "{\"trackers\":[],\"statuses\":[],\"priorities\":[],\"roles\":[]}"
                  .getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().set("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, body.length);
          try (OutputStream os = exchange.getResponseBody()) {
            os.write(body);
          }
        });
    server.start();
    try {
      String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
      BackendApiClient client = new BackendApiClient(new ObjectMapper(), baseUrl);

      assertThat(client.getMasters("jwt-1")).isNotNull();
      assertThat(client.getMasters("jwt-2")).isNotNull();
      assertThat(callCount.get()).isEqualTo(1);
    } finally {
      server.stop(0);
    }
  }
}
