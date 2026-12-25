package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapIssueItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoadmapVersionItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.FrontendExceptionHandler;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** {@link RoadmapController} の単体テスト。 */
@WebMvcTest(RoadmapController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, FrontendExceptionHandler.class})
class RoadmapControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void redirectsToLoginWhenUnauthenticated() throws Exception {
    mockMvc
        .perform(get("/projects/1/roadmap"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void rendersRoadmapVersionsIssuesOverBudgetAndUnassignedSection() throws Exception {
    RoadmapIssueItemDto openIssue =
        new RoadmapIssueItemDto(
            10L,
            1L,
            "Feature",
            "進行中",
            false,
            false,
            "高",
            "ロードマップ画面実装",
            "山田 太郎",
            null,
            LocalDate.of(2026, 12, 20),
            (short) 50,
            new BigDecimal("8.00"),
            new BigDecimal("10.00"),
            true);
    RoadmapIssueItemDto rejectedIssue =
        new RoadmapIssueItemDto(
            11L,
            1L,
            "Feature",
            "却下",
            true,
            true,
            "通常",
            "却下された案",
            null,
            "開発チーム",
            null,
            (short) 0,
            new BigDecimal("4.00"),
            BigDecimal.ZERO,
            false);
    RoadmapIssueItemDto unassignedIssue =
        new RoadmapIssueItemDto(
            12L,
            1L,
            "Feature",
            "新規",
            false,
            false,
            "通常",
            "未割当タスク",
            null,
            null,
            null,
            (short) 0,
            null,
            BigDecimal.ZERO,
            false);

    RoadmapVersionItemDto version =
        new RoadmapVersionItemDto(
            1L,
            "v1.0",
            "初回リリース",
            LocalDate.of(2026, 12, 20),
            "OPEN",
            true,
            1,
            0,
            1,
            1,
            50,
            new BigDecimal("8.00"),
            new BigDecimal("10.00"),
            true,
            List.of(openIssue, rejectedIssue));

    RoadmapResponseDto roadmap =
        new RoadmapResponseDto(
            1L,
            "sample-prj",
            "サンプルPJ",
            LocalDate.of(2026, 12, 22),
            true,
            1L,
            List.of(version),
            1,
            List.of(unassignedIssue));

    when(apiClient.getProjectRoadmap("jwt-token", 1L, true, 1L)).thenReturn(roadmap);
    when(apiClient.getMasters("jwt-token"))
        .thenReturn(
            new MasterResponse(
                List.of(new TrackerDto(1L, "Feature", "機能開発", 1)),
                List.of(),
                List.of(),
                List.of()));

    mockMvc
        .perform(
            get("/projects/1/roadmap")
                .param("includeClosed", "true")
                .param("trackerId", "1")
                .session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(view().name("projects/roadmap"))
        .andExpect(content().string(containsString("山田 太郎 (@taro)")))
        .andExpect(content().string(containsString("ログアウト")))
        .andExpect(model().attributeExists("roadmap", "trackers"))
        .andExpect(content().string(containsString("サンプルPJ ロードマップ")))
        .andExpect(content().string(containsString("v1.0")))
        .andExpect(content().string(containsString("期日超過")))
        .andExpect(content().string(containsString("工数超過")))
        .andExpect(content().string(containsString("ロードマップ画面実装")))
        .andExpect(content().string(containsString("roadmap-issue-rejected")))
        .andExpect(content().string(containsString("未割当タスク")));

    verify(apiClient).getProjectRoadmap("jwt-token", 1L, true, 1L);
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
