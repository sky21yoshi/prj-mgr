package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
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
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PriorityDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapVersionItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TimeBudgetReportDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.VersionDto;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.service.TimeReportCsvExporter;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** マイルストーンのステータス変更・権限制御・割当候補絞り込み（035-milestone-status-change）の MockMvc テスト。 */
@WebMvcTest({
  RoadmapController.class,
  ProjectController.class,
  IssueController.class,
  TimeReportController.class
})
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class,
  TimeReportCsvExporter.class
})
class MilestoneStatusFrontendTest {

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

  private MasterResponse sampleMasters() {
    return new MasterResponse(
        List.of(new TrackerDto(1L, "Feature", "機能", 1)),
        List.of(new IssueStatusDto(1L, "新規", false, 1)),
        List.of(new PriorityDto(1L, "通常", true, 1)),
        List.of());
  }

  private ProjectDto sampleProject(boolean canManage) {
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
        canManage);
  }

  private VersionDto version(Long id, String name, String status) {
    return new VersionDto(
        id,
        1L,
        name,
        "説明",
        LocalDate.of(2026, 12, 31),
        status,
        OffsetDateTime.now(),
        OffsetDateTime.now());
  }

  @Test
  void roadmapShowsStatusFormOnlyForManagersAndPreservesFiltersOnSubmit() throws Exception {
    RoadmapVersionItemDto v1 =
        new RoadmapVersionItemDto(
            7L,
            "v1.0",
            "説明",
            LocalDate.of(2026, 12, 31),
            "OPEN",
            false,
            3,
            1,
            2,
            0,
            33,
            new BigDecimal("10.00"),
            new BigDecimal("4.00"),
            false,
            List.of());
    when(apiClient.getMasters("jwt")).thenReturn(sampleMasters());

    // 管理権限あり: ステータス変更フォームと未完了件数属性が表示される
    when(apiClient.getProjectRoadmap("jwt", 1L, false, null))
        .thenReturn(
            new RoadmapResponseDto(
                1L,
                "demo",
                "デモPJ",
                LocalDate.of(2026, 12, 28),
                false,
                null,
                List.of(v1),
                0,
                List.of(),
                true));
    mockMvc
        .perform(get("/projects/1/roadmap").session(session()))
        .andExpect(status().isOk())
        .andExpect(view().name("projects/roadmap"))
        .andExpect(content().string(containsString("/projects/1/roadmap/versions/7/status")))
        .andExpect(content().string(containsString("data-open-issue-count=\"2\"")))
        .andExpect(content().string(containsString("/js/milestone-status.js")));

    // 管理権限なし: ステータス変更フォームは非表示
    when(apiClient.getProjectRoadmap("jwt", 1L, false, null))
        .thenReturn(
            new RoadmapResponseDto(
                1L,
                "demo",
                "デモPJ",
                LocalDate.of(2026, 12, 28),
                false,
                null,
                List.of(v1),
                0,
                List.of(),
                false));
    mockMvc
        .perform(get("/projects/1/roadmap").session(session()))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("/projects/1/roadmap/versions/7/status"))));

    // POST 送信で updateVersionStatus を呼び、includeClosed・trackerId を保持してリダイレクト
    when(apiClient.updateVersionStatus("jwt", 1L, 7L, "CLOSED"))
        .thenReturn(version(7L, "v1.0", "CLOSED"));
    mockMvc
        .perform(
            post("/projects/1/roadmap/versions/7/status")
                .session(session())
                .with(csrf())
                .param("status", "CLOSED")
                .param("includeClosed", "true")
                .param("trackerId", "1"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/roadmap?includeClosed=true&trackerId=1"))
        .andExpect(flash().attribute("successMessage", "マイルストーンのステータスを更新しました。"));
    verify(apiClient).updateVersionStatus("jwt", 1L, 7L, "CLOSED");
  }

  @Test
  void projectDetailHidesVersionActionsForNonManagersAndSubmitsStatusChange() throws Exception {
    when(apiClient.getMasters("jwt")).thenReturn(sampleMasters());
    when(apiClient.listVersions("jwt", 1L)).thenReturn(List.of(version(7L, "v1.0", "OPEN")));
    when(apiClient.listProjectMembers("jwt", 1L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt")).thenReturn(List.of());

    // 非権限者: ステータス変更・編集・追加フォーム非表示
    when(apiClient.getProject("jwt", 1L)).thenReturn(sampleProject(false));
    mockMvc
        .perform(get("/projects/1").session(session()))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("/projects/1/versions/7/status"))))
        .andExpect(content().string(not(containsString("/projects/1/versions/7/edit"))));

    // 管理者: ステータス変更フォーム表示
    when(apiClient.getProject("jwt", 1L)).thenReturn(sampleProject(true));
    mockMvc
        .perform(get("/projects/1").session(session()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("/projects/1/versions/7/status")))
        .andExpect(content().string(containsString("/js/milestone-status.js")));

    // ステータス変更 POST
    when(apiClient.updateVersionStatus("jwt", 1L, 7L, "LOCKED"))
        .thenReturn(version(7L, "v1.0", "LOCKED"));
    mockMvc
        .perform(
            post("/projects/1/versions/7/status")
                .session(session())
                .with(csrf())
                .param("status", "LOCKED"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1"))
        .andExpect(flash().attribute("successMessage", "マイルストーンのステータスを更新しました。"));
    verify(apiClient).updateVersionStatus("jwt", 1L, 7L, "LOCKED");
  }

  @Test
  void issueFormFiltersToOpenVersionsExceptCurrentBoundAndBudgetReportKeepsClosedVersions()
      throws Exception {
    VersionDto vOpen = version(1L, "v-open", "OPEN");
    VersionDto vLocked = version(2L, "v-locked", "LOCKED");
    VersionDto vClosed = version(3L, "v-closed", "CLOSED");

    when(apiClient.listProjects("jwt")).thenReturn(List.of(sampleProject(true)));
    when(apiClient.getMasters("jwt")).thenReturn(sampleMasters());
    when(apiClient.listUsers("jwt")).thenReturn(List.of());
    when(apiClient.listGroups("jwt")).thenReturn(List.of());
    when(apiClient.listVersions("jwt", 1L)).thenReturn(List.of(vOpen, vLocked, vClosed));
    when(apiClient.listIssueTemplates("jwt", 1L, true)).thenReturn(List.of());

    // 新規起票画面: OPEN のみ表示（LOCKED / CLOSED は除外）
    mockMvc
        .perform(get("/issues/new").session(session()).param("projectId", "1"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("v-open")))
        .andExpect(content().string(not(containsString("v-locked"))))
        .andExpect(content().string(not(containsString("v-closed"))));

    // 既存チケット編集画面（v-closed に紐づき済み）: v-open と現在値 v-closed (完了) を表示し、v-locked は除外
    IssueDto boundIssue =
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
            3L,
            "v-closed",
            "題名",
            "説明",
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
            0);
    when(apiClient.getIssue("jwt", 10L)).thenReturn(boundIssue);
    mockMvc
        .perform(get("/issues/10/edit").session(session()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("v-open")))
        .andExpect(content().string(containsString("v-closed (完了)")))
        .andExpect(content().string(not(containsString("v-locked"))));

    // 参照側（予実比較レポート）: LOCKED / CLOSED を含む全バージョンがフィルタ選択可能
    when(apiClient.getTimeBudgetReport("jwt", 1L, null, false, true))
        .thenReturn(
            new TimeBudgetReportDto(
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                null,
                0,
                List.of(),
                List.of()));
    mockMvc
        .perform(
            get("/time-entries/report")
                .session(session())
                .param("tab", "budget")
                .param("projectId", "1"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("v-open")))
        .andExpect(content().string(containsString("v-locked")))
        .andExpect(content().string(containsString("v-closed")));
  }
}
