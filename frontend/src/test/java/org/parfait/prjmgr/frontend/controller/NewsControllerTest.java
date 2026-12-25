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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsCommentDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsCommentRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsDetailDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsPermissionDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** {@link NewsController} の単体テスト。 */
@WebMvcTest(NewsController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, MarkdownRenderer.class})
class NewsControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void listAllPersistsAndRestoresSearchFiltersAndHidesCreateButtonForViewer() throws Exception {
    MockHttpSession session = authenticatedSession(false);
    NewsSummaryDto item =
        new NewsSummaryDto(
            10L,
            null,
            null,
            null,
            true,
            "全体メンテ告知",
            "夜間停止のお知らせ",
            true,
            1L,
            "admin",
            "管理者",
            1L,
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            false,
            false);
    when(apiClient.listNews("jwt-token", "GLOBAL", null, "メンテ", 0, 20))
        .thenReturn(new PageDto<>(List.of(item), 0, 20, 1L, 1));
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of());
    when(apiClient.getNewsPermissions("jwt-token", null))
        .thenReturn(new NewsPermissionDto(false, false, List.of()));

    // 検索条件付きアクセスでセッションに保存
    mockMvc
        .perform(get("/news").param("scope", "GLOBAL").param("q", "メンテ").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("news/list"))
        .andExpect(content().string(containsString("山田 太郎 (@taro)")))
        .andExpect(content().string(containsString("ログアウト")))
        .andExpect(content().string(containsString("全体メンテ告知")))
        .andExpect(content().string(containsString("ピン留め")))
        .andExpect(content().string(not(containsString("新規投稿"))));

    // パラメータなし再訪問でセッションから復元
    mockMvc
        .perform(get("/news").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("山田 太郎 (@taro)")))
        .andExpect(content().string(containsString("ログアウト")))
        .andExpect(content().string(containsString("全体メンテ告知")));

    // reset=1 で条件クリアしてリダイレクト
    mockMvc
        .perform(get("/news").param("reset", "1").session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/news"));
  }

  @Test
  void detailRendersSanitizedMarkdownCommentsAndHidesEditDeleteForViewer() throws Exception {
    NewsCommentDto comment =
        new NewsCommentDto(
            100L,
            10L,
            2L,
            "taro",
            "山田 太郎",
            "**確認** <script>alert(1)</script>",
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            true,
            true,
            true);
    NewsDetailDto detail =
        new NewsDetailDto(
            10L,
            1L,
            "demo",
            "デモPJ",
            false,
            "リリース案内",
            "概要テキスト",
            "## 見出し\n<script>evil()</script>",
            true,
            1L,
            "admin",
            "管理者",
            1L,
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            false,
            false,
            true,
            List.of(comment));
    when(apiClient.getNews("jwt-token", 10L)).thenReturn(detail);

    mockMvc
        .perform(get("/news/10").session(authenticatedSession(false)))
        .andExpect(status().isOk())
        .andExpect(view().name("news/detail"))
        .andExpect(content().string(containsString("リリース案内")))
        .andExpect(content().string(containsString("<h2>見出し</h2>")))
        .andExpect(content().string(not(containsString("evil()"))))
        .andExpect(content().string(not(containsString("<script>alert(1)"))))
        .andExpect(content().string(containsString("編集済み")))
        .andExpect(content().string(not(containsString("/news/10/edit"))))
        .andExpect(content().string(not(containsString("/news/10/delete"))));
  }

  @Test
  void createUpdateDeleteAndCommentActionsRedirectProperly() throws Exception {
    MockHttpSession session = authenticatedSession(true);
    NewsDetailDto created =
        new NewsDetailDto(
            20L,
            1L,
            "demo",
            "デモPJ",
            false,
            "新規お知らせ",
            "要約",
            "本文",
            true,
            1L,
            "admin",
            "管理者",
            0L,
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            true,
            true,
            true,
            List.of());
    when(apiClient.createNews(eq("jwt-token"), any(NewsRequest.class))).thenReturn(created);
    when(apiClient.updateNews(eq("jwt-token"), eq(20L), any(NewsRequest.class)))
        .thenReturn(created);
    when(apiClient.getNewsPermissions("jwt-token", null))
        .thenReturn(new NewsPermissionDto(true, true, List.of(1L)));
    when(apiClient.listProjects("jwt-token"))
        .thenReturn(
            List.of(
                new ProjectDto(
                    1L,
                    null,
                    "demo",
                    "デモPJ",
                    "説明",
                    "ACTIVE",
                    true,
                    OffsetDateTime.now(),
                    OffsetDateTime.now())));

    // 管理者には「システム全体のお知らせ」選択肢が表示される
    mockMvc
        .perform(get("/news/new").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("news/form"))
        .andExpect(content().string(containsString("システム全体のお知らせ")))
        .andExpect(content().string(containsString("data-markdown-editor")))
        .andExpect(content().string(containsString("/js/markdown-preview.js")))
        .andExpect(content().string(not(containsString("switchMdTab"))));

    // 作成 POST
    mockMvc
        .perform(
            post("/news")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("title", "新規お知らせ")
                .param("summary", "要約")
                .param("content", "本文")
                .param("pinned", "true"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/news/20"));

    // 更新 POST
    mockMvc
        .perform(
            post("/news/20")
                .with(csrf())
                .session(session)
                .param("title", "更新お知らせ")
                .param("summary", "更新要約")
                .param("content", "更新本文"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/news/20"));

    // コメント投稿・編集・削除 POST
    mockMvc
        .perform(post("/news/20/comments").with(csrf()).session(session).param("content", "コメント"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/news/20#comments"));
    verify(apiClient).addNewsComment(eq("jwt-token"), eq(20L), any(NewsCommentRequest.class));

    mockMvc
        .perform(
            post("/news/20/comments/100/edit")
                .with(csrf())
                .session(session)
                .param("content", "編集後"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/news/20#comment-100"));

    mockMvc
        .perform(post("/news/20/comments/100/delete").with(csrf()).session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/news/20#comments"));

    // ニュース削除 POST（プロジェクトニュースはプロジェクト一覧へリダイレクト）
    mockMvc
        .perform(post("/news/20/delete").with(csrf()).session(session).param("projectId", "1"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/news"));
    verify(apiClient).deleteNews("jwt-token", 20L);
  }

  private MockHttpSession authenticatedSession(boolean admin) {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L,
            admin ? "admin" : "taro",
            "user@example.com",
            admin ? "管理者" : "山田 太郎",
            "ja",
            admin,
            true,
            OffsetDateTime.now()));
    return session;
  }
}
