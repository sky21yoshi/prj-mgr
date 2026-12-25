package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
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

/** チケット詳細画面における更新履歴の日本語ラベル表示およびフォールバック描画の単体テスト。 */
@WebMvcTest(IssueController.class)
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class
})
class IssueJournalDetailViewTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void rendersJapaneseDisplayDetailsAndFallsBackWhenDisplayDetailsEmpty() throws Exception {
    MockHttpSession session = new MockHttpSession();
    UserDto user =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", true, true, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, user);

    IssueDto issue =
        new IssueDto(
            10L,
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
            "履歴表示テスト",
            "説明",
            1L,
            "Alice",
            null,
            null,
            null,
            null,
            null,
            null,
            new BigDecimal("4.00"),
            (short) 50,
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            0,
            false);

    IssueJournalDto formattedJournal =
        new IssueJournalDto(
            101L,
            10L,
            1L,
            "Alice",
            "進捗更新",
            List.of(Map.of("field", "statusId", "oldValue", 1, "newValue", 2)),
            OffsetDateTime.now(),
            List.of(
                "ステータス: 新規 → 進行中",
                "担当者: 開発チーム（グループ） → 山田太郎",
                "説明を更新しました",
                "予定工数: 未設定 → 4.00時間",
                "進捗率: 0% → 50%"));

    IssueJournalDto fallbackJournal =
        new IssueJournalDto(
            102L,
            10L,
            1L,
            "Alice",
            null,
            List.of(Map.of("field", "legacyField", "oldValue", "A", "newValue", "B")),
            OffsetDateTime.now());

    when(apiClient.getIssue("jwt-token", 10L)).thenReturn(issue);
    when(apiClient.listJournals("jwt-token", 10L))
        .thenReturn(List.of(formattedJournal, fallbackJournal));
    when(apiClient.listRelations("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listWatchers("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of(user));

    mockMvc
        .perform(get("/issues/10").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/detail"))
        .andExpect(content().string(containsString("id=\"journal-101\"")))
        .andExpect(content().string(containsString("id=\"journal-102\"")))
        .andExpect(content().string(containsString("ステータス: 新規 → 進行中")))
        .andExpect(content().string(containsString("担当者: 開発チーム（グループ） → 山田太郎")))
        .andExpect(content().string(containsString("説明を更新しました")))
        .andExpect(content().string(containsString("予定工数: 未設定 → 4.00時間")))
        .andExpect(content().string(containsString("進捗率: 0% → 50%")))
        .andExpect(content().string(not(containsString("statusId: 1 → 2"))))
        .andExpect(content().string(containsString("legacyField: A → B")));
  }
}
