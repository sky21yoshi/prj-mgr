package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanCardItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanColumnDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanMoveResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.KanbanResponseDto;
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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** フロントエンド {@link KanbanController} の MockMvc 単体テスト。 */
@WebMvcTest(KanbanController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, FrontendExceptionHandler.class})
class KanbanControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @BeforeEach
  void setUpCommonStubs() {
    MasterResponse masters =
        new MasterResponse(
            List.of(new TrackerDto(1L, "Feature", null, 1)),
            List.of(
                new IssueStatusDto(1L, "新規", false, 1),
                new IssueStatusDto(2L, "進行中", false, 2),
                new IssueStatusDto(4L, "完了", true, 4)),
            List.of(new PriorityDto(1L, "高", false, 1), new PriorityDto(2L, "通常", true, 2)),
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
        .perform(get("/kanban"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void rendersBoardWithColumnsOverdueParentLockAndHeaderLink() throws Exception {
    MockHttpSession session = authenticatedSession();
    KanbanCardItemDto movableCard =
        new KanbanCardItemDto(
            10L,
            1L,
            "サンプルPJ",
            "Feature",
            1L,
            "新規",
            false,
            "高",
            1,
            "期限超過カード",
            "山田 太郎",
            LocalDate.of(2026, 12, 20),
            (short) 20,
            true,
            null,
            false,
            true,
            true);
    KanbanCardItemDto parentCard =
        new KanbanCardItemDto(
            11L,
            1L,
            "サンプルPJ",
            "Feature",
            1L,
            "新規",
            false,
            "通常",
            2,
            "親チケットカード",
            null,
            null,
            (short) 50,
            false,
            null,
            true,
            true,
            false);
    KanbanResponseDto dto =
        new KanbanResponseDto(
            LocalDate.of(2026, 12, 23),
            true,
            2,
            500,
            false,
            List.of(
                new KanbanColumnDto(1L, "新規", false, 2, List.of(movableCard, parentCard)),
                new KanbanColumnDto(4L, "完了", true, 0, List.of())));

    when(apiClient.getKanban(
            eq("jwt-token"),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            isNull(),
            eq(Boolean.TRUE),
            isNull()))
        .thenReturn(dto);

    mockMvc
        .perform(get("/kanban").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("kanban/index"))
        .andExpect(model().attribute("includeClosed", true))
        .andExpect(content().string(containsString("href=\"/issues/10\"")))
        .andExpect(content().string(containsString("kanban-card-overdue")))
        .andExpect(content().string(containsString("自動集計")))
        .andExpect(content().string(containsString("draggable=\"true\"")))
        .andExpect(content().string(containsString("draggable=\"false\"")))
        .andExpect(content().string(containsString("href=\"/kanban\"")));
  }

  @Test
  void supportsFiltersIncludeClosedFalseAndInvalidAssigneeValidation() throws Exception {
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
    when(apiClient.getKanban(
            eq("jwt-token"),
            eq(1L),
            isNull(),
            isNull(),
            isNull(),
            eq(3L),
            isNull(),
            eq(7L),
            eq("検索語"),
            eq(Boolean.FALSE),
            isNull()))
        .thenReturn(
            new KanbanResponseDto(LocalDate.of(2026, 12, 23), false, 0, 500, false, List.of()));

    mockMvc
        .perform(
            get("/kanban")
                .param("projectId", "1")
                .param("assignee", "group:3")
                .param("versionId", "7")
                .param("keyword", "検索語")
                .param("includeClosed", "false")
                .session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("includeClosed", false));

    verify(apiClient)
        .getKanban(
            eq("jwt-token"),
            eq(1L),
            isNull(),
            isNull(),
            isNull(),
            eq(3L),
            isNull(),
            eq(7L),
            eq("検索語"),
            eq(Boolean.FALSE),
            isNull());

    mockMvc
        .perform(get("/kanban").param("assignee", "invalid").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attributeExists("errorMessage"));
  }

  @Test
  void movesIssueStatusViaAjaxAndPropagatesBackendErrors() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.moveKanbanIssueStatus("jwt-token", 10L, 2L))
        .thenReturn(
            new KanbanMoveResponseDto(10L, 2L, "進行中", false, (short) 0, false, true, false));

    mockMvc
        .perform(
            post("/kanban/issues/10/status")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"statusId\":2}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statusId").value(2))
        .andExpect(jsonPath("$.changed").value(true));

    when(apiClient.moveKanbanIssueStatus("jwt-token", 11L, 4L))
        .thenThrow(new BackendApiException(400, "子チケットを持つ親チケットは直接変更できません。"));

    mockMvc
        .perform(
            post("/kanban/issues/11/status")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"statusId\":4}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("子チケットを持つ親チケットは直接変更できません。"));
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
