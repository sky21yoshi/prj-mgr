package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** 祝日・休日マスタ API（{@code /api/holidays}）の認可・CRUD・重複制御統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class HolidayControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;

  @Test
  void enforcesAuthAdminCrudConflictAndNotFound() throws Exception {
    // 未認証は 401
    mockMvc.perform(get("/api/holidays")).andExpect(status().isUnauthorized());

    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String adminUsername = "hol_admin_" + suffix;
    String userUsername = "hol_user_" + suffix;
    String adminToken = register(adminUsername);
    String userToken = register(userUsername);

    // テスト環境で既にユーザーが存在する場合でも確実に管理者フラグを付与する
    User adminUser = userRepository.findByUsername(adminUsername).orElseThrow();
    adminUser.setAdmin(true);
    userRepository.save(adminUser);

    User normalUser = userRepository.findByUsername(userUsername).orElseThrow();
    normalUser.setAdmin(false);
    userRepository.save(normalUser);

    // 一般ユーザーは変更系が 403 Forbidden
    Map<String, Object> createReq =
        Map.of("holidayDate", "2029-12-29", "name", "年末休業", "holidayType", "COMPANY");
    mockMvc
        .perform(
            post("/api/holidays")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createReq)))
        .andExpect(status().isForbidden());

    // 管理者は新規登録 201 Created
    MvcResult createRes =
        mockMvc
            .perform(
                post("/api/holidays")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(createReq)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.holidayDate").value("2029-12-29"))
            .andExpect(jsonPath("$.name").value("年末休業"))
            .andExpect(jsonPath("$.holidayType").value("COMPANY"))
            .andReturn();
    long id =
        objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

    // 同一日付の重複登録は 409 Conflict
    mockMvc
        .perform(
            post("/api/holidays")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createReq)))
        .andExpect(status().isConflict());

    // 一般ユーザーでも一覧取得（年絞り込み）は 200 OK
    mockMvc
        .perform(
            get("/api/holidays")
                .param("year", "2029")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(id));

    // 管理者は更新 200 OK
    Map<String, Object> updateReq =
        Map.of("holidayDate", "2029-12-30", "name", "年末特別休業", "holidayType", "OTHER");
    mockMvc
        .perform(
            put("/api/holidays/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateReq)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.holidayDate").value("2029-12-30"))
        .andExpect(jsonPath("$.name").value("年末特別休業"))
        .andExpect(jsonPath("$.holidayType").value("OTHER"));

    // 存在しない ID の更新は 404 Not Found
    mockMvc
        .perform(
            put("/api/holidays/99999999")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateReq)))
        .andExpect(status().isNotFound());

    // 管理者は削除 204 No Content
    mockMvc
        .perform(
            delete("/api/holidays/{id}", id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
        .andExpect(status().isNoContent());

    MvcResult afterDelete =
        mockMvc
            .perform(
                get("/api/holidays")
                    .param("year", "2029")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(afterDelete.getResponse().getContentAsString()).size())
        .isEqualTo(0);
  }

  private String register(String username) throws Exception {
    Map<String, Object> req =
        Map.of(
            "username",
            username,
            "email",
            username + "@example.com",
            "password",
            "Password123!",
            "displayName",
            username);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper
        .readTree(res.getResponse().getContentAsString())
        .get("accessToken")
        .asText();
  }
}
