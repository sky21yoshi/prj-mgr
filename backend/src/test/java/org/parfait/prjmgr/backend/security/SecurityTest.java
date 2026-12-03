package org.parfait.prjmgr.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** バックエンドの認証・トークン検証・機密情報保護・入力検証を確認するセキュリティテスト。 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class SecurityTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private RoleRepository roleRepository;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  @Test
  void protectedEndpointsRejectUnauthenticatedRequests() throws Exception {
    mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/masters")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/issues")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/time-entries")).andExpect(status().isUnauthorized());
  }

  @Test
  void tamperedOrMalformedJwtIsRejected() throws Exception {
    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
        .andExpect(status().isUnauthorized());

    String expiredPayload =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(
                objectMapper
                    .writeValueAsString(
                        Map.of("sub", "alice", "exp", Instant.now().getEpochSecond() - 60))
                    .getBytes(StandardCharsets.UTF_8));
    String header =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
    mockMvc
        .perform(
            get("/api/projects")
                .header(
                    HttpHeaders.AUTHORIZATION, "Bearer " + header + "." + expiredPayload + ".sig"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void passwordIsHashedAndAuthPayloadsAreMaskedInLogs(CapturedOutput output) throws Exception {
    String rawPassword = "SuperSecretPassword123";
    String registerBody =
        objectMapper.writeValueAsString(
            Map.of(
                "username", "secuser1",
                "email", "secuser1@example.com",
                "password", rawPassword,
                "displayName", "Security User"));

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(registerBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
            .andExpect(jsonPath("$.user.password").doesNotExist())
            .andReturn();

    String token =
        objectMapper
            .readTree(result.getResponse().getContentAsString())
            .get("accessToken")
            .asText();

    User saved = userRepository.findByUsername("secuser1").orElseThrow();
    assertThat(saved.getPasswordHash()).isNotEqualTo(rawPassword);
    assertThat(saved.getPasswordHash()).startsWith("$2");

    assertThat(output.getOut()).doesNotContain(rawPassword);
    assertThat(output.getOut()).doesNotContain(token);
  }

  @Test
  void inactiveUserCannotAccessProtectedEndpointWithExistingToken() throws Exception {
    String registerBody =
        objectMapper.writeValueAsString(
            Map.of(
                "username", "secuser2",
                "email", "secuser2@example.com",
                "password", "Password123!",
                "displayName", "Inactive User"));

    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(registerBody))
            .andExpect(status().isCreated())
            .andReturn();

    String token =
        objectMapper
            .readTree(result.getResponse().getContentAsString())
            .get("accessToken")
            .asText();

    User user = userRepository.findByUsername("secuser2").orElseThrow();
    user.setActive(false);
    userRepository.save(user);

    mockMvc
        .perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void loginWithWrongPasswordOrUnknownUserReturnsUnifiedErrorMessage() throws Exception {
    registerAndGetToken("loginerr1", "loginerr1@example.com");

    String wrongPasswordBody =
        objectMapper.writeValueAsString(
            Map.of("username", "loginerr1", "password", "WrongPassword!"));
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(wrongPasswordBody))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("ユーザー名またはパスワードが違います。"));

    String unknownUserBody =
        objectMapper.writeValueAsString(
            Map.of("username", "unknown-user-xyz", "password", "Password123!"));
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(unknownUserBody))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("ユーザー名またはパスワードが違います。"));
  }

  @Test
  void nonMemberAndUnauthorizedRolesAreForbiddenFromIdorAccess() throws Exception {
    ensureMastersExist();
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    String ownerToken = registerAndGetToken("owner1", "owner1@example.com");
    String outsiderToken = registerAndGetToken("outsider1", "outsider1@example.com");
    String viewerToken = registerAndGetToken("viewer1", "viewer1@example.com");
    long viewerUserId = userRepository.findByUsername("viewer1").orElseThrow().getId();

    String privatePrjBody =
        objectMapper.writeValueAsString(
            Map.of(
                "identifier", "private-prj",
                "name", "Private Project",
                "publicProject", false));
    MvcResult prjRes =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(privatePrjBody))
            .andExpect(status().isCreated())
            .andReturn();
    long projectId =
        objectMapper.readTree(prjRes.getResponse().getContentAsString()).get("id").asLong();

    mockMvc
        .perform(
            get("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                    "/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isForbidden());

    Role viewerRole =
        roleRepository
            .findByName("閲覧者")
            .orElseGet(
                () -> {
                  Role r = new Role();
                  r.setName("閲覧者");
                  r.setPermissions(java.util.List.of("ISSUE_VIEW"));
                  return roleRepository.save(r);
                });

    String addViewerBody =
        objectMapper.writeValueAsString(
            Map.of("userId", viewerUserId, "roleIds", java.util.List.of(viewerRole.getId())));
    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                    "/api/projects/" + projectId + "/members")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(addViewerBody))
        .andExpect(status().isOk());

    mockMvc
        .perform(
            get("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerToken))
        .andExpect(status().isOk());

    String issueBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId", projectId,
                "trackerId", trackerId,
                "statusId", statusId,
                "priorityId", priorityId,
                "subject", "権限のない起票テスト"));
    mockMvc
        .perform(
            post("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(issueBody))
        .andExpect(status().isForbidden());
  }

  private String registerAndGetToken(String username, String email) throws Exception {
    String body =
        objectMapper.writeValueAsString(
            Map.of(
                "username", username,
                "email", email,
                "password", "Password123!",
                "displayName", username));
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper
        .readTree(res.getResponse().getContentAsString())
        .get("accessToken")
        .asText();
  }

  private void ensureMastersExist() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      trackerRepository.save(t);
    }
    if (issueStatusRepository.count() == 0) {
      IssueStatus s = new IssueStatus();
      s.setName("新規");
      issueStatusRepository.save(s);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      priorityRepository.save(p);
    }
  }
}
