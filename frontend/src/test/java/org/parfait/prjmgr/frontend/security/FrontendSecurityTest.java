package org.parfait.prjmgr.frontend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.LoginRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** フロントエンドのアクセス制御・セッション破棄・XSS エスケープ・CSRF 保護を確認するセキュリティテスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendSecurityTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void protectedPagesRedirectToLoginWhenUnauthenticated() throws Exception {
    List<String> protectedPaths =
        List.of(
            "/projects",
            "/projects/new",
            "/issues",
            "/issues/new",
            "/issues/bulk-new",
            "/issue-templates",
            "/issue-templates/new",
            "/time-entries");
    for (String path : protectedPaths) {
      mockMvc
          .perform(get(path))
          .andExpect(status().is3xxRedirection())
          .andExpect(redirectedUrl("/login"));
    }
  }

  @Test
  void backendUnauthorizedClearsSessionAndRedirectsToLogin() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "expired-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now()));

    when(apiClient.listProjects("expired-token"))
        .thenThrow(new BackendApiException(401, "Unauthorized"));

    mockMvc
        .perform(get("/projects").session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));

    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void loginRotatesSessionIdAndLogoutInvalidatesSession() throws Exception {
    MockHttpSession session = new MockHttpSession();
    String sessionIdBeforeLogin = session.getId();
    UserDto user =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now());
    when(apiClient.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("new-jwt-token", "Bearer", user));

    mockMvc
        .perform(
            post("/login")
                .with(csrf())
                .session(session)
                .param("username", "alice")
                .param("password", "Password123!"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"));

    assertThat(session.getId()).isNotEqualTo(sessionIdBeforeLogin);
    assertThat(session.getAttribute(SessionAuthHelper.SESSION_TOKEN_KEY))
        .isEqualTo("new-jwt-token");

    mockMvc
        .perform(post("/logout").with(csrf()).session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));

    assertThat(session.isInvalid()).isTrue();
  }

  @Test
  void htmlOutputEscapesScriptTagsToPreventXss() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "valid-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now()));

    String xssPayload = "<script>alert('xss')</script>";
    when(apiClient.listProjects("valid-token"))
        .thenReturn(
            List.of(
                new ProjectDto(
                    1L,
                    null,
                    "xss-test",
                    xssPayload,
                    "desc",
                    "ACTIVE",
                    true,
                    OffsetDateTime.now(),
                    OffsetDateTime.now())));

    mockMvc
        .perform(get("/projects").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(Matchers.not(Matchers.containsString(xssPayload))))
        .andExpect(content().string(Matchers.containsString("&lt;script&gt;")));
  }

  @Test
  void postRequestWithoutCsrfTokenIsForbidden() throws Exception {
    mockMvc
        .perform(post("/login").param("username", "alice").param("password", "password123"))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(post("/logout").with(csrf()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }
}
