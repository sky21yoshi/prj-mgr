package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PriorityDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeEntryRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionRequest;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** UX・整合性バグ修正（BUG-M7, BUG-M8, BUG-H1, BUG-M4）のフロントエンド MockMvc テスト。 */
@WebMvcTest({TimeEntryController.class, ProjectController.class, IssueController.class})
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class
})
class UxConsistencyFrontendTest {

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

  private ProjectDto sampleProject() {
    return new ProjectDto(
        1L,
        null,
        "demo",
        "デモPJ",
        "説明",
        "ACTIVE",
        true,
        OffsetDateTime.now(),
        OffsetDateTime.now(),
        true);
  }

  private MasterResponse sampleMasters() {
    return new MasterResponse(
        List.of(new TrackerDto(1L, "Feature", "機能", 1)),
        List.of(new IssueStatusDto(1L, "新規", false, 1)),
        List.of(new PriorityDto(1L, "通常", true, 1)),
        List.of());
  }

  @Test
  void timeEntriesRenderPaginationMinHoursAndEditFormAndSubmitUpdate() throws Exception {
    TimeEntryDto entry =
        new TimeEntryDto(
            50L,
            1L,
            "デモPJ",
            10L,
            "対象チケット",
            1L,
            "Alice",
            "開発",
            LocalDate.of(2026, 12, 10),
            new BigDecimal("1.50"),
            "作業メモ",
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.listProjects("jwt")).thenReturn(List.of(sampleProject()));
    when(apiClient.searchTimeEntries("jwt", null, null, null, 0, 20))
        .thenReturn(new PageDto<>(List.of(entry), 0, 20, 25L, 2));
    when(apiClient.summarizeTimeEntries("jwt", null, null, null))
        .thenReturn(new TimeSummaryDto(new BigDecimal("25.00"), 25L));

    mockMvc
        .perform(get("/time-entries").session(session()))
        .andExpect(status().isOk())
        .andExpect(view().name("time-entries/list"))
        .andExpect(content().string(containsString("1 / 2")))
        .andExpect(content().string(containsString("次へ")))
        .andExpect(content().string(containsString("min=\"0.01\"")))
        .andExpect(content().string(containsString("/time-entries/50/edit")));

    when(apiClient.updateTimeEntry(eq("jwt"), eq(50L), any(TimeEntryRequest.class)))
        .thenReturn(entry);
    mockMvc
        .perform(
            post("/time-entries/50/edit")
                .session(session())
                .with(csrf())
                .param("projectId", "1")
                .param("issueId", "10")
                .param("activityName", "レビュー")
                .param("spentOn", "2026-12-10")
                .param("hours", "2.00")
                .param("comments", "修正後メモ"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/time-entries"))
        .andExpect(flash().attribute("successMessage", "作業時間記録を更新しました。"));

    verify(apiClient)
        .updateTimeEntry(
            eq("jwt"),
            eq(50L),
            eq(
                new TimeEntryRequest(
                    1L, 10L, "レビュー", LocalDate.of(2026, 12, 10), new BigDecimal("2.00"), "修正後メモ")));
  }

  @Test
  void projectDetailRendersVersionEditControlsAndSubmitsVersionUpdate() throws Exception {
    VersionDto v1 =
        new VersionDto(
            7L,
            1L,
            "v1.0",
            "初回リリース",
            LocalDate.of(2026, 12, 31),
            "OPEN",
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.getMasters("jwt")).thenReturn(sampleMasters());
    when(apiClient.getProject("jwt", 1L)).thenReturn(sampleProject());
    when(apiClient.listVersions("jwt", 1L)).thenReturn(List.of(v1));
    when(apiClient.listProjectMembers("jwt", 1L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt")).thenReturn(List.of());

    mockMvc
        .perform(get("/projects/1").session(session()))
        .andExpect(status().isOk())
        .andExpect(view().name("projects/detail"))
        .andExpect(content().string(containsString("/projects/1/versions/7/edit")))
        .andExpect(content().string(containsString("CLOSED（完了）")))
        .andExpect(content().string(containsString("LOCKED（ロック）")));

    when(apiClient.updateVersion(eq("jwt"), eq(1L), eq(7L), any(VersionRequest.class)))
        .thenReturn(v1);
    mockMvc
        .perform(
            post("/projects/1/versions/7/edit")
                .session(session())
                .with(csrf())
                .param("name", "v1.0")
                .param("dueDate", "2027-01-15")
                .param("description", "完了済み")
                .param("status", "CLOSED"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1"))
        .andExpect(flash().attribute("successMessage", "バージョンを更新しました。"));

    verify(apiClient)
        .updateVersion(
            eq("jwt"),
            eq(1L),
            eq(7L),
            eq(new VersionRequest("v1.0", "完了済み", LocalDate.of(2027, 1, 15), "CLOSED")));
  }

  @Test
  void issueEditFormIncludesLockVersionAndPreservesInputOnConflictError() throws Exception {
    IssueDto issue =
        new IssueDto(
            10L,
            1L,
            "デモPJ",
            1L,
            "Feature",
            1L,
            "新規",
            false,
            1L,
            "通常",
            null,
            null,
            null,
            "元の題名",
            "元の本文",
            1L,
            "Alice",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            (short) 0,
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            0,
            false,
            3);
    when(apiClient.getIssue("jwt", 10L)).thenReturn(issue);
    when(apiClient.listProjects("jwt")).thenReturn(List.of(sampleProject()));
    when(apiClient.getMasters("jwt")).thenReturn(sampleMasters());
    when(apiClient.listUsers("jwt")).thenReturn(List.of());
    when(apiClient.listGroups("jwt")).thenReturn(List.of());
    when(apiClient.listVersions("jwt", 1L)).thenReturn(List.of());

    mockMvc
        .perform(get("/issues/10/edit").session(session()))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(content().string(containsString("name=\"lockVersion\"")))
        .andExpect(content().string(containsString("value=\"3\"")));

    when(apiClient.updateIssue(eq("jwt"), eq(10L), any()))
        .thenThrow(new BackendApiException(409, "他のユーザーによって既に更新されています"));
    mockMvc
        .perform(
            post("/issues/10")
                .session(session())
                .with(csrf())
                .param("projectId", "1")
                .param("trackerId", "1")
                .param("statusId", "1")
                .param("priorityId", "1")
                .param("subject", "入力途中の長い題名")
                .param("description", "消えてはいけない本文")
                .param("lockVersion", "3"))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(model().attribute("errorMessage", "他のユーザーによって既に更新されています"))
        .andExpect(content().string(containsString("入力途中の長い題名")))
        .andExpect(content().string(containsString("消えてはいけない本文")));
  }
}
