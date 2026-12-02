package org.parfait.prjmgr.frontend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** フロントエンドの認証リダイレクトおよび画面表示の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendControllersTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void unauthenticatedProjectsRedirectsToLogin() throws Exception {
    mockMvc
        .perform(get("/projects"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void loginAndViewProjectsSucceeds() throws Exception {
    UserDto user =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now());
    AuthResponse auth = new AuthResponse("dummy-jwt-token", "Bearer", user);
    when(apiClient.login(any())).thenReturn(auth);
    when(apiClient.listProjects("dummy-jwt-token"))
        .thenReturn(
            List.of(
                new ProjectDto(
                    1L,
                    null,
                    "prj-alpha",
                    "Alpha Project",
                    "説明",
                    "ACTIVE",
                    true,
                    OffsetDateTime.now(),
                    OffsetDateTime.now())));

    MockHttpSession session = new MockHttpSession();
    mockMvc
        .perform(
            post("/login")
                .with(csrf())
                .session(session)
                .param("username", "alice")
                .param("password", "password123"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"));

    mockMvc
        .perform(get("/projects").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("projects/list"))
        .andExpect(model().attributeExists("projects"))
        .andExpect(
            model()
                .attribute(
                    "currentUser", session.getAttribute(SessionAuthHelper.SESSION_USER_KEY)));
  }
}
