package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GlobalSearchItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GlobalSearchResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.service.SearchHighlightHelper;
import org.parfait.prjmgr.frontend.web.FrontendExceptionHandler;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** {@link GlobalSearchController} の単体テスト。 */
@WebMvcTest(GlobalSearchController.class)
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  FrontendExceptionHandler.class,
  SearchHighlightHelper.class
})
class GlobalSearchControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void redirectsToLoginWhenUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/search").param("q", "test"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void rendersSixTypesHighlightLinksTruncatedBannerAndPersistsFilters() throws Exception {
    MockHttpSession session = authenticatedSession();
    Map<String, Long> facets = new LinkedHashMap<>();
    facets.put("ISSUE", 100L);
    facets.put("WIKI", 50L);
    facets.put("COMMENT", 40L);
    facets.put("COMMIT", 10L);
    facets.put("NEWS", 5L);
    facets.put("NEWS_COMMENT", 5L);

    OffsetDateTime now = OffsetDateTime.now();
    List<GlobalSearchItemDto> items =
        List.of(
            new GlobalSearchItemDto(
                "ISSUE",
                "チケット",
                1L,
                null,
                10L,
                "PJ1",
                "#1 認証テスト",
                "説明 <script>x</script>",
                "山田",
                now),
            new GlobalSearchItemDto("WIKI", "Wiki", 2L, null, 10L, "PJ1", "認証ガイド", "手順", "山田", now),
            new GlobalSearchItemDto(
                "COMMENT", "チケットコメント", 3L, 1L, 10L, "PJ1", "#1 認証テスト", "コメント認証", "山田", now),
            new GlobalSearchItemDto(
                "COMMIT", "コミット", 4L, null, 10L, "PJ1", "abc1234 認証修正", "詳細", "Dev", now),
            new GlobalSearchItemDto(
                "NEWS", "お知らせ", 5L, null, null, "システム全体", "全体認証告知", "要約", "管理者", now),
            new GlobalSearchItemDto(
                "NEWS_COMMENT", "お知らせコメント", 6L, 5L, null, "システム全体", "全体認証告知", "確認認証", "山田", now));

    GlobalSearchResponseDto response =
        new GlobalSearchResponseDto(
            "認証",
            List.of("認証"),
            true,
            null,
            false,
            List.of("ISSUE", "WIKI", "COMMENT", "COMMIT", "NEWS", "NEWS_COMMENT"),
            facets,
            210L,
            200L,
            true,
            0,
            20,
            10,
            items);

    when(apiClient.listProjects("jwt-token")).thenReturn(List.of());
    when(apiClient.globalSearch("jwt-token", "認証", null, null, false, 0, 20)).thenReturn(response);
    when(apiClient.globalSearch("jwt-token", "認証", List.of(), null, false, 0, 20))
        .thenReturn(response);

    // 検索実行：6 種別リンク・ハイライト・XSS エスケープ・200 件超過バナーを確認
    mockMvc
        .perform(get("/search").param("q", "認証").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("search/index"))
        .andExpect(content().string(containsString("山田 太郎 (@taro)")))
        .andExpect(content().string(containsString("ログアウト")))
        .andExpect(content().string(containsString("最新 200 件のみ表示しています")))
        .andExpect(content().string(containsString("<mark class=\"search-highlight\">認証</mark>")))
        .andExpect(content().string(not(containsString("<script>x</script>"))))
        .andExpect(content().string(containsString("/issues/1")))
        .andExpect(content().string(containsString("/projects/10/wiki/2")))
        .andExpect(content().string(containsString("/issues/1#journal-3")))
        .andExpect(content().string(containsString("/projects/10/repository")))
        .andExpect(content().string(containsString("/news/5")))
        .andExpect(content().string(containsString("/news/5#comment-6")));

    // 条件未指定で再訪問してもセッションから復元される
    mockMvc
        .perform(get("/search").session(session))
        .andExpect(status().isOk())
        .andExpect(
            content().string(containsString("全体<mark class=\"search-highlight\">認証</mark>告知")));

    // reset=1 で条件クリア
    mockMvc
        .perform(get("/search").param("reset", "1").session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/search"));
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
