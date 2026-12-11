package org.parfait.prjmgr.frontend.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** {@link HomeController} の単体テスト。 */
@WebMvcTest(HomeController.class)
@Import({SessionAuthHelper.class, FrontendSecurityConfig.class})
class HomeControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void indexRendersHomePage() throws Exception {
    when(apiClient.getHealthStatus()).thenReturn(new HealthStatusDto("UP", true));

    mockMvc
        .perform(get("/"))
        .andExpect(status().isOk())
        .andExpect(view().name("index"))
        .andExpect(model().attribute("appName", "prj-mgr"))
        .andExpect(model().attribute("backendStatus", "UP"))
        .andExpect(model().attribute("hasUsers", true));
  }
}
