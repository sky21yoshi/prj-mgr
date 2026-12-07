package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueJournalDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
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

/** チケット詳細画面・作成編集画面におけるマークダウン描画およびプレビュー UI の画面テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueMarkdownViewTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void detailRendersMarkdownForDescriptionAndCommentsAndExposesCommentPreviewUi() throws Exception {
    MockHttpSession session = authenticatedSession();
    IssueDto issue =
        sampleIssue(10L, "## 概要\n- **重要項目**\n<script>alert(1)</script>\n[仕様](https://example.com)");
    IssueJournalDto markdownComment =
        new IssueJournalDto(
            101L,
            10L,
            1L,
            "テストユーザー",
            "確認結果:\n- [x] 再現確認\n`code()`",
            List.of(),
            OffsetDateTime.now());
    IssueJournalDto diffOnlyJournal =
        new IssueJournalDto(
            102L,
            10L,
            1L,
            "テストユーザー",
            null,
            List.of(Map.of("field", "status", "oldValue", "新規", "newValue", "進行中")),
            OffsetDateTime.now());
    IssueJournalDto plainTextComment =
        new IssueJournalDto(
            103L, 10L, 1L, "テストユーザー", "1行目コメント\n2行目コメント", List.of(), OffsetDateTime.now());

    when(apiClient.getIssue("jwt-token", 10L)).thenReturn(issue);
    when(apiClient.listJournals("jwt-token", 10L))
        .thenReturn(List.of(markdownComment, diffOnlyJournal, plainTextComment));
    when(apiClient.listRelations("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listWatchers("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());

    mockMvc
        .perform(get("/issues/10").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/detail"))
        .andExpect(content().string(containsString("<h2>概要</h2>")))
        .andExpect(content().string(containsString("<strong>重要項目</strong>")))
        .andExpect(
            content()
                .string(
                    containsString(
                        "href=\"https://example.com\" target=\"_blank\" rel=\"noopener noreferrer\"")))
        .andExpect(content().string(not(containsString("<script>alert(1)</script>"))))
        .andExpect(content().string(containsString("<code>code()</code>")))
        .andExpect(content().string(containsString("status: 新規 → 進行中")))
        .andExpect(content().string(containsString("1行目コメント<br>")))
        .andExpect(content().string(containsString("data-markdown-editor")))
        .andExpect(content().string(containsString("data-md-tab=\"preview\"")))
        .andExpect(content().string(containsString("id=\"j-notes\"")))
        .andExpect(content().string(containsString("/js/markdown-preview.js")));
  }

  @Test
  void detailShowsFallbackMessageWhenDescriptionIsEmpty() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.getIssue("jwt-token", 11L)).thenReturn(sampleIssue(11L, "   "));
    when(apiClient.listJournals("jwt-token", 11L)).thenReturn(List.of());
    when(apiClient.listRelations("jwt-token", 11L)).thenReturn(List.of());
    when(apiClient.listWatchers("jwt-token", 11L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());

    mockMvc
        .perform(get("/issues/11").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("説明はありません。")));
  }

  @Test
  void newAndEditIssueFormsExposeDescriptionPreviewUiAndPreserveRawMarkdown() throws Exception {
    MockHttpSession session = authenticatedSession();
    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "sample",
            "サンプルPJ",
            "",
            "ACTIVE",
            false,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    MasterResponse masters =
        new MasterResponse(
            List.of(new TrackerDto(1L, "Feature", "desc", 1)),
            List.of(new IssueStatusDto(1L, "新規", false, 1)),
            List.of(new PriorityDto(1L, "通常", true, 1)),
            List.of());
    IssueDto existing = sampleIssue(20L, "## 元の見出し\n- 元の箇条書き");

    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(project));
    when(apiClient.getMasters("jwt-token")).thenReturn(masters);
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());
    when(apiClient.listVersions("jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listIssueTemplates("jwt-token", 1L, true)).thenReturn(List.of());
    when(apiClient.getIssue("jwt-token", 20L)).thenReturn(existing);

    mockMvc
        .perform(get("/issues/new").param("projectId", "1").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(content().string(containsString("name=\"_csrf\"")))
        .andExpect(content().string(containsString("data-markdown-editor")))
        .andExpect(content().string(containsString("data-md-tab=\"preview\"")))
        .andExpect(content().string(containsString("/js/markdown-preview.js")));

    mockMvc
        .perform(get("/issues/20/edit").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(content().string(containsString("## 元の見出し")))
        .andExpect(content().string(containsString("- 元の箇条書き")))
        .andExpect(content().string(containsString("data-markdown-editor")));
  }

  @Test
  void styleCssHidesHiddenMarkdownEditorElements() throws Exception {
    mockMvc
        .perform(get("/css/style.css"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString(".md-editor [hidden]")))
        .andExpect(content().string(containsString("display: none !important;")));
  }

  private IssueDto sampleIssue(Long id, String description) {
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
        null,
        null,
        null,
        "マークダウン確認チケット",
        description,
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
