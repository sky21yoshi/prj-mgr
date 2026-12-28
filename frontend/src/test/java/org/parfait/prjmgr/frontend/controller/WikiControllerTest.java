package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiBreadcrumbDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiDiffDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiDiffLineDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPageListItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiPermissionsDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.WikiRevisionDto;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.service.WikiLinkPreprocessor;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Wiki 画面コントローラの MockMvc テスト。 */
@WebMvcTest(WikiController.class)
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  MarkdownRenderer.class,
  WikiLinkPreprocessor.class
})
class WikiControllerTest {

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

  private ProjectDto project() {
    return new ProjectDto(
        1L, null, "demo", "デモPJ", "説明", "ACTIVE", true, OffsetDateTime.now(), OffsetDateTime.now());
  }

  private WikiPageDto samplePage(boolean canEdit, boolean canDelete, boolean unchanged) {
    return new WikiPageDto(
        10L,
        1L,
        "デモPJ",
        null,
        null,
        "議事録",
        "[[関連ページ]] と [[未作成]]",
        2,
        1L,
        "Alice",
        1L,
        "Alice",
        OffsetDateTime.now(),
        OffsetDateTime.now(),
        List.of(),
        List.of(new WikiBreadcrumbDto(11L, "関連ページ")),
        canEdit,
        canDelete,
        unchanged);
  }

