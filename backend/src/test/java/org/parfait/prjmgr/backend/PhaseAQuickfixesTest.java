package org.parfait.prjmgr.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Phase A 即時修正（SEC-H2: Pageable ソート列検証、BUG-M1: Spring MVC 標準 4xx 例外処理）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class PhaseAQuickfixesTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;

  @Test
  void rejectsDisallowedSortPropertiesAndAllowsWhitelistedProperties() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndGetToken("pa_sort_" + suffix);

    // SEC-H2: 許可外の関連列・機密列ソートは 400 で拒否されること
    mockMvc
        .perform(
            get("/api/issues")
                .param("sort", "author.passwordHash,asc")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    mockMvc
        .perform(
            get("/api/time-entries")
                .param("sort", "user.passwordHash,asc")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    // 許可済みソートキーは 200 OK で取得できること
    mockMvc
        .perform(
            get("/api/issues")
                .param("sort", "createdAt,desc")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/time-entries")
                .param("sort", "spentOn,desc")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk());
  }

  @Test
  void mapsStandardSpringMvc4xxExceptionsToUnifiedErrorResponse() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndGetToken("pa_4xx_" + suffix);

    // BUG-M1: 405 Method Not Allowed
    mockMvc
        .perform(delete("/api/health").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.status").value(405));

    // BUG-M1: 415 Unsupported Media Type
    mockMvc
        .perform(post("/api/auth/login").contentType(MediaType.TEXT_PLAIN).content("hello"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.status").value(415));

    // BUG-M1: 404 Not Found（存在しないエンドポイント）
    mockMvc
        .perform(
            get("/api/nonexistent-endpoint-test")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.status").value(404));
  }

  private String registerAndGetToken(String username) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "username",
                                username,
                                "email",
                                username + "@example.com",
                                "password",
                                "Password123!",
                                "displayName",
                                username))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper
        .readTree(res.getResponse().getContentAsString())
        .get("accessToken")
        .asText();
  }
}
