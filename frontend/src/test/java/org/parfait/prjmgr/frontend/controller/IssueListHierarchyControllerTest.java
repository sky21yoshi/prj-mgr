package org.parfait.prjmgr.frontend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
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

/** チケット一覧画面の親子階層インデント表示・上限 5 段・ページ跨ぎ・一括操作共存の単体テスト。 */
@WebMvcTest({IssueController.class, HomeController.class})
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class
})
class IssueListHierarchyControllerTest {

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
  void rendersParentChildGrandchildIndentAndCapsVisualDepthAtFive() throws Exception {
    MockHttpSession session = authenticatedSession();
    List<IssueDto> rows =
        List.of(
            sampleIssue(10L, null, "親チケットA", 0),
            sampleIssue(11L, 10L, "子チケットA-1", 1),
            sampleIssue(12L, 11L, "孫チケットA-1-1", 2),
            sampleIssue(17L, 16L, "深い階層チケット", 7));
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
        .thenReturn(new PageDto<>(rows, 0, 20, 4L, 1));

    String html =
        mockMvc
            .perform(get("/issues").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("issues/list"))
            .andExpect(content().string(containsString("data-depth=\"0\"")))
            .andExpect(
                content().string(containsString("data-depth=\"1\" class=\"issue-row-child\"")))
            .andExpect(content().string(containsString("style=\"--issue-depth:1\"")))
            .andExpect(content().string(containsString("style=\"--issue-depth:2\"")))
            // depth=7 でも視覚インデント上限 5 段に丸められること
            .andExpect(content().string(containsString("data-depth=\"7\"")))
            .andExpect(content().string(containsString("style=\"--issue-depth:5\"")))
            .andExpect(
                content()
                    .string(
                        containsString(
                            "<span class=\"issue-hierarchy-indicator\" aria-hidden=\"true\">└</span>")))
            .andReturn()
            .getResponse()
            .getContentAsString();

    // 表示順序が親 -> 子 -> 孫 -> 深い階層であること
    int parentIdx = html.indexOf("親チケットA");
    int childIdx = html.indexOf("子チケットA-1");
    int grandChildIdx = html.indexOf("孫チケットA-1-1");
    int deepIdx = html.indexOf("深い階層チケット");
    assertThat(parentIdx).isGreaterThan(-1);
    assertThat(childIdx).isGreaterThan(parentIdx);
    assertThat(grandChildIdx).isGreaterThan(childIdx);
    assertThat(deepIdx).isGreaterThan(grandChildIdx);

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
  void crossPageChildKeepsIndentWithoutParentHelperAndCoexistsWithBulkSelectionAndPagination()
      throws Exception {
    MockHttpSession session = authenticatedSession();
    // 2 ページ目先頭に親が前ページへ残った子チケット（depth=1）が並ぶケース
    List<IssueDto> page2Rows = List.of(sampleIssue(21L, 10L, "次ページ先頭の子", 1));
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
            1,
            20))
        .thenReturn(new PageDto<>(page2Rows, 1, 20, 21L, 2));

    mockMvc
        .perform(get("/issues").param("page", "1").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/list"))
        .andExpect(content().string(containsString("data-depth=\"1\" class=\"issue-row-child\"")))
        .andExpect(content().string(containsString("style=\"--issue-depth:1\"")))
        .andExpect(content().string(containsString("issue-hierarchy-indicator")))
        // ページ跨ぎ時の親チケット補助表示は行わない
        .andExpect(content().string(not(containsString("親: #10"))))
        // チェックボックス選択・一括編集・CSV エクスポート・ページングが共存すること
        .andExpect(content().string(containsString("id=\"issue-select-all\"")))
        .andExpect(content().string(containsString("class=\"issue-select-checkbox\"")))
        .andExpect(content().string(containsString("value=\"21\"")))
        .andExpect(content().string(containsString("id=\"issue-bulk-edit-btn\"")))
        .andExpect(content().string(containsString("id=\"issue-export-csv-btn\"")))
        .andExpect(content().string(containsString("page=0")));
  }

  @Test
  void homeDashboardKeepsFlatRecentIssuesSearchWithoutHierarchicalFlag() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));
    when(apiClient.searchIssues("jwt-token", null, null, null, null, null, 0, 5))
        .thenReturn(new PageDto<>(List.of(sampleIssue(1L, null, "最近のチケット", 0)), 0, 5, 1L, 1));

    mockMvc
        .perform(get("/").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("index"))
        .andExpect(content().string(containsString("最近のチケット")));

    verify(apiClient).searchIssues("jwt-token", null, null, null, null, null, 0, 5);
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

  private IssueDto sampleIssue(Long id, Long parentId, String subject, int depth) {
    return new IssueDto(
        id,
        1L,
        "サンプルPJ",
        1L,
        "Feature",
        1L,
        "新規",
        false,
        1L,
        "通常",
        parentId,
        null,
        null,
        subject,
        null,
        1L,
        "Alice",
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
        depth);
  }
}
