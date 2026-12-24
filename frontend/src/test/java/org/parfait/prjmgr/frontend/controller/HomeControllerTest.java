package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MyPageIssueItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MyPageResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.NewsSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** {@link HomeController} の単体テスト。 */
@WebMvcTest(HomeController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class})
class HomeControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void indexRendersHomePageWhenUnauthenticated() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));

    mockMvc
        .perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(view().name("index"))
        .andExpect(model().attribute("appName", "prj-mgr"))
        .andExpect(model().attribute("backendStatus", "UP"))
        .andExpect(model().attribute("hasUsers", true));
  }

  @Test
  void indexRendersMyPageWidgetsAndSummaryWhenAuthenticated() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of());
    when(apiClient.searchIssues("jwt-token", null, null, null, null, null, 0, 5))
        .thenReturn(new PageDto<>(List.of(), 0, 5, 0L, 0));

    MyPageIssueItemDto overdueItem =
        new MyPageIssueItemDto(
            10L,
            1L,
            "サンプルPJ",
            "Feature",
            "進行中",
            "高",
            "遅延チケット",
            null,
            "開発チーム",
            LocalDate.of(2026, 12, 20),
            (short) 50,
            OffsetDateTime.now(),
            "OVERDUE",
            -2L);
    MyPageIssueItemDto watchedItem =
        new MyPageIssueItemDto(
            11L,
            1L,
            "サンプルPJ",
            "Issue",
            "レビュー中",
            "通常",
            "ウォッチ対象",
            "佐藤 花子",
            null,
            LocalDate.of(2026, 12, 25),
            (short) 80,
            OffsetDateTime.now(),
            "DUE_SOON",
            3L);
    MyPageResponseDto myPage =
        new MyPageResponseDto(
            LocalDate.of(2026, 12, 22),
            7,
            10,
            1,
            1,
            1,
            1,
            List.of(overdueItem),
            List.of(overdueItem, watchedItem),
            List.of(watchedItem));
    when(apiClient.getMyPage("jwt-token")).thenReturn(myPage);
    ActivityItemDto actItem =
        new ActivityItemDto(
            "ISSUE_CREATED",
            "チケット起票",
            99L,
            OffsetDateTime.now(),
            LocalDate.of(2026, 12, 22),
            1L,
            "サンプルPJ",
            99L,
            "#99 最近の活動テスト",
            null,
            "山田 太郎");
    when(apiClient.getActivities("jwt-token", null, null, null, null, 10))
        .thenReturn(
            new ActivityResponseDto(
                LocalDate.of(2026, 12, 22),
                LocalDate.of(2026, 11, 23),
                LocalDate.of(2026, 12, 22),
                null,
                List.of("ISSUE_CREATED"),
                10,
                false,
                List.of(actItem)));
    NewsSummaryDto latestNewsItem =
        new NewsSummaryDto(
            50L,
            null,
            null,
            null,
            true,
            "年末年始メンテナンスのお知らせ",
            "12/31 深夜にメンテナンスを実施します。",
            true,
            1L,
            "admin",
            "管理者",
            0L,
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            false,
            false);
    when(apiClient.listNews("jwt-token", null, null, null, 0, 5))
        .thenReturn(new PageDto<>(List.of(latestNewsItem), 0, 5, 1L, 1));

    mockMvc
        .perform(get("/").session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(view().name("index"))
        .andExpect(model().attributeExists("myPage", "recentActivities", "latestNews"))
        .andExpect(content().string(containsString("最新のお知らせ")))
        .andExpect(content().string(containsString("年末年始メンテナンスのお知らせ")))
        .andExpect(content().string(containsString("ピン留め")))
        .andExpect(content().string(containsString("全体")))
        .andExpect(content().string(containsString("期限間近・期限超過チケット")))
        .andExpect(content().string(containsString("遅延チケット")))
        .andExpect(content().string(containsString("グループ: 開発チーム")))
        .andExpect(content().string(containsString("期限超過")))
        .andExpect(content().string(containsString("あと 3 日")))
        .andExpect(content().string(containsString("ウォッチ対象")))
        .andExpect(content().string(containsString("最近の活動")))
        .andExpect(content().string(containsString("#99 最近の活動テスト")));
  }

  @Test
  void indexShowsEmptyMessageWhenNoLatestNews() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of());
    when(apiClient.searchIssues("jwt-token", null, null, null, null, null, 0, 5))
        .thenReturn(new PageDto<>(List.of(), 0, 5, 0L, 0));
    when(apiClient.getMyPage("jwt-token"))
        .thenReturn(
            new MyPageResponseDto(
                LocalDate.of(2026, 12, 24), 7, 10, 0, 0, 0, 0, List.of(), List.of(), List.of()));
    when(apiClient.getActivities("jwt-token", null, null, null, null, 10))
        .thenReturn(
            new ActivityResponseDto(
                LocalDate.of(2026, 12, 24),
                LocalDate.of(2026, 11, 25),
                LocalDate.of(2026, 12, 24),
                null,
                List.of(),
                10,
                false,
                List.of()));
    when(apiClient.listNews("jwt-token", null, null, null, 0, 5))
        .thenReturn(new PageDto<>(List.of(), 0, 5, 0L, 0));

    mockMvc
        .perform(get("/").session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("最新のお知らせ")))
        .andExpect(content().string(containsString("お知らせはありません。")));
  }

  @Test
  void clearsSessionOn401FromBackend() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));
    when(apiClient.listProjects("jwt-token")).thenThrow(new BackendApiException(401, "認証エラー"));

    mockMvc
        .perform(get("/").session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(model().attributeDoesNotExist("myPage"))
        .andExpect(content().string(containsString("ログインを行ってください")));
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
