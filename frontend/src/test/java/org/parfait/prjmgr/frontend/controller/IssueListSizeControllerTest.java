package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PriorityDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** チケット一覧画面（{@code GET /issues}）の表示件数選択・ページング引き継ぎ・不正値補正のテスト。 */
@WebMvcTest(IssueController.class)
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class
})
class IssueListSizeControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @BeforeEach
  void setUpCommonStubs() {
    MasterResponse masters =
        new MasterResponse(
            List.of(new TrackerDto(1L, "Feature", null, 1)),
            List.of(new IssueStatusDto(1L, "新規", false, 1)),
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
  void appliesSelectedSizeAndPreservesSizeInPaginationLinks() throws Exception {
    MockHttpSession session = authenticatedSession();
    PageDto<IssueDto> page = new PageDto<>(List.of(), 0, 50, 120L, 3);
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
            50))
        .thenReturn(page);

    mockMvc
        .perform(get("/issues").param("size", "50").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("pageSize", 50))
        .andExpect(content().string(containsString("size=50")));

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
            50);
  }

  @Test
  void fallsBackToDefault20WhenInvalidSizeIsProvided() throws Exception {
    MockHttpSession session = authenticatedSession();
    PageDto<IssueDto> page = new PageDto<>(List.of(), 0, 20, 0L, 0);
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
        .perform(get("/issues").param("size", "999").session(session))
        .andExpect(status().isOk())
        .andExpect(model().attribute("pageSize", 20));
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
}
