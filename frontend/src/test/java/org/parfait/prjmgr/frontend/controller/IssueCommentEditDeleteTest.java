package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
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
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueJournalDto;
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

/** チケット詳細画面におけるコメント編集・削除 UI および POST ハンドラの単体テスト。 */
@WebMvcTest(IssueController.class)
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class
})
class IssueCommentEditDeleteTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    UserDto user =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", true, true, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, user);
    return session;
  }

  private IssueDto sampleIssue() {
    return new IssueDto(
        10L,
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
        "コメント操作テスト",
        "説明",
        1L,
        "Alice",
        null,
        null,
        null,
        null,
        null,
        null,
        new BigDecimal("2.00"),
        (short) 0,
        OffsetDateTime.now(),
        OffsetDateTime.now(),
        0,
        false);
  }

  @Test
  void rendersEditAndDeleteControlsOnlyForEditableJournalsAndShowsEditedTimestamp()
      throws Exception {
    MockHttpSession session = authenticatedSession();
    UserDto user = (UserDto) session.getAttribute(SessionAuthHelper.SESSION_USER_KEY);
    OffsetDateTime createdAt = OffsetDateTime.parse("2026-12-23T10:00:00+09:00");
    OffsetDateTime updatedAt = OffsetDateTime.parse("2026-12-23T11:30:00+09:00");

    IssueJournalDto editableJournal =
        new IssueJournalDto(
            101L,
            10L,
            1L,
            "Alice",
            "**編集済み**コメント",
            List.of(),
            createdAt,
            List.of(),
            updatedAt,
            true);

    IssueJournalDto readOnlyJournal =
        new IssueJournalDto(
            102L, 10L, 2L, "Bob", "他人のコメント", List.of(), createdAt, List.of(), null, false);

    when(apiClient.getIssue("jwt-token", 10L)).thenReturn(sampleIssue());
    when(apiClient.listJournals("jwt-token", 10L))
        .thenReturn(List.of(editableJournal, readOnlyJournal));
    when(apiClient.listRelations("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listWatchers("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of(user));

    mockMvc
        .perform(get("/issues/10").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/detail"))
        .andExpect(content().string(containsString("（編集済み: ")))
        .andExpect(content().string(containsString("journal-edit-form-101")))
        .andExpect(content().string(containsString("/issues/10/journals/101/edit")))
        .andExpect(content().string(containsString("/issues/10/journals/101/delete")))
        .andExpect(content().string(not(containsString("journal-edit-form-102"))))
        .andExpect(content().string(not(containsString("/issues/10/journals/102/edit"))))
        .andExpect(content().string(not(containsString("/issues/10/journals/102/delete"))));
  }

  @Test
  void editCommentRedirectsWithSuccessMessage() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(
            post("/issues/10/journals/101/edit")
                .session(session)
                .with(csrf())
                .param("notes", "更新後コメント"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/10"))
        .andExpect(flash().attribute("successMessage", "コメントを更新しました。"));

    verify(apiClient).updateJournal("jwt-token", 10L, 101L, "更新後コメント");
  }

  @Test
  void editCommentRejectsBlankNotesWithoutCallingApi() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(
            post("/issues/10/journals/101/edit")
                .session(session)
                .with(csrf())
                .param("notes", "   "))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/10"))
        .andExpect(flash().attribute("errorMessage", "コメント内容を入力してください。"));

    verify(apiClient, never()).updateJournal("jwt-token", 10L, 101L, "   ");
  }

  @Test
  void editCommentHandlesForbiddenApiError() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.updateJournal("jwt-token", 10L, 101L, "更新試行"))
        .thenThrow(new BackendApiException(403, "このコメントを編集する権限がありません"));

    mockMvc
        .perform(
            post("/issues/10/journals/101/edit")
                .session(session)
                .with(csrf())
                .param("notes", "更新試行"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/10"))
        .andExpect(flash().attribute("errorMessage", "このコメントを編集する権限がありません"));
  }

  @Test
  void deleteCommentRedirectsWithSuccessMessage() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(post("/issues/10/journals/101/delete").session(session).with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/10"))
        .andExpect(flash().attribute("successMessage", "コメントを削除しました。"));

    verify(apiClient).deleteJournal("jwt-token", 10L, 101L);
  }

  @Test
  void deleteCommentHandlesNotFoundApiError() throws Exception {
    MockHttpSession session = authenticatedSession();
    doThrow(new BackendApiException(404, "コメントが見つかりません: 999"))
        .when(apiClient)
        .deleteJournal("jwt-token", 10L, 999L);

    mockMvc
        .perform(post("/issues/10/journals/999/delete").session(session).with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/10"))
        .andExpect(flash().attribute("errorMessage", "コメントが見つかりません: 999"));
  }
}
