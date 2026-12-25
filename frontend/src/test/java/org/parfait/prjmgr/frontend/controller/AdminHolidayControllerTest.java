package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HolidayDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HolidayRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.FrontendExceptionHandler;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** システム管理者向け祝日・休日管理画面（{@link AdminHolidayController}）の MockMvc テスト。 */
@WebMvcTest(AdminHolidayController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class, FrontendExceptionHandler.class})
class AdminHolidayControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void redirectsUnauthenticatedAndNonAdminUsers() throws Exception {
    mockMvc
        .perform(get("/admin/holidays"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));

    MockHttpSession normalSession = sessionWithUser(false);
    mockMvc
        .perform(get("/admin/holidays").session(normalSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"))
        .andExpect(flash().attributeExists("errorMessage"));
  }

  @Test
  void allowsAdminToListCreateUpdateAndDeleteHolidays() throws Exception {
    MockHttpSession adminSession = sessionWithUser(true);
    HolidayDto holiday =
        new HolidayDto(
            1L,
            LocalDate.of(2026, 12, 29),
            "年末休業",
            "COMPANY",
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.listHolidays("jwt-token", null)).thenReturn(List.of(holiday));
    when(apiClient.createHoliday(eq("jwt-token"), any(HolidayRequest.class))).thenReturn(holiday);
    when(apiClient.updateHoliday(eq("jwt-token"), eq(1L), any(HolidayRequest.class)))
        .thenReturn(holiday);

    mockMvc
        .perform(get("/admin/holidays").param("year", "2026").session(adminSession))
        .andExpect(status().isOk())
        .andExpect(view().name("admin/holidays"))
        .andExpect(content().string(containsString("年末休業")));

    verify(apiClient, never()).listHolidays("jwt-token", 2026);

    mockMvc
        .perform(
            post("/admin/holidays")
                .with(csrf())
                .param("holidayDate", "2026-12-29")
                .param("name", "年末休業")
                .param("holidayType", "COMPANY")
                .param("year", "2026")
                .session(adminSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/holidays?year=2026"))
        .andExpect(flash().attributeExists("successMessage"));

    mockMvc
        .perform(
            post("/admin/holidays/1/update")
                .with(csrf())
                .param("holidayDate", "2026-12-29")
                .param("name", "年末休業改")
                .param("holidayType", "COMPANY")
                .session(adminSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/holidays"))
        .andExpect(flash().attributeExists("successMessage"));

    mockMvc
        .perform(post("/admin/holidays/1/delete").with(csrf()).session(adminSession))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/holidays"))
        .andExpect(flash().attributeExists("successMessage"));

    verify(apiClient).deleteHoliday("jwt-token", 1L);
  }

  private MockHttpSession sessionWithUser(boolean admin) {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L,
            admin ? "admin" : "user",
            "test@example.com",
            admin ? "管理者" : "一般ユーザー",
            "ja",
            admin,
            true,
            OffsetDateTime.now()));
    return session;
  }
}
