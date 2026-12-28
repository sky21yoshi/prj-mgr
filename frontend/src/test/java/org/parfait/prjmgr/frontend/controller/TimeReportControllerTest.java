package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetIssueRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetProjectRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetReportDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportBreakdownRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportPeriodRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeReportSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.service.TimeReportCsvExporter;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 工数集計・予実レポート画面および CSV 出力の MockMvc テスト。 */
@WebMvcTest(TimeReportController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, TimeReportCsvExporter.class})
class TimeReportControllerTest {

  @Autowired private MockMvc mockMvc;
  @MockitoBean private BackendApiClient apiClient;

  private MockHttpSession session() {
    MockHttpSession s = new MockHttpSession();
    UserDto user =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", true, true, OffsetDateTime.now());
    s.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt");
    s.setAttribute(SessionAuthHelper.SESSION_USER_KEY, user);
    return s;
  }

  private TimeReportSummaryDto sampleSummary() {
    return new TimeReportSummaryDto(
        LocalDate.of(2026, 12, 1),
        LocalDate.of(2026, 12, 31),
        "ACTIVITY",
        "MONTHLY",
        new BigDecimal("12.50"),
        3L,
        List.of(
            new TimeReportBreakdownRowDto(
                "開発", "開発", new BigDecimal("12.50"), 3L, new BigDecimal("100.0"))),
        List.of(new TimeReportPeriodRowDto("2026-12", "2026-12", new BigDecimal("12.50"), 3L)));
  }

  private TimeBudgetReportDto sampleBudget() {
    return new TimeBudgetReportDto(
        new BigDecimal("10.00"),
        new BigDecimal("12.50"),
        new BigDecimal("0.00"),
        new BigDecimal("2.50"),
        new BigDecimal("125.0"),
        1,
        List.of(
            new TimeBudgetProjectRowDto(
                1L,
                "デモPJ",
                new BigDecimal("10.00"),
                new BigDecimal("12.50"),
                new BigDecimal("0.00"),
                new BigDecimal("2.50"),
                new BigDecimal("125.0"),
                true)),
        List.of(
            new TimeBudgetIssueRowDto(
                10L,
                1L,
                "デモPJ",
                "Feature",
                "進行中",
                null,
                "超過チケット",
                new BigDecimal("10.00"),
                new BigDecimal("12.50"),
                new BigDecimal("2.50"),
                new BigDecimal("125.0"),
                true,
                false)));
  }

  @Test
  void rendersSummaryAndBudgetTabsPersistsFiltersAndExportsCsv() throws Exception {
    MockHttpSession s = session();
    ProjectDto pj =
        new ProjectDto(
            1L,
            null,
            "demo",
            "デモPJ",
            "説明",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    UserDto u = (UserDto) s.getAttribute(SessionAuthHelper.SESSION_USER_KEY);

    when(apiClient.listProjects("jwt")).thenReturn(List.of(pj));
    when(apiClient.listUsers("jwt")).thenReturn(List.of(u));
    when(apiClient.listVersions("jwt", 1L)).thenReturn(List.of());
    when(apiClient.getTimeReportSummary(eq("jwt"), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(sampleSummary());
    when(apiClient.getTimeBudgetReport(eq("jwt"), any(), any(), anyBoolean(), anyBoolean()))
        .thenReturn(sampleBudget());

    mockMvc
        .perform(
            get("/time-entries/report")
                .session(s)
                .param("tab", "summary")
                .param("groupBy", "ACTIVITY"))
        .andExpect(status().isOk())
        .andExpect(view().name("time-entries/report"))
        .andExpect(content().string(containsString("Alice (@alice)")))
        .andExpect(content().string(containsString("ログアウト")))
        .andExpect(content().string(containsString("12.50")))
        .andExpect(content().string(containsString("開発")));

    // summary タブ表示時は非アクティブな budget API を呼ばないこと（PERF-M1）
    verify(apiClient, never())
        .getTimeBudgetReport(eq("jwt"), any(), any(), anyBoolean(), anyBoolean());

    // 予実タブ表示とセッション保存（includeClosed は select で出力され hidden 重複がないこと）
    clearInvocations(apiClient);
    mockMvc
        .perform(
            get("/time-entries/report")
                .session(s)
                .param("tab", "budget")
                .param("overrunOnly", "true")
                .param("includeClosed", "false"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("超過チケット")))
        .andExpect(content().string(containsString("125.0%")))
        .andExpect(
            content()
                .string(containsString("<select id=\"b-include-closed\" name=\"includeClosed\"")))
        .andExpect(
            content().string(not(containsString("<input type=\"hidden\" name=\"includeClosed\""))));

    verify(apiClient).getTimeBudgetReport("jwt", null, null, true, false);
    verify(apiClient, never()).listUsers("jwt");
    verify(apiClient, never())
        .getTimeReportSummary(eq("jwt"), any(), any(), any(), any(), any(), any(), any());

    // includeClosed=true を明示指定した際に API へ true が渡ること
    clearInvocations(apiClient);
    mockMvc
        .perform(
            get("/time-entries/report")
                .session(s)
                .param("tab", "budget")
                .param("includeClosed", "true"))
        .andExpect(status().isOk());

    verify(apiClient).getTimeBudgetReport("jwt", null, null, false, true);

    // パラメータなし再アクセス時に直前の budget タブがセッション復元されること
    mockMvc
        .perform(get("/time-entries/report").session(s))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("超過チケット")));

    // BUG-M5: summary タブへ切り替えても budget タブの条件で上書きされず、summary 側の保存条件（groupBy=ACTIVITY）が復元されること
    clearInvocations(apiClient);
    mockMvc
        .perform(get("/time-entries/report").session(s).param("tab", "summary"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("12.50")));
    verify(apiClient)
        .getTimeReportSummary("jwt", null, null, null, null, null, "ACTIVITY", "MONTHLY");

    // リセット
    mockMvc
        .perform(get("/time-entries/report").session(s).param("reset", "1"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/time-entries/report"));

    // CSV 出力 2 種
    mockMvc
        .perform(get("/time-entries/report/export-summary").session(s))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", containsString("attachment")));

    mockMvc
        .perform(get("/time-entries/report/export-budget").session(s))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", containsString("attachment")));
  }
}
