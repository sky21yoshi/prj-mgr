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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GroupMemberDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.GroupRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserGroupDto;
import org.parfait.prjmgr.frontend.web.FrontendExceptionHandler;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** {@link AdminGroupController} の単体テスト。 */
@WebMvcTest(AdminGroupController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, FrontendExceptionHandler.class})
class AdminGroupControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void redirectsUnauthenticatedAndNonAdminUsers() throws Exception {
    mockMvc
        .perform(get("/admin/groups"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));

    mockMvc
        .perform(get("/admin/groups").session(userSession(false)))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"))
        .andExpect(flash().attributeExists("errorMessage"));
  }

  @Test
  void rendersGroupsWithFilteredActiveNonMemberCandidatesAndSupportsCrud() throws Exception {
    OffsetDateTime now = OffsetDateTime.now();
    GroupMemberDto existingMember = new GroupMemberDto(2L, "taro", "山田 太郎", true);
    UserGroupDto group =
        new UserGroupDto(10L, "開発チーム", "プロダクト開発担当", now, now, List.of(existingMember));
    UserDto uAdmin = new UserDto(1L, "admin", "admin@example.com", "管理者", "ja", true, true, now);
    UserDto uTaro = new UserDto(2L, "taro", "taro@example.com", "山田 太郎", "ja", false, true, now);
    UserDto uHanako =
        new UserDto(3L, "hanako", "hanako@example.com", "佐藤 花子", "ja", false, true, now);
    UserDto uInactive =
        new UserDto(4L, "old", "old@example.com", "無効ユーザー", "ja", false, false, now);

    when(apiClient.listGroups("admin-token")).thenReturn(List.of(group));
    when(apiClient.listUsers("admin-token")).thenReturn(List.of(uAdmin, uTaro, uHanako, uInactive));

    mockMvc
        .perform(get("/admin/groups").session(userSession(true)))
        .andExpect(status().isOk())
        .andExpect(view().name("admin/groups"))
        .andExpect(content().string(containsString("開発チーム")))
        .andExpect(content().string(containsString("山田 太郎")))
        .andExpect(content().string(containsString("佐藤 花子 (@hanako)")))
        .andExpect(content().string(not(containsString("無効ユーザー"))));

    mockMvc
        .perform(
            post("/admin/groups")
                .with(csrf())
                .param("name", "QAチーム")
                .param("description", "品質保証")
                .session(userSession(true)))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/groups"))
        .andExpect(flash().attributeExists("successMessage"));
    verify(apiClient).createGroup(eq("admin-token"), any(GroupRequest.class));

    mockMvc
        .perform(
            post("/admin/groups/10/update")
                .with(csrf())
                .param("name", "開発チーム改")
                .param("description", "説明更新")
                .session(userSession(true)))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/groups"));
    verify(apiClient).updateGroup(eq("admin-token"), eq(10L), any(GroupRequest.class));

    mockMvc
        .perform(
            post("/admin/groups/10/members")
                .with(csrf())
                .param("userId", "3")
                .session(userSession(true)))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/groups"));
    verify(apiClient).addGroupMember("admin-token", 10L, 3L);

    mockMvc
        .perform(post("/admin/groups/10/members/2/delete").with(csrf()).session(userSession(true)))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/groups"));
    verify(apiClient).removeGroupMember("admin-token", 10L, 2L);

    mockMvc
        .perform(post("/admin/groups/10/delete").with(csrf()).session(userSession(true)))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/groups"));
    verify(apiClient).deleteGroup("admin-token", 10L);
  }

  private MockHttpSession userSession(boolean admin) {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, admin ? "admin-token" : "user-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L,
            admin ? "admin" : "member",
            "user@example.com",
            admin ? "管理者" : "一般ユーザー",
            "ja",
            admin,
            true,
            OffsetDateTime.now()));
    return session;
  }
}
