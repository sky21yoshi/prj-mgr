package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.dto.AuthResponse;
import org.parfait.prjmgr.backend.dto.RegisterRequest;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** 初回登録ユーザーのシステム管理者自動付与および {@code GET /api/health} の {@code hasUsers} 統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(
    properties =
        "spring.datasource.url=jdbc:h2:mem:prjmgr_bootstrap_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class InitialAdminBootstrapTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private AuthService authService;
  @Autowired private PasswordEncoder passwordEncoder;

  @BeforeEach
  void cleanUsers() {
    userRepository.deleteAll();
  }

  @Test
  void firstUserBecomesAdminAndSecondUserIsRegularAndHealthHasUsersUpdates() throws Exception {
    // ユーザー 0 件時: GET /api/health は hasUsers=false
    mockMvc
        .perform(get("/api/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.hasUsers").value(false));

    // 1 人目登録: システム管理者 (admin=true) として作成される
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        registerPayload("firstadmin", "firstadmin@example.com", "初回管理者"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.user.admin").value(true));

    // ユーザー 1 件以上時: GET /api/health は hasUsers=true
    mockMvc
        .perform(get("/api/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.hasUsers").value(true));

    // 2 人目登録: 一般ユーザー (admin=false) として作成される
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        registerPayload("seconduser", "seconduser@example.com", "一般ユーザー"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.user.admin").value(false));
  }

  @Test
  void inactiveExistingUserStillCountsAsHasUsersAndPreventsAdminElevation() throws Exception {
    User inactive = new User();
    inactive.setUsername("disableduser");
    inactive.setEmail("disabled@example.com");
    inactive.setPasswordHash(passwordEncoder.encode("Password123!"));
    inactive.setDisplayName("無効ユーザー");
    inactive.setLanguage("ja");
    inactive.setAdmin(false);
    inactive.setActive(false);
    userRepository.saveAndFlush(inactive);

    mockMvc
        .perform(get("/api/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.hasUsers").value(true));

    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        registerPayload("nextuser", "nextuser@example.com", "後続ユーザー"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.user.admin").value(false));
  }

  @Test
  void concurrentFirstRegistrationsGrantAdminToExactlyOneUser() throws Exception {
    int threads = 5;
    ExecutorService executor = Executors.newFixedThreadPool(threads);
    CountDownLatch ready = new CountDownLatch(threads);
    CountDownLatch start = new CountDownLatch(1);
    List<Future<AuthResponse>> futures = new ArrayList<>();

    try {
      for (int i = 0; i < threads; i++) {
        int index = i;
        Callable<AuthResponse> task =
            () -> {
              ready.countDown();
              start.await();
              return authService.register(
                  new RegisterRequest(
                      "concurrent" + index,
                      "concurrent" + index + "@example.com",
                      "Password123!",
                      "同時登録" + index,
                      "ja"));
            };
        futures.add(executor.submit(task));
      }
      ready.await();
      start.countDown();

      List<AuthResponse> responses = new ArrayList<>();
      for (Future<AuthResponse> future : futures) {
        responses.add(future.get());
      }

      long adminCount = responses.stream().filter(r -> r.user().admin()).count();
      long regularCount = responses.stream().filter(r -> !r.user().admin()).count();
      assertThat(adminCount).isEqualTo(1L);
      assertThat(regularCount).isEqualTo(threads - 1L);
    } finally {
      executor.shutdownNow();
    }
  }

  private Map<String, Object> registerPayload(String username, String email, String displayName) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("username", username);
    body.put("email", email);
    body.put("password", "Password123!");
    body.put("displayName", displayName);
    body.put("language", "ja");
    return body;
  }
}