  @Test
  void rendersListDetailWithWikiLinksAndPermissionControls() throws Exception {
    WikiPageListItemDto rootItem =
        new WikiPageListItemDto(10L, 1L, null, "議事録", 2, 1L, "Alice", OffsetDateTime.now(), 0);
    WikiPageListItemDto childItem =
        new WikiPageListItemDto(11L, 1L, 10L, "関連ページ", 1, 1L, "Alice", OffsetDateTime.now(), 1);

    when(apiClient.getProject("jwt", 1L)).thenReturn(project());
    when(apiClient.listWikiPages("jwt", 1L, null)).thenReturn(List.of(rootItem, childItem));
    when(apiClient.getWikiPermissions("jwt", 1L)).thenReturn(new WikiPermissionsDto(false, false));
    when(apiClient.getWikiPage("jwt", 1L, 10L)).thenReturn(samplePage(false, false, false));

    mockMvc
        .perform(get("/projects/1/wiki").session(session()))
        .andExpect(status().isOk())
        .andExpect(view().name("wiki/list"))
        .andExpect(content().string(containsString("Alice (@alice)")))
        .andExpect(content().string(containsString("ログアウト")))
        .andExpect(content().string(containsString("議事録")))
        .andExpect(content().string(containsString("関連ページ")))
        .andExpect(content().string(not(containsString("/projects/1/wiki/new"))));

    mockMvc
        .perform(get("/projects/1/wiki/new").session(session()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/wiki"))
        .andExpect(flash().attribute("errorMessage", "Wiki ページを作成する権限がありません。"));

    mockMvc
        .perform(get("/projects/1/wiki/10/edit").session(session()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/wiki/10"))
        .andExpect(flash().attribute("errorMessage", "Wiki ページを編集する権限がありません。"));

    mockMvc
        .perform(get("/projects/1/wiki/10").session(session()))
        .andExpect(status().isOk())
        .andExpect(view().name("wiki/detail"))
        .andExpect(content().string(containsString("/projects/1/wiki/11")))
        .andExpect(content().string(containsString("/projects/1/wiki/new?title=")))
        .andExpect(content().string(not(containsString("/projects/1/wiki/10/edit"))))
        .andExpect(content().string(not(containsString("/projects/1/wiki/10/delete"))));
  }

  @Test
  void handlesCreateUpdateUnchangedConflictRevisionsDiffRestoreDeleteAndExport() throws Exception {
    when(apiClient.createWikiPage(eq("jwt"), eq(1L), any()))
        .thenReturn(samplePage(true, true, false));
    mockMvc
        .perform(
            post("/projects/1/wiki")
                .session(session())
                .with(csrf())
                .param("title", "議事録")
                .param("content", "本文"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/wiki/10"))
        .andExpect(flash().attribute("successMessage", "Wiki ページを作成しました。"));

    when(apiClient.updateWikiPage(eq("jwt"), eq(1L), eq(10L), any()))
        .thenReturn(samplePage(true, true, true));
    mockMvc
        .perform(
            post("/projects/1/wiki/10/edit")
                .session(session())
                .with(csrf())
                .param("title", "議事録")
                .param("content", "同じ本文")
                .param("expectedVersion", "2"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/wiki/10"))
        .andExpect(flash().attribute("successMessage", "変更はありませんでした。"));

    when(apiClient.getProject("jwt", 1L)).thenReturn(project());
    when(apiClient.listWikiPages("jwt", 1L, null)).thenReturn(List.of());
    when(apiClient.updateWikiPage(eq("jwt"), eq(1L), eq(10L), any()))
        .thenThrow(new BackendApiException(409, "他のユーザーによって既に更新されています"));
    mockMvc
        .perform(
            post("/projects/1/wiki/10/edit")
                .session(session())
                .with(csrf())
                .param("title", "議事録")
                .param("content", "競合本文")
                .param("expectedVersion", "1"))
        .andExpect(status().isOk())
        .andExpect(view().name("wiki/form"))
        .andExpect(model().attribute("errorMessage", "他のユーザーによって既に更新されています"))
        .andExpect(content().string(containsString("競合本文")));

    WikiRevisionDto rev1 =
        new WikiRevisionDto(1L, 10L, 1, "議事録", "旧本文", "初版", 1L, "Alice", OffsetDateTime.now());
    when(apiClient.getWikiPage("jwt", 1L, 10L)).thenReturn(samplePage(true, true, false));
    when(apiClient.listWikiRevisions("jwt", 1L, 10L)).thenReturn(List.of(rev1));
    when(apiClient.getWikiRevision("jwt", 1L, 10L, 1)).thenReturn(rev1);
    when(apiClient.listWikiPages("jwt", 1L, null)).thenReturn(List.of());
    mockMvc
        .perform(get("/projects/1/wiki/10/revisions/1").session(session()))
        .andExpect(status().isOk())
        .andExpect(view().name("wiki/revisions"))
        .andExpect(content().string(containsString("旧本文")))
        .andExpect(content().string(containsString("この版へ復元")));

    when(apiClient.diffWikiRevisions("jwt", 1L, 10L, 1, 2))
        .thenReturn(
            new WikiDiffDto(
                10L,
                1,
                2,
                "議事録",
                "議事録",
                List.of(
                    new WikiDiffLineDto("REMOVED", 1, null, "旧行"),
                    new WikiDiffLineDto("ADDED", null, 1, "新行"))));
    mockMvc
        .perform(
            get("/projects/1/wiki/10/diff")
                .session(session())
                .param("fromVersion", "1")
                .param("toVersion", "2"))
        .andExpect(status().isOk())
        .andExpect(view().name("wiki/diff"))
        .andExpect(content().string(containsString("旧行")))
        .andExpect(content().string(containsString("新行")));

    when(apiClient.restoreWikiRevision("jwt", 1L, 10L, 1, 2))
        .thenReturn(samplePage(true, true, false));
    mockMvc
        .perform(
            post("/projects/1/wiki/10/revisions/1/restore")
                .session(session())
                .with(csrf())
                .param("expectedVersion", "2"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/wiki/10"));
    verify(apiClient).restoreWikiRevision("jwt", 1L, 10L, 1, 2);

    mockMvc
        .perform(post("/projects/1/wiki/10/delete").session(session()).with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/wiki"));
    verify(apiClient).deleteWikiPage("jwt", 1L, 10L);

    when(apiClient.exportWikiPageWithHeaders("jwt", 1L, 10L))
        .thenReturn(
            ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"wiki.md\"")
                .body("# 議事録\n\n本文".getBytes(StandardCharsets.UTF_8)));
    mockMvc
        .perform(get("/projects/1/wiki/10/export").session(session()))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", containsString("attachment")));
  }
}
