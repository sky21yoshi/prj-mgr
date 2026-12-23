package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarHolidayItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarIssueItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarMilestoneItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.CalendarResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PriorityDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.web.FrontendExceptionHandler;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** フロントエンド {@link CalendarController} の MockMvc 単体テスト。 */
@WebMvcTest(CalendarController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, FrontendExceptionHandler.class})
class CalendarControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @BeforeEach
  void setUpCommonStubs() {
    MasterResponse masters =
        new MasterResponse(
            List.of(new TrackerDto(1L, "Feature", null, 1)),
            List.of(new IssueStatusDto(1L, "新規", false, 1), new IssueStatusDto(4L, "完了", true, 4)),
            List.of(new PriorityDto(1L, "通常", true, 1)),
            List.of());
    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "sample",
            "サンプルPJ",
            null,
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.getMasters("jwt-token")).thenReturn(masters);
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(project));
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());
  }

  @Test
  void redirectsToLoginWhenUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/calendar"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void rendersMonthCalendarWithSingleDayMergeOverdueHolidaysAndMilestones() throws Exception {
    MockHttpSession session = authenticatedSession();
    CalendarResponseDto dto =
        new CalendarResponseDto(
            "month",
            LocalDate.of(2026, 12, 23),
            LocalDate.of(2026, 12, 1),
            2026,
            12,
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2026, 11, 29),
            LocalDate.of(2027, 1, 2),
            2,
            500,
            false,
            List.of(
                new CalendarIssueItemDto(
                    10L,
                    1L,
                    "サンプルPJ",
                    "Feature",
                    "進行中",
                    false,
                    "高",
                    "期限超過タスク",
                    "山田 太郎",
                    LocalDate.of(2026, 12, 10),
                    LocalDate.of(2026, 12, 20),
                    true),
                new CalendarIssueItemDto(
                    11L,
                    1L,
                    "サンプルPJ",
                    "Feature",
                    "新規",
                    false,
                    "通常",
                    "単日タスク",
                    null,
                    LocalDate.of(2026, 12, 24),
                    LocalDate.of(2026, 12, 24),
                    false)),
            List.of(
                new CalendarMilestoneItemDto(
                    5L, 1L, "サンプルPJ", "v1.2.0", LocalDate.of(2026, 12, 25), "OPEN")),
            List.of(
                new CalendarHolidayItemDto(1L, LocalDate.of(2026, 12, 23), "創立記念日", "COMPANY")));

    when(apiClient.getCalendar(
            eq("jwt-token"),
            eq("month"),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            eq(Boolean.TRUE),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull()))
        .thenReturn(dto);

    mockMvc
        .perform(get("/calendar").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("calendar/index"))
        .andExpect(model().attribute("selectedStatusId", "open"))
        .andExpect(content().string(containsString("2026年12月")))
        .andExpect(content().string(containsString("href=\"/issues/10\"")))
        .andExpect(content().string(containsString("cal-entry-overdue")))
        .andExpect(content().string(containsString("単日")))
        .andExpect(content().string(containsString("#11 単日タスク")))
        .andExpect(content().string(containsString("創立記念日")))
        .andExpect(content().string(containsString("v1.2.0")))
        .andExpect(content().string(containsString("href=\"/projects/1/roadmap\"")))
        .andExpect(content().string(containsString("href=\"/calendar\"")));
  }

  @Test
  void foldsMoreThanFourEntriesInMonthViewAndShowsAllInWeekView() throws Exception {
    MockHttpSession session = authenticatedSession();
    List<CalendarIssueItemDto> denseIssues = new ArrayList<>();
    for (long i = 1; i <= 6; i++) {
      denseIssues.add(
          new CalendarIssueItemDto(
              i,
              1L,
              "サンプルPJ",
              "Feature",
              "新規",
              false,
              "通常",
              "密集タスク" + i,
              null,
              LocalDate.of(2026, 12, 15),
              LocalDate.of(2026, 12, 15),
              false));
    }

    CalendarResponseDto monthDto =
        new CalendarResponseDto(
            "month",
            LocalDate.of(2026, 12, 23),
            LocalDate.of(2026, 12, 1),
            2026,
            12,
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2026, 11, 29),
            LocalDate.of(2027, 1, 2),
            6,
            500,
            false,
            denseIssues,
            List.of(),
            List.of());
    when(apiClient.getCalendar(
            eq("jwt-token"),
            eq("month"),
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
        .thenReturn(monthDto);

    // 月表示では最大 4 件＋「他 2 件」ボタンが表示される
    mockMvc
        .perform(get("/calendar").param("view", "month").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("他 2 件")))
        .andExpect(content().string(containsString("data-date=\"2026-12-15\"")));

    CalendarResponseDto weekDto =
        new CalendarResponseDto(
            "week",
            LocalDate.of(2026, 12, 23),
            LocalDate.of(2026, 12, 13),
            2026,
            12,
            LocalDate.of(2026, 12, 13),
            LocalDate.of(2026, 12, 19),
            LocalDate.of(2026, 12, 13),
            LocalDate.of(2026, 12, 19),
            6,
            500,
            false,
            denseIssues,
            List.of(),
            List.of());
    when(apiClient.getCalendar(
            eq("jwt-token"),
            eq("week"),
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
        .thenReturn(weekDto);

    // 週表示では折りたたまず全 6 件を表示する
    mockMvc
        .perform(
            get("/calendar").param("view", "week").param("date", "2026-12-15").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("前週")))
        .andExpect(content().string(containsString("次週")))
        .andExpect(content().string(containsString("#6 密集タスク6")))
        .andExpect(content().string(not(containsString("他 2 件"))));
  }

  @Test
  void preservesFiltersAcrossNavigationAndValidatesInvalidFilter() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.listVersions("jwt-token", 1L))
        .thenReturn(
            List.of(
                new VersionDto(
                    7L,
                    1L,
                    "v1.0",
                    null,
                    LocalDate.of(2026, 12, 25),
                    "OPEN",
                    OffsetDateTime.now(),
                    OffsetDateTime.now())));
    CalendarResponseDto dto =
        new CalendarResponseDto(
            "month",
            LocalDate.of(2026, 12, 23),
            LocalDate.of(2026, 12, 1),
            2026,
            12,
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 31),
            LocalDate.of(2026, 11, 29),
            LocalDate.of(2027, 1, 2),
            0,
            500,
            false,
            List.of(),
            List.of(),
            List.of());
    when(apiClient.getCalendar(
            eq("jwt-token"),
            eq("month"),
            eq(2026),
            eq(12),
            isNull(),
            eq(1L),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            eq(2L),
            isNull(),
            eq(7L),
            eq("検索語"),
            isNull()))
        .thenReturn(dto);

    mockMvc
        .perform(
            get("/calendar")
                .param("year", "2026")
                .param("month", "12")
                .param("projectId", "1")
                .param("statusId", "all")
                .param("assignee", "group:2")
                .param("versionId", "7")
                .param("keyword", "検索語")
                .session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("projectId=1")))
        .andExpect(content().string(containsString("statusId=all")))
        .andExpect(content().string(containsString("assignee=group:2")))
        .andExpect(content().string(containsString("versionId=7")));

    verify(apiClient)
        .getCalendar(
            eq("jwt-token"),
            eq("month"),
            eq(2026),
            eq(12),
            isNull(),
            eq(1L),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            eq(2L),
            isNull(),
            eq(7L),
            eq("検索語"),
            isNull());

    // 不正な担当者形式はエラーメッセージを表示
    mockMvc
        .perform(get("/calendar").param("assignee", "broken").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attributeExists("errorMessage"));
  }

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(1L, "tester", "tester@example.com", "テストユーザー", "ja", false, true, null));
    return session;
  }
}
