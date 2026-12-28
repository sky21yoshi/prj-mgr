package org.parfait.prjmgr.backend;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.security.JwtTokenProvider;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

/** Backend の {@code Accept-Language} に応じた日英メッセージ切替を検証する統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BackendI18nIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository statusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private PasswordEncoder passwordEncoder;
  @Autowired private JwtTokenProvider jwtTokenProvider;

  @Test
  void validationErrorSwitchesBetweenJapaneseAndEnglish() throws Exception {
    String emptyBody = objectMapper.writeValueAsString(Map.of("username", "", "password", ""));

    mockMvc
        .perform(
            post("/api/auth/login")
                .header(HttpHeaders.ACCEPT_LANGUAGE, "ja")
                .contentType(MediaType.APPLICATION_JSON)
                .content(emptyBody))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("入力内容に誤りがあります"))
        .andExpect(
            jsonPath("$.details[0]")
                .value(org.hamcrest.Matchers.anyOf(containsString("必須"), containsString("入力"))));

    mockMvc
        .perform(
            post("/api/auth/login")
                .header(HttpHeaders.ACCEPT_LANGUAGE, "en")
                .contentType(MediaType.APPLICATION_JSON)
                .content(emptyBody))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Validation failed."))
        .andExpect(jsonPath("$.details[0]").value(containsString("required")));
  }

  @Test
  void badCredentialsRespectsAcceptLanguageAndDefaultsToJapaneseForUnsupportedLocale()
      throws Exception {
    String body =
        objectMapper.writeValueAsString(
            Map.of("username", "nonexistent_i18n_user", "password", "wrongpass"));

    mockMvc
        .perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isUnauthorized())
        .andExpect(
            jsonPath("$.message")
                .value(
                    MessageResolver.defaultInstance()
                        .get("error.auth.badCredentials", Locale.JAPANESE)));

    mockMvc
        .perform(
            post("/api/auth/login")
                .header(HttpHeaders.ACCEPT_LANGUAGE, "en")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isUnauthorized())
        .andExpect(
            jsonPath("$.message")
                .value(
                    MessageResolver.defaultInstance()
                        .get("error.auth.badCredentials", Locale.ENGLISH)));

    mockMvc
        .perform(
            post("/api/auth/login")
                .header(HttpHeaders.ACCEPT_LANGUAGE, "fr")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isUnauthorized())
        .andExpect(
            jsonPath("$.message")
                .value(
                    MessageResolver.defaultInstance()
                        .get("error.auth.badCredentials", Locale.JAPANESE)));
  }

  @Test
  void activityAndJournalAndDomainErrorsSwitchViaHttpAcceptLanguage() throws Exception {
    User admin = new User();
    admin.setUsername("i18n_http_admin");
    admin.setEmail("i18n_http_admin@example.com");
    admin.setDisplayName("I18n Admin");
    admin.setPasswordHash(passwordEncoder.encode("password123"));
    admin.setLanguage("ja");
    admin.setAdmin(true);
    admin.setActive(true);
    admin = userRepository.save(admin);

    String token = jwtTokenProvider.generateToken(new UserPrincipal(admin));
    String bearer = "Bearer " + token;

    // プロジェクト作成
    MvcResult projectResult =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "identifier",
                                "i18n-http-prj",
                                "name",
                                "I18n Test Project",
                                "publicProject",
                                true))))
            .andExpect(status().isCreated())
            .andReturn();
    long projectId =
        objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();

    Long trackerId = trackerRepository.findAll().get(0).getId();
    Long statusId = statusRepository.findAll().get(0).getId();
    Long priorityId = priorityRepository.findAll().get(0).getId();

    // チケット作成
    Map<String, Object> issueBody = new LinkedHashMap<>();
    issueBody.put("projectId", projectId);
    issueBody.put("trackerId", trackerId);
    issueBody.put("statusId", statusId);
    issueBody.put("priorityId", priorityId);
    issueBody.put("subject", "Initial Subject");

    MvcResult issueResult =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(issueBody)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode createdIssue = objectMapper.readTree(issueResult.getResponse().getContentAsString());
    long issueId = createdIssue.get("id").asLong();

    // チケット更新後、GET /api/issues/{id}/journals の displayDetails が Accept-Language で日英切替すること
    issueBody.put("subject", "Updated Subject");
    mockMvc
        .perform(
            put("/api/issues/{id}", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(issueBody)))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/issues/{id}/journals", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "ja"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].displayDetails[0]").value(containsString("題名")));

    mockMvc
        .perform(
            get("/api/issues/{id}/journals", issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].displayDetails[0]").value(containsString("Subject")));

    // GET /api/activities で Accept-Language: ja / en に応じて活動種別ラベルが切り替わること
    mockMvc
        .perform(
            get("/api/activities")
                .param("projectId", String.valueOf(projectId))
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "ja"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].eventTypeLabel", hasItem("チケット起票")))
        .andExpect(jsonPath("$.items[*].eventTypeLabel", hasItem("更新・コメント")));

    mockMvc
        .perform(
            get("/api/activities")
                .param("projectId", String.valueOf(projectId))
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items[*].eventTypeLabel", hasItem("Issue Created")))
        .andExpect(jsonPath("$.items[*].eventTypeLabel", hasItem("Updated / Comment")));

    // 業務エラー応答も Accept-Language で切り替わり、大きな ID がカンマなしで出力されること
    mockMvc
        .perform(
            get("/api/issues/999999")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "ja"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("チケットが見つかりません: 999999"));

    mockMvc
        .perform(
            get("/api/issues/999999")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Issue not found: 999999"));
  }
}
