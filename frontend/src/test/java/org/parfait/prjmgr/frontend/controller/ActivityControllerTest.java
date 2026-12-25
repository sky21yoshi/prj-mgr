package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ActivityResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.FrontendExceptionHandler;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** {@link ActivityController} の単体テスト。 */
@WebMvcTest(ActivityController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, FrontendExceptionHandler.class})
class ActivityControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void redirectsToLoginWhenUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/activities"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void rendersGroupedTimelineWithFiltersCommitLinkAndTruncatedNotice() throws Exception {
    OffsetDateTime now = OffsetDateTime.parse("2026-12-23T09:30:00+09:00");
    ProjectDto pj = new ProjectDto(1L, null, "sample", "サンプルPJ", "", "ACTIVE", true, now, now);
    ActivityItemDto commitItem =
        new ActivityItemDto(
            "COMMIT",
            "コミット",
            10L,
            now,
            LocalDate.of(2026, 12, 23),
            1L,
            "サンプルPJ",
            null,
            "a1b2c3d feat: タイムライン実装",
            "詳細メッセージ",
            "dev-taro");
    ActivityItemDto issueItem =
        new ActivityItemDto(
            "ISSUE_CREATED",
            "チケット起票",
            20L,
            now.minusHours(1),
            LocalDate.of(2026, 12, 23),
            1L,
            "サンプルPJ",
            20L,
            "#20 活動画面作成",
            null,
            "山田 太郎");

    ActivityResponseDto response =
        new ActivityResponseDto(
            LocalDate.of(2026, 12, 23),
            LocalDate.of(2026, 11, 24),
            LocalDate.of(2026, 12, 23),
            1L,
            List.of("ISSUE_CREATED", "COMMIT"),
            100,
            true,
            List.of(commitItem, issueItem));

    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(pj));
    when(apiClient.getActivities(
            "jwt-token",
            1L,
            List.of("ISSUE_CREATED", "COMMIT"),
            LocalDate.of(2026, 11, 24),
            LocalDate.of(2026, 12, 23),
            null))
        .thenReturn(response);

    mockMvc
        .perform(
            get("/activities")
                .param("projectId", "1")
                .param("types", "ISSUE_CREATED", "COMMIT")
                .param("from", "2026-11-24")
                .param("to", "2026-12-23")
                .session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(view().name("activities/index"))
        .andExpect(content().string(containsString("山田 太郎 (@taro)")))
        .andExpect(content().string(containsString("ログアウト")))
        .andExpect(content().string(containsString("2026-12-23")))
        .andExpect(content().string(containsString("/projects/1/repository")))
        .andExpect(content().string(containsString("/issues/20")))
        .andExpect(content().string(containsString("表示件数が上限（100件）に達したため")));

    verify(apiClient)
        .getActivities(
            "jwt-token",
            1L,
            List.of("ISSUE_CREATED", "COMMIT"),
            LocalDate.of(2026, 11, 24),
            LocalDate.of(2026, 12, 23),
            null);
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
