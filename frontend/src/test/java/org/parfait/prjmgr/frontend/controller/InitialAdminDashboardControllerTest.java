package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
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
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** ダッシュボード・共通ヘッダー・ログイン・新規登録画面における登録済みユーザー有無に応じた表示制御テスト。 */
@WebMvcTest({HomeController.class, AuthController.class})
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class})
class InitialAdminDashboardControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void showsRegistrationLinksAndInitialAdminNoticeWhenNoUsersExist() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", false));

    // ダッシュボード: 本文・ヘッダーの登録ボタンと案内文言が表示される
    mockMvc
        .perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(view().name("index"))
        .andExpect(content().string(containsString("ログインまたは新規登録を行ってください。")))
        .andExpect(content().string(containsString("新規ユーザー登録")))
        .andExpect(content().string(containsString("href=\"/register\"")));

    // ログイン画面: ヘッダー・フォーム内の登録リンクが表示される
    mockMvc
        .perform(get("/login"))
        .andExpect(status().isOk())
        .andExpect(view().name("auth/login"))
        .andExpect(content().string(containsString("アカウントをお持ちでない方はこちら")))
        .andExpect(content().string(containsString("href=\"/register\"")));

    // 新規登録画面: 初回システム管理者案内が表示される
    mockMvc
        .perform(get("/register"))
        .andExpect(status().isOk())
        .andExpect(view().name("auth/register"))
        .andExpect(content().string(containsString("最初の登録ユーザーはシステム管理者として登録されます。")));
  }

  @Test
  void hidesAllRegistrationLinksWhenUsersExistButAllowsDirectRegisterAccess() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));

    // ダッシュボード: 本文・ヘッダーともに登録ボタン非表示・案内文言整合
    mockMvc
        .perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(view().name("index"))
        .andExpect(content().string(containsString("ログインを行ってください。")))
        .andExpect(content().string(not(containsString("新規ユーザー登録"))))
        .andExpect(content().string(not(containsString("href=\"/register\""))));

    // ログイン画面: ヘッダー・フォーム内ともに登録リンク非表示
    mockMvc
        .perform(get("/login"))
        .andExpect(status().isOk())
        .andExpect(view().name("auth/login"))
        .andExpect(content().string(not(containsString("アカウントをお持ちでない方はこちら"))))
        .andExpect(content().string(not(containsString("href=\"/register\""))));

    // 新規登録画面: 直接アクセス自体は許可され、初回管理者案内は表示されない
    mockMvc
        .perform(get("/register"))
        .andExpect(status().isOk())
        .andExpect(view().name("auth/register"))
        .andExpect(content().string(containsString("新規ユーザー登録")))
        .andExpect(content().string(not(containsString("最初の登録ユーザーはシステム管理者として登録されます。"))));
  }

  @Test
  void hidesRegistrationLinksSafelyWhenBackendIsDown() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("DOWN", true));

    mockMvc
        .perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(view().name("index"))
        .andExpect(content().string(containsString("DOWN")))
        .andExpect(content().string(not(containsString("新規ユーザー登録"))))
        .andExpect(content().string(not(containsString("href=\"/register\""))));
  }

  @Test
  void registerPostShowsDistinctCompletionMessageForInitialAdminAndRegularUser() throws Exception {
    UserDto adminUser =
        new UserDto(
            1L, "admin1", "admin1@example.com", "初回管理者", "ja", true, true, OffsetDateTime.now());
    when(apiClient.register(any())).thenReturn(new AuthResponse("jwt-admin", "Bearer", adminUser));

    mockMvc
        .perform(
            post("/register")
                .with(csrf())
                .param("username", "admin1")
                .param("email", "admin1@example.com")
                .param("displayName", "初回管理者")
                .param("password", "Password123!"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"))
        .andExpect(flash().attribute("successMessage", "システム管理者としてユーザー登録が完了しました。"));

    UserDto regularUser =
        new UserDto(
            2L, "user2", "user2@example.com", "一般ユーザー", "ja", false, true, OffsetDateTime.now());
    when(apiClient.register(any())).thenReturn(new AuthResponse("jwt-user", "Bearer", regularUser));

    mockMvc
        .perform(
            post("/register")
                .with(csrf())
                .param("username", "user2")
                .param("email", "user2@example.com")
                .param("displayName", "一般ユーザー")
                .param("password", "Password123!"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"))
        .andExpect(flash().attribute("successMessage", "ユーザー登録が完了しました。"));
  }
}
