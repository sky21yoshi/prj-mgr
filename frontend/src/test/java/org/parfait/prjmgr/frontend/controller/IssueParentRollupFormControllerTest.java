package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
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

/** 子チケットを持つ親チケット編集画面における 3 項目読み取り専用表示制御の単体テスト。 */
@WebMvcTest(IssueController.class)
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class
})
class IssueParentRollupFormControllerTest {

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
    when(apiClient.listVersions("jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listIssueTemplates("jwt-token", 1L, true)).thenReturn(List.of());
  }

  @Test
  void editFormLocksStatusHoursAndDoneRatioWhenIssueHasChildren() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.getIssue("jwt-token", 10L)).thenReturn(sampleIssue(10L, true));

    mockMvc
        .perform(get("/issues/10/edit").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(content().string(containsString("disabled=\"disabled\"")))
        .andExpect(
            content()
                .string(
                    matchesPattern(
                        "(?s).*<input\\s+type=\"hidden\"\\s+name=\"statusId\"\\s+value=\"2\">.*")))
        .andExpect(content().string(containsString("readonly=\"readonly\"")))
        .andExpect(content().string(containsString("※ 子チケットから自動集計されます")));
  }

  @Test
  void editFormWithoutChildrenAndNewFormKeepAllFieldsEditable() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.getIssue("jwt-token", 11L)).thenReturn(sampleIssue(11L, false));

    mockMvc
        .perform(get("/issues/11/edit").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(content().string(not(containsString("※ 子チケットから自動集計されます"))))
        .andExpect(content().string(not(containsString("disabled=\"disabled\""))));

    mockMvc
        .perform(get("/issues/new").param("projectId", "1").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(content().string(not(containsString("※ 子チケットから自動集計されます"))))
        .andExpect(content().string(not(containsString("disabled=\"disabled\""))));
  }

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    UserDto user =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", true, true, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, user);
    return session;
  }

  private IssueDto sampleIssue(Long id, boolean hasChildren) {
    return new IssueDto(
        id,
        1L,
        "サンプルPJ",
        1L,
        "Feature",
        2L,
        "進行中",
        false,
        1L,
        "通常",
        null,
        null,
        null,
        "親チケット",
        "説明",
        1L,
        "Alice",
        null,
        null,
        null,
        null,
        null,
        null,
        new BigDecimal("8.00"),
        (short) 50,
        OffsetDateTime.now(),
        OffsetDateTime.now(),
        0,
        hasChildren);
  }
}
