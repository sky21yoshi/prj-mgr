package org.parfait.prjmgr.frontend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GanttResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PriorityDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.web.FrontendExceptionHandler;
import org.parfait.prjmgr.frontend.web.SearchFilterSessionStore;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 全 9 画面の検索条件自動保存・復元・リセット・明示指定優先・エラー時自動クリア検証テスト。 */
@WebMvcTest({
  IssueController.class,
  GanttController.class,
  CalendarController.class,
  KanbanController.class,
  ActivityController.class,
  TimeEntryController.class,
  IssueTemplateController.class,
  AdminHolidayController.class,
  RoadmapController.class
})
@Import({
  SessionAuthHelper.class,
  SearchFilterSessionStore.class,
  FrontendSecurityConfig.class,
  FrontendExceptionHandler.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class
})
class SearchFilterPersistenceTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private SessionAuthHelper sessionAuthHelper;
  @MockitoBean private BackendApiClient apiClient;

  @BeforeEach
  void setUpCommonStubs() {
    MasterResponse masters =
        new MasterResponse(
            List.of(new TrackerDto(1L, "Feature", null, 1)),
            List.of(new IssueStatusDto(1L, "新規", false, 1), new IssueStatusDto(4L, "完了", true, 4)),
            List.of(new PriorityDto(1L, "通常", true, 1)),
            List.of());
    ProjectDto p1 =
        new ProjectDto(
            1L,
            null,
            "pj1",
            "PJ1",
            null,
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    ProjectDto p2 =
        new ProjectDto(
            2L,
            null,
            "pj2",
            "PJ2",
            null,
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.getMasters("jwt-token")).thenReturn(masters);
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(p1, p2));
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());
    when(apiClient.listVersions(eq("jwt-token"), any())).thenReturn(List.of());
  }

  @Test
  void issuesPersistsRestoresCorrectsPageOverridesOnExplicitAndResets() throws Exception {
    MockHttpSession session = authenticatedSession(false);
    when(apiClient.searchIssues(
            eq("jwt-token"),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            anyBoolean(),
            any(),
            any(),
            any(),
            anyInt(),
            anyInt()))
        .thenReturn(new PageDto<>(List.of(), 0, 50, 0L, 1));

    // 1. 条件指定で保存（projectId=1, statusId=all, keyword=abc, page=2, size=50）
    // totalPages=1 なので page=2 は最終ページ 0 へ自動補正される
    mockMvc
        .perform(
            get("/issues")
                .param("projectId", "1")
                .param("statusId", "all")
                .param("keyword", "abc")
                .param("page", "2")
                .param("size", "50")
                .session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("projectId", 1L))
        .andExpect(model().attribute("statusId", "all"))
        .andExpect(model().attribute("keyword", "abc"))
        .andExpect(model().attribute("pageSize", 50));

    // 2. 作業完了後に条件なしで /issues へ戻ると保存条件が自動復元される
    mockMvc
        .perform(get("/issues").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("projectId", 1L))
        .andExpect(model().attribute("statusId", "all"))
        .andExpect(model().attribute("keyword", "abc"))
        .andExpect(model().attribute("pageSize", 50));

    // 3. プロジェクト詳細などから別プロジェクト指定リンク（projectId=2）で遷移すると優先＆上書きされる
    mockMvc
        .perform(get("/issues").param("projectId", "2").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("projectId", 2L))
        .andExpect(model().attribute("keyword", (Object) null));

    // 4. 不正なフィルタ指定時は直前の保存条件（projectId=2）を上書きしない
    mockMvc
        .perform(get("/issues").param("assignee", "broken").session(session))
        .andExpect(status().isOk());
    assertThat(
            SearchFilterSessionStore.getLong(
                SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ISSUES),
                "projectId"))
        .isEqualTo(2L);

    // 5. reset=1 で保存条件がクリアされリダイレクトされる
    mockMvc
        .perform(get("/issues").param("reset", "1").session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues"));
    assertThat(SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ISSUES))
        .isEmpty();
  }

  @Test
  void clearsSavedFiltersAutomaticallyOnRestoredApiErrorAndOnLogout() throws Exception {
    MockHttpSession session = authenticatedSession(false);
    when(apiClient.getKanban(
            eq("jwt-token"), eq(1L), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(
            new KanbanResponseDto(LocalDate.of(2026, 12, 23), true, 0, 500, false, List.of()))
        .thenThrow(new BackendApiException(403, "閲覧権限がありません"));

    // 正常保存
    mockMvc
        .perform(get("/kanban").param("projectId", "1").session(session))
        .andExpect(status().isOk());
    assertThat(SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_KANBAN))
        .isNotEmpty();

    // 復元時に 403 エラーとなった場合はエラー通知しつつ保存条件を自動クリアする
    mockMvc
        .perform(get("/kanban").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attributeExists("errorMessage"));
    assertThat(SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_KANBAN))
        .isEmpty();

    // ログアウト（SessionAuthHelper#clear）で全画面の保存条件が破棄される
    when(apiClient.listIssueTemplates("jwt-token", 1L, false)).thenReturn(List.of());
    mockMvc
        .perform(get("/issue-templates").param("projectId", "1").session(session))
        .andExpect(status().isOk());
    assertThat(
            SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ISSUE_TEMPLATES))
        .isNotEmpty();

    sessionAuthHelper.clear(session);
    assertThat(
            SearchFilterSessionStore.load(session, SearchFilterSessionStore.SCREEN_ISSUE_TEMPLATES))
        .isEmpty();
  }

  @Test
  void persistsAndRestoresAcrossRemainingEightScreensIndependently() throws Exception {
    MockHttpSession session = authenticatedSession(true);

    // Gantt
    when(apiClient.getGantt(
            eq("jwt-token"),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any()))
        .thenReturn(
            new GanttResponseDto(
                LocalDate.of(2026, 12, 23),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 31),
                0,
                100,
                false,
                List.of(),
                List.of(),
                List.of()));
    mockMvc
        .perform(get("/gantt").param("projectId", "1").param("keyword", "g").session(session))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/gantt").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("selectedProjectId", 1L))
        .andExpect(model().attribute("keyword", "g"));

    // Calendar
    when(apiClient.getCalendar(
            eq("jwt-token"),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any()))
        .thenReturn(
            new CalendarResponseDto(
                "week",
                LocalDate.of(2026, 12, 23),
                LocalDate.of(2026, 12, 20),
                2026,
                12,
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 26),
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 26),
                0,
                500,
                false,
                List.of(),
                List.of(),
                List.of()));
    mockMvc
        .perform(get("/calendar").param("view", "week").param("projectId", "2").session(session))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/calendar").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("selectedProjectId", 2L))
        .andExpect(model().attribute("isWeekView", true));

    // Activities
    when(apiClient.getActivities(eq("jwt-token"), any(), any(), any(), any(), any()))
        .thenReturn(
            new ActivityResponseDto(
                LocalDate.of(2026, 12, 23),
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 23),
                1L,
                List.of("COMMIT"),
                100,
                false,
                List.of()));
    mockMvc
        .perform(
            get("/activities").param("projectId", "1").param("types", "COMMIT").session(session))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/activities").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("selectedProjectId", 1L));

    // Time Entries
    when(apiClient.searchTimeEntries(eq("jwt-token"), any(), any(), any(), anyInt(), anyInt()))
        .thenReturn(new PageDto<>(List.of(), 0, 20, 0L, 0));
    when(apiClient.summarizeTimeEntries(eq("jwt-token"), any(), any(), any()))
        .thenReturn(new TimeSummaryDto(BigDecimal.ZERO, 0L));
    mockMvc
        .perform(
            get("/time-entries")
                .param("projectId", "1")
                .param("from", "2026-12-01")
                .session(session))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/time-entries").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("projectId", 1L))
        .andExpect(model().attribute("from", LocalDate.of(2026, 12, 1)));

    // Issue Templates
    when(apiClient.listIssueTemplates(eq("jwt-token"), any(), eq(false))).thenReturn(List.of());
    mockMvc
        .perform(get("/issue-templates").param("projectId", "2").session(session))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/issue-templates").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("projectId", 2L));

    // Admin Holidays
    when(apiClient.listHolidays(eq("jwt-token"), any())).thenReturn(List.of());
    mockMvc
        .perform(get("/admin/holidays").param("year", "2027").session(session))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/admin/holidays").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("selectedYear", 2027));

    // Roadmap
    when(apiClient.getProjectRoadmap(eq("jwt-token"), eq(1L), anyBoolean(), any()))
        .thenReturn(
            new RoadmapResponseDto(
                1L, "pj1", "PJ1", LocalDate.of(2026, 12, 23), true, 1L, List.of(), 0, List.of()));
    mockMvc
        .perform(
            get("/projects/1/roadmap")
                .param("includeClosed", "true")
                .param("trackerId", "1")
                .session(session))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/projects/1/roadmap").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("includeClosed", true))
        .andExpect(model().attribute("trackerId", 1L));

    verify(apiClient, atLeastOnce()).getProjectRoadmap("jwt-token", 1L, true, 1L);
  }

  private MockHttpSession authenticatedSession(boolean admin) {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(1L, "tester", "tester@example.com", "テストユーザー", "ja", admin, true, null));
    return session;
  }
}
