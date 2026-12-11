package org.parfait.prjmgr.frontend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AddProjectRoleRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ChangePasswordRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRoleSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RoleSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UpdateProfileRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserProfileResponseDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** ユーザー情報変更画面コントローラ（{@link ProfileController}）のテスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class ProfileControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void unauthenticatedAccessRedirectsToLogin() throws Exception {
    mockMvc
        .perform(get("/profile"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void headerContainsProfileLinkAndEditFormRenders() throws Exception {
    UserDto user =
        new UserDto(
            2L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now());
    MockHttpSession session = authenticatedSession(user);
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of());
    when(apiClient.searchIssues("jwt-token", null, null, null, null, null, 0, 5))
        .thenReturn(new PageDto<>(List.of(), 0, 5, 0, 0));

    mockMvc
        .perform(get("/").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("href=\"/profile\"")))
        .andExpect(content().string(containsString("Alice (@alice)")));

    UserProfileResponseDto profile =
        new UserProfileResponseDto(
            user,
            List.of(
                new ProjectRoleSummaryDto(
                    1L,
                    "Sample Project",
                    "sample",
                    List.of(new RoleSummaryDto(2L, "開発者", 2)),
                    List.of(new RoleSummaryDto(3L, "報告者", 3)))));
    when(apiClient.getUserProfile("jwt-token")).thenReturn(profile);

    mockMvc
        .perform(get("/profile").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("profile/edit"))
        .andExpect(model().attributeExists("profile"))
        .andExpect(content().string(containsString("Sample Project")))
        .andExpect(content().string(containsString("報告者")));
  }

  @Test
  void updateProfileUpdatesSessionAndDemotesAdmin() throws Exception {
    UserDto adminUser =
        new UserDto(
            1L, "admin", "admin@example.com", "Admin", "ja", true, true, OffsetDateTime.now());
    UserDto updatedUser =
        new UserDto(
            1L,
            "admin",
            "admin-new@example.com",
            "Admin Updated",
            "en",
            false,
            true,
            OffsetDateTime.now());
    MockHttpSession session = authenticatedSession(adminUser);

    when(apiClient.updateProfile(
            eq("jwt-token"),
            eq(new UpdateProfileRequest("Admin Updated", "admin-new@example.com", "en", false))))
        .thenReturn(updatedUser);

    mockMvc
        .perform(
            post("/profile")
                .with(csrf())
                .session(session)
                .param("displayName", "Admin Updated")
                .param("email", "admin-new@example.com")
                .param("language", "en")
                .param("admin", "false"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/profile"))
        .andExpect(flash().attributeExists("successMessage"));

    UserDto sessionUser = (UserDto) session.getAttribute(SessionAuthHelper.SESSION_USER_KEY);
    assertThat(sessionUser.displayName()).isEqualTo("Admin Updated");
    assertThat(sessionUser.admin()).isFalse();
  }

  @Test
  void changePasswordKeepsSessionAndHandlesErrors() throws Exception {
    UserDto user =
        new UserDto(
            2L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now());
    MockHttpSession session = authenticatedSession(user);

    mockMvc
        .perform(
            post("/profile/password")
                .with(csrf())
                .session(session)
                .param("currentPassword", "oldpass123")
                .param("newPassword", "newpass123")
                .param("confirmPassword", "newpass123"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/profile"))
        .andExpect(flash().attributeExists("successMessage"));

    verify(apiClient)
        .changePassword(
            eq("jwt-token"),
            eq(new ChangePasswordRequest("oldpass123", "newpass123", "newpass123")));
    assertThat(session.getAttribute(SessionAuthHelper.SESSION_TOKEN_KEY)).isEqualTo("jwt-token");

    when(apiClient.addMyProjectRole(eq("jwt-token"), eq(1L), eq(new AddProjectRoleRequest(99L))))
        .thenThrow(new BackendApiException(403, "上位ロールは追加できません"));

    mockMvc
        .perform(
            post("/profile/projects/1/roles").with(csrf()).session(session).param("roleId", "99"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/profile"))
        .andExpect(flash().attribute("errorMessage", "上位ロールは追加できません"));
  }

  @Test
  void addProjectRoleRedirectsWithSuccessMessage() throws Exception {
    UserDto user =
        new UserDto(
            2L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now());
    MockHttpSession session = authenticatedSession(user);
    when(apiClient.addMyProjectRole(eq("jwt-token"), eq(1L), eq(new AddProjectRoleRequest(3L))))
        .thenReturn(
            new ProjectRoleSummaryDto(
                1L,
                "Sample Project",
                "sample",
                List.of(new RoleSummaryDto(2L, "開発者", 2), new RoleSummaryDto(3L, "報告者", 3)),
                List.of()));

    mockMvc
        .perform(
            post("/profile/projects/1/roles").with(csrf()).session(session).param("roleId", "3"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/profile"))
        .andExpect(flash().attributeExists("successMessage"));
  }

  private MockHttpSession authenticatedSession(UserDto user) {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, user);
    return session;
  }
}
