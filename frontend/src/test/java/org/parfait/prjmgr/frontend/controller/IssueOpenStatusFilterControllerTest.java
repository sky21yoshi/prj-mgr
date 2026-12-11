package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PriorityDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** チケット一覧画面の「未クローズ」デフォルトフィルタ・切替・ページング・異常系の画面テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueOpenStatusFilterControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @BeforeEach
  void setUpCommonMocks() {
    MasterResponse masters =
        new MasterResponse(
            List.of(new TrackerDto(1L, "Feature", "desc", 1)),
            List.of(new IssueStatusDto(1L, "新規", false, 1), new IssueStatusDto(4L, "完了", true, 4)),
            List.of(new PriorityDto(1L, "通常", true, 1)),
            List.of());
    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "sample",
            "サンプルPJ",
            "",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.getMasters("jwt-token")).thenReturn(masters);
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(project));
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());
  }

  @Test
  void defaultIssuesListAppliesOpenOnlyFilterAndSelectsOpenOption() throws Exception {
    MockHttpSession session = authenticatedSession();
    PageDto<IssueDto> page = new PageDto<>(List.of(sampleIssue(1L, "新規")), 0, 20, 25L, 2);
    when(apiClient.searchIssues(
            "jwt-token",
            null,
            null,
            Boolean.TRUE,
            null,
            null,
            null,
            null,
            false,
            null,
            null,
            Boolean.TRUE,
            0,
            20))
        .thenReturn(page);

    mockMvc
        .perform(get("/issues").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/list"))
        .andExpect(model().attribute("statusId", "open"))
        .andExpect(content().string(containsString("value=\"open\" selected=\"selected\"")))
        .andExpect(content().string(containsString("未クローズ")))
        .andExpect(content().string(containsString("statusId=open")))
        .andExpect(content().string(containsString("href=\"/issues\"")));

    verify(apiClient)
        .searchIssues(
            "jwt-token",
            null,
            null,
            Boolean.TRUE,
            null,
            null,
            null,
            null,
            false,
            null,
            null,
            Boolean.TRUE,
            0,
            20);
  }

  @Test
  void allAndIndividualStatusSwitchAndPreserveSelectionInPagination() throws Exception {
    MockHttpSession session = authenticatedSession();
    PageDto<IssueDto> allPage = new PageDto<>(List.of(sampleIssue(2L, "完了")), 0, 20, 25L, 2);
    when(apiClient.searchIssues(
            "jwt-token",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            false,
            null,
            null,
            Boolean.TRUE,
            0,
            20))
        .thenReturn(allPage);

    mockMvc
        .perform(get("/issues").param("statusId", "all").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("statusId", "all"))
        .andExpect(content().string(containsString("value=\"all\" selected=\"selected\"")))
        .andExpect(content().string(containsString("statusId=all")));

    PageDto<IssueDto> closedPage = new PageDto<>(List.of(sampleIssue(3L, "完了")), 0, 20, 1L, 1);
    when(apiClient.searchIssues(
            "jwt-token",
            null,
            4L,
            null,
            null,
            null,
            null,
            null,
            false,
            null,
            null,
            Boolean.TRUE,
            0,
            20))
        .thenReturn(closedPage);

    mockMvc
        .perform(get("/issues").param("statusId", "4").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("statusId", "4"))
        .andExpect(content().string(containsString("value=\"4\" selected=\"selected\"")));
  }

  @Test
  void invalidStatusIdReturnsEmptyPageSafelyWithoutCallingBackendSearch() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(get("/issues").param("statusId", "invalid").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/list"))
        .andExpect(content().string(containsString("該当するチケットはありません。")));

    mockMvc
        .perform(get("/issues").param("statusId", "0").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("該当するチケットはありません。")));

    verify(apiClient, never())
        .searchIssues(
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
            anyInt(),
            anyInt());
  }

  @Test
  void combinesOpenStatusWithOtherFiltersIncludingUnassignedGroup() throws Exception {
    MockHttpSession session = authenticatedSession();
    PageDto<IssueDto> page = new PageDto<>(List.of(sampleIssue(5L, "新規")), 0, 20, 1L, 1);
    when(apiClient.searchIssues(
            "jwt-token",
            1L,
            null,
            Boolean.TRUE,
            1L,
            1L,
            null,
            null,
            true,
            null,
            "検索語",
            Boolean.TRUE,
            0,
            20))
        .thenReturn(page);

    mockMvc
        .perform(
            get("/issues")
                .param("projectId", "1")
                .param("statusId", "open")
                .param("trackerId", "1")
                .param("priorityId", "1")
                .param("assigneeGroupId", "unassigned")
                .param("keyword", "検索語")
                .session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("statusId", "open"))
        .andExpect(content().string(containsString("サンプルチケット")));

    verify(apiClient)
        .searchIssues(
            "jwt-token",
            1L,
            null,
            Boolean.TRUE,
            1L,
            1L,
            null,
            null,
            true,
            null,
            "検索語",
            Boolean.TRUE,
            0,
            20);
  }

  private IssueDto sampleIssue(Long id, String statusName) {
    return new IssueDto(
        id,
        1L,
        "サンプルPJ",
        1L,
        "Feature",
        1L,
        statusName,
        "完了".equals(statusName),
        1L,
        "通常",
        null,
        null,
        null,
        "サンプルチケット",
        "",
        1L,
        "テストユーザー",
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        (short) 0,
        OffsetDateTime.now(),
        OffsetDateTime.now());
  }

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L,
            "tester",
            "tester@example.com",
            "テストユーザー",
            "ja",
            false,
            true,
            OffsetDateTime.now()));
    return session;
  }
}
