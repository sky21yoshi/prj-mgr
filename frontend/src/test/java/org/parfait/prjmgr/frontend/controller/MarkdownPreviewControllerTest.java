package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

/** {@link MarkdownPreviewController} の認証・CSRF・変換結果の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class MarkdownPreviewControllerTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void previewReturnsRenderedAndSanitizedHtmlForAuthenticatedUser() throws Exception {
    MockHttpSession session = authenticatedSession();
    String body =
        "{\"text\":\"## タイトル\\n- **強調**\\n<script>alert(1)</script>\\n"
            + "[リンク](https://example.com)\\n![外部](https://evil.example/a.png)\"}";

    mockMvc
        .perform(
            post("/markdown/preview")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.html", containsString("<h2>タイトル</h2>")))
        .andExpect(jsonPath("$.html", containsString("<strong>強調</strong>")))
        .andExpect(
            jsonPath(
                "$.html",
                containsString(
                    "href=\"https://example.com\" target=\"_blank\" rel=\"noopener noreferrer\"")))
        .andExpect(jsonPath("$.html", not(containsString("<script"))))
        .andExpect(jsonPath("$.html", not(containsString("evil.example"))));
  }

  @Test
  void previewReturnsEmptyHtmlForBlankInput() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(
            post("/markdown/preview")
                .session(session)
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"   \"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.html").value(""));
  }

  @Test
  void previewReturnsUnauthorizedWhenNotLoggedIn() throws Exception {
    mockMvc
        .perform(
            post("/markdown/preview")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"hello\"}"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").exists());
  }

  @Test
  void previewRejectsRequestWithoutCsrfToken() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(
            post("/markdown/preview")
                .session(session)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"hello\"}"))
        .andExpect(status().isForbidden());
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
