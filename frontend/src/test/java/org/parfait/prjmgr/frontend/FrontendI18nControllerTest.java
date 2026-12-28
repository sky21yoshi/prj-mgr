package org.parfait.prjmgr.frontend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.config.WebI18nConfig;
import org.parfait.prjmgr.frontend.controller.AuthController;
import org.parfait.prjmgr.frontend.controller.HomeController;
import org.parfait.prjmgr.frontend.controller.ProfileController;
import org.parfait.prjmgr.frontend.controller.TimeEntryController;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueExportRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.LoginRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetIssueRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetReportDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportBreakdownRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportPeriodRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UpdateProfileRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec.ParsedCsvResult;
import org.parfait.prjmgr.frontend.service.TimeReportCsvExporter;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Frontend の多言語切替・フラッシュ通知即時反映・作業分類表示・CSV 日英出力・{@code Accept-Language} 伝播を検証するテスト。 */
@WebMvcTest({
  HomeController.class,
  AuthController.class,
  ProfileController.class,
  TimeEntryController.class
})
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, WebI18nConfig.class})
class FrontendI18nControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @AfterEach
  void clearRequestContext() {
    RequestContextHolder.resetRequestAttributes();
    LocaleContextHolder.resetLocaleContext();
  }

  @Test
  void guestCanSwitchLanguageViaQueryParamAndSessionPersists() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));

    MockHttpSession session = new MockHttpSession();

    mockMvc
        .perform(get("/").session(session).param("lang", "en"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("lang=\"en\"")))
        .andExpect(content().string(containsString("Dashboard")))
        .andExpect(content().string(containsString("Log in")));

    // パラメータなしの後続リクエストでもセッション上の en が維持されること
    mockMvc
        .perform(get("/").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Dashboard")));

    // ja へ戻せること
    mockMvc
        .perform(get("/").session(session).param("lang", "ja"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("lang=\"ja\"")))
        .andExpect(content().string(containsString("ダッシュボード")));
  }

  @Test
  void authenticatedUserLanguageTakesPriorityOverGuestSession() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));
    when(apiClient.listProjects("jwt-en")).thenReturn(List.of());
    when(apiClient.searchIssues("jwt-en", null, null, null, null, null, 0, 5))
        .thenReturn(new PageDto<>(List.of(), 0, 5, 0L, 0));

    UserDto enUser =
        new UserDto(
            1L, "enuser", "en@example.com", "Alice", "en", false, true, OffsetDateTime.now());
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-en");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, enUser);
    session.setAttribute(WebI18nConfig.GUEST_LOCALE_SESSION_KEY, "ja");

    mockMvc
        .perform(get("/").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("lang=\"en\"")))
        .andExpect(content().string(containsString("Dashboard")))
        .andExpect(content().string(containsString("Projects")));
  }

  @Test
  void profileLanguageUpdateImmediatelyUsesNewLocaleForFlashMessage() throws Exception {
    UserDto jaUser =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now());
    UserDto enUser =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "en", false, true, OffsetDateTime.now());

    when(apiClient.updateProfile(eq("jwt-token"), any(UpdateProfileRequest.class)))
        .thenReturn(enUser);

    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, jaUser);

    mockMvc
        .perform(
            post("/profile")
                .session(session)
                .with(csrf())
                .param("displayName", "Alice")
                .param("email", "alice@example.com")
                .param("language", "en"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/profile"))
        .andExpect(flash().attribute("successMessage", "Profile updated successfully."));
  }

  @Test
  void loginImmediatelyUsesAuthenticatedUserLocaleForFlashMessage() throws Exception {
    UserDto enUser =
        new UserDto(2L, "bob", "bob@example.com", "Bob", "en", false, true, OffsetDateTime.now());
    when(apiClient.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("jwt-en-token", "Bearer", enUser));

    MockHttpSession session = new MockHttpSession();
    session.setAttribute(WebI18nConfig.GUEST_LOCALE_SESSION_KEY, "ja");

    mockMvc
        .perform(
            post("/login")
                .session(session)
                .with(csrf())
                .param("username", "bob")
                .param("password", "password123"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"))
        .andExpect(flash().attribute("successMessage", "Logged in successfully."));
  }

  @Test
  void timeEntriesTemplateDisplaysLocalizedActivityLabelsWhilePreservingDbValues()
      throws Exception {
    TimeEntryDto entry =
        new TimeEntryDto(
            10L,
            1L,
            "Demo Project",
            100L,
            "Sample Issue",
            1L,
            "Alice",
            "開発",
            LocalDate.of(2026, 12, 20),
            new BigDecimal("2.50"),
            "Implemented i18n",
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.searchTimeEntries("jwt-en", null, null, null, 0, 20))
        .thenReturn(new PageDto<>(List.of(entry), 0, 20, 1L, 1));
    when(apiClient.summarizeTimeEntries("jwt-en", null, null, null))
        .thenReturn(new TimeSummaryDto(new BigDecimal("2.50"), 1L));
    when(apiClient.listProjects("jwt-en")).thenReturn(List.of());

    UserDto enUser =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "en", false, true, OffsetDateTime.now());
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-en");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, enUser);

    mockMvc
        .perform(get("/time-entries").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("value=\"開発\"")))
        .andExpect(content().string(containsString(">Development<")))
        .andExpect(content().string(containsString(">Design<")))
        .andExpect(content().string(containsString(">Research<")))
        .andExpect(content().string(containsString(">Review<")))
        .andExpect(content().string(containsString(">Testing<")));
  }

  @Test
  void issueCsvCodecExportsEnglishHeadersAndRoundTripsCleanly() {
    IssueCsvCodec codec = new IssueCsvCodec();
    RequestContextHolder.setRequestAttributes(
        new ServletRequestAttributes(new MockHttpServletRequest()));
    LocaleContextHolder.setLocale(Locale.ENGLISH);

    IssueExportRowDto row =
        new IssueExportRowDto(
            10L,
            "demo",
            "Demo Project",
            "Feature",
            "新規",
            "通常",
            "English Subject",
            "Line 1\nLine 2",
            "alice",
            null,
            "v1.0",
            null,
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 15),
            null,
            null,
            new BigDecimal("4.5"),
            (short) 50,
            "admin",
            OffsetDateTime.parse("2026-12-01T10:00:00+09:00"),
            OffsetDateTime.parse("2026-12-02T10:00:00+09:00"));

    byte[] exported = codec.encodeExport(List.of(row));
    String text = new String(exported, StandardCharsets.UTF_8);
    assertThat(text).contains("Project,Tracker,Status,Priority,Subject,Description");
    assertThat(text).contains("Assignee Group,Target Version,Parent Issue ID");
    assertThat(text).contains("Actual Start Date,Actual End Date,Estimated Hours,Progress (%)");

    ParsedCsvResult parsed = codec.parseImport(exported);
    assertThat(parsed.presentColumns())
        .contains(
            "id",
            "project",
            "tracker",
            "status",
            "priority",
            "subject",
            "description",
            "assignee",
            "assigneeGroup",
            "version",
            "parentId",
            "startDate",
            "dueDate",
            "actualStartDate",
            "actualEndDate",
            "estimatedHours",
            "doneRatio");
    assertThat(parsed.rows()).hasSize(1);
    assertThat(parsed.rows().get(0).subject()).isEqualTo("English Subject");

    byte[] tplBytes = codec.encodeTemplate("demo");
    ParsedCsvResult parsedTpl = codec.parseImport(tplBytes);
    assertThat(parsedTpl.rows()).hasSize(1);
    assertThat(parsedTpl.rows().get(0).subject()).isEqualTo("Sample issue subject");
  }

  @Test
  void timeReportCsvExporterTranslatesHeadersFlagsAndActivitiesInEnglish() {
    TimeReportCsvExporter exporter = new TimeReportCsvExporter();
    RequestContextHolder.setRequestAttributes(
        new ServletRequestAttributes(new MockHttpServletRequest()));
    LocaleContextHolder.setLocale(Locale.ENGLISH);

    TimeReportSummaryDto summary =
        new TimeReportSummaryDto(
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 31),
            "ACTIVITY",
            "MONTHLY",
            new BigDecimal("10.00"),
            2L,
            List.of(
                new TimeReportBreakdownRowDto(
                    "1", "開発", new BigDecimal("10.00"), 2L, new BigDecimal("100.0"))),
            List.of(new TimeReportPeriodRowDto("2026-12", "2026-12", new BigDecimal("10.00"), 2L)));

    String summaryCsv = new String(exporter.exportSummaryCsv(summary), StandardCharsets.UTF_8);
    assertThat(summaryCsv).contains("Section,Item,Hours,Entries,Share(%)");
    assertThat(summaryCsv).contains("Breakdown,Development,10.00,2,100.0");
    assertThat(summaryCsv).contains("Period,2026-12,10.00,2,");
    assertThat(summaryCsv).contains("Total,2026-12-01 - 2026-12-31,10.00,2,100.0");

    TimeBudgetReportDto budget =
        new TimeBudgetReportDto(
            new BigDecimal("5.00"),
            new BigDecimal("8.00"),
            BigDecimal.ZERO,
            new BigDecimal("3.00"),
            new BigDecimal("160.0"),
            1,
            List.of(),
            List.of(
                new TimeBudgetIssueRowDto(
                    1L,
                    1L,
                    "demo",
                    "Feature",
                    "進行中",
                    "v1",
                    "Task",
                    new BigDecimal("5.00"),
                    new BigDecimal("8.00"),
                    new BigDecimal("3.00"),
                    new BigDecimal("160.0"),
                    true,
                    true)));
    String budgetCsv = new String(exporter.exportBudgetCsv(budget), StandardCharsets.UTF_8);
    assertThat(budgetCsv).contains("Issue ID,Project,Tracker,Status,Version,Subject");
    assertThat(budgetCsv).endsWith(",Overrun,Parent\r\n");
  }

  @Test
  void backendApiClientPropagatesAcceptLanguageAndDefaultsToJaOutsideRequest() throws Exception {
    AtomicReference<String> capturedLang = new AtomicReference<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/api/health",
        exchange -> {
          capturedLang.set(exchange.getRequestHeaders().getFirst("Accept-Language"));
          byte[] body = "{\"status\":\"UP\",\"hasUsers\":true}".getBytes(StandardCharsets.UTF_8);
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

      // リクエスト外スレッドでは OS 既定に依存せず ja
      LocaleContextHolder.setLocale(Locale.ENGLISH);
      RequestContextHolder.resetRequestAttributes();
      client.getHealthStatus();
      assertThat(capturedLang.get()).isEqualTo("ja");

      // リクエスト内かつロケール en の場合のみ en
      RequestContextHolder.setRequestAttributes(
          new ServletRequestAttributes(new MockHttpServletRequest()));
      LocaleContextHolder.setLocale(Locale.ENGLISH);
      client.getHealthStatus();
      assertThat(capturedLang.get()).isEqualTo("en");

      // リクエスト内かつロケール fr（未対応）の場合は ja
      LocaleContextHolder.setLocale(Locale.FRENCH);
      client.getHealthStatus();
      assertThat(capturedLang.get()).isEqualTo("ja");
    } finally {
      server.stop(0);
    }
  }
}
