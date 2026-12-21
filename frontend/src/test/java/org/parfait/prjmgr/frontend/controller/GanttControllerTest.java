package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GanttIssueItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GanttMilestoneItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GanttResponseDto;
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

/** フロントエンド {@link GanttController} の MockMvc 単体テスト。 */
@WebMvcTest(GanttController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, FrontendExceptionHandler.class})
class GanttControllerTest {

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
        .perform(get("/gantt"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void defaultsToOpenStatusAndRendersGanttViewWithDataJson() throws Exception {
    MockHttpSession session = authenticatedSession();
    GanttResponseDto dto =
        new GanttResponseDto(
            LocalDate.of(2026, 12, 21),
            LocalDate.of(2026, 11, 24),
            LocalDate.of(2027, 1, 15),
            1,
            500,
            false,
            List.of(sampleItem(10L, "基本設計")),
            List.of(
                new GanttMilestoneItemDto(
                    3L, 1L, "サンプルPJ", "v1.0", LocalDate.of(2027, 1, 1), "OPEN")));
    when(apiClient.getGantt(
            eq("jwt-token"),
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
            isNull(),
            eq(100)))
        .thenReturn(dto);

    mockMvc
        .perform(get("/gantt").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("gantt/index"))
        .andExpect(model().attribute("selectedStatusId", "open"))
        .andExpect(model().attribute("selectedLimit", 100))
        .andExpect(content().string(containsString("基本設計")))
        .andExpect(content().string(containsString("gantt-scroll-container")))
        .andExpect(content().string(containsString("gantt-show-progress-line")));

    verify(apiClient)
        .getGantt(
            "jwt-token",
            null,
            null,
            Boolean.TRUE,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            100);
  }

  @Test
  void loadsProjectVersionsAndDisplaysTruncatedWarningWhenOver500() throws Exception {
    MockHttpSession session = authenticatedSession();
    GanttResponseDto dto =
        new GanttResponseDto(
            LocalDate.of(2026, 12, 21),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2027, 1, 10),
            520,
            500,
            true,
            List.of(sampleItem(10L, "大量チケット")),
            List.of());
    when(apiClient.getGantt(
            eq("jwt-token"),
            eq(1L),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            eq(2L),
            isNull(),
            isNull(),
            isNull(),
            eq(3L),
            eq("設計"),
            eq(500)))
        .thenReturn(dto);
    when(apiClient.listVersions("jwt-token", 1L))
        .thenReturn(
            List.of(
                new VersionDto(
                    3L,
                    1L,
                    "v1.0",
                    null,
                    LocalDate.of(2027, 1, 1),
                    "OPEN",
                    OffsetDateTime.now(),
                    OffsetDateTime.now())));

    mockMvc
        .perform(
            get("/gantt")
                .param("projectId", "1")
                .param("statusId", "all")
                .param("assignee", "user:2")
                .param("versionId", "3")
                .param("keyword", "設計")
                .param("limit", "500")
                .session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("selectedLimit", 500))
        .andExpect(content().string(containsString("gantt-truncated-warning")))
        .andExpect(content().string(containsString("520")));
  }

  @Test
  void handlesInvalidFilterAndForbiddenBackendErrorGracefully() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(get("/gantt").param("assignee", "invalid:abc").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attributeExists("errorMessage"))
        .andExpect(content().string(containsString("表示対象のチケットがありません")));

    when(apiClient.getGantt(
            eq("jwt-token"),
            eq(99L),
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
            eq(100)))
        .thenThrow(new BackendApiException(403, "このプロジェクトを閲覧する権限がありません"));

    mockMvc
        .perform(get("/gantt").param("projectId", "99").param("limit", "999").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("selectedLimit", 100))
        .andExpect(model().attribute("errorMessage", "このプロジェクトを閲覧する権限がありません"));
  }

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L, "taro", "taro@example.com", "山田 太郎", "ja", false, true, OffsetDateTime.now()));
    return session;
  }

  private GanttIssueItemDto sampleItem(Long id, String subject) {
    return new GanttIssueItemDto(
        id,
        1L,
        "サンプルPJ",
        null,
        null,
        0,
        false,
        "Feature",
        "進行中",
        false,
        "通常",
        3L,
        "v1.0",
        subject,
        "山田 太郎",
        null,
        LocalDate.of(2026, 12, 1),
        LocalDate.of(2026, 12, 25),
        LocalDate.of(2026, 12, 2),
        null,
        (short) 50,
        false);
  }
}
