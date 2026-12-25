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
  void deletedUserTokenReturnsUnauthorizedAndDoesNotBreakPublicEndpoints() throws Exception {
    String token = registerAndGetToken("deleteduser1", "deleteduser1@example.com");
    User user = userRepository.findByUsername("deleteduser1").orElseThrow();
    userRepository.delete(user);

    mockMvc
        .perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/projects").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/health").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isOk());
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
  void adminCanResetActiveUserPasswordAndRejectsUnauthorizedOrInvalidTargets(CapturedOutput output)
      throws Exception {
    String admin1Token = registerAndGetToken("resetadmin1", "resetadmin1@example.com");
    registerAndGetToken("resetadmin2", "resetadmin2@example.com");
    String normalToken = registerAndGetToken("resettarget1", "resettarget1@example.com");
    registerAndGetToken("resetinactive1", "resetinactive1@example.com");

    User admin1 = userRepository.findByUsername("resetadmin1").orElseThrow();
    admin1.setAdmin(true);
    userRepository.save(admin1);

    User admin2 = userRepository.findByUsername("resetadmin2").orElseThrow();
    admin2.setAdmin(true);
    userRepository.save(admin2);

    User target = userRepository.findByUsername("resettarget1").orElseThrow();
    User inactive = userRepository.findByUsername("resetinactive1").orElseThrow();
    inactive.setActive(false);
    userRepository.save(inactive);

    // 管理者が有効な一般ユーザーのパスワードを初期化できること
    MvcResult resetResult =
        mockMvc
            .perform(
                post("/api/users/" + target.getId() + "/reset-password")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin1Token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value(target.getId()))
            .andExpect(jsonPath("$.username").value("resettarget1"))
            .andExpect(jsonPath("$.temporaryPassword").isNotEmpty())
            .andReturn();

    String tempPassword =
        objectMapper
            .readTree(resetResult.getResponse().getContentAsString())
            .get("temporaryPassword")
            .asText();
    assertThat(tempPassword.length()).isGreaterThanOrEqualTo(12);
    // 平文の一時パスワードがログへ出力されていないことを検証
    assertThat(output.getOut()).doesNotContain(tempPassword);

    // 旧パスワードではログインできず、新一時パスワードでログインできること
    String oldLoginBody =
        objectMapper.writeValueAsString(
            Map.of("username", "resettarget1", "password", "Password123!"));
    mockMvc
        .perform(
            post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(oldLoginBody))
        .andExpect(status().isUnauthorized());

    String newLoginBody =
        objectMapper.writeValueAsString(
            Map.of("username", "resettarget1", "password", tempPassword));
    mockMvc
        .perform(
            post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(newLoginBody))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty());

    // 他の有効な管理者ユーザーのパスワードも初期化できること
    mockMvc
        .perform(
            post("/api/users/" + admin2.getId() + "/reset-password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin1Token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value("resetadmin2"));

    // 非管理者は 403、未認証は 401 で拒否されること
    mockMvc
        .perform(
            post("/api/users/" + admin2.getId() + "/reset-password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(post("/api/users/" + target.getId() + "/reset-password"))
        .andExpect(status().isUnauthorized());

    // 管理者本人・非アクティブユーザーは 400、存在しないユーザーは 404 となること
    mockMvc
        .perform(
            post("/api/users/" + admin1.getId() + "/reset-password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin1Token))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            post("/api/users/" + inactive.getId() + "/reset-password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin1Token))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            post("/api/users/999999/reset-password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin1Token))
        .andExpect(status().isNotFound());
  }

  @Test
  void issueTemplateAndBulkCreateRespectPermissionsAndScope() throws Exception {
    ensureMastersExist();
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    String sysAdminToken = "Bearer " + registerAndGetToken("tpladmin", "tpladmin@example.com");
    User sysAdmin = userRepository.findByUsername("tpladmin").orElseThrow();
    sysAdmin.setAdmin(true);
    userRepository.save(sysAdmin);

    String normalToken = "Bearer " + registerAndGetToken("tpluser", "tpluser@example.com");

    MvcResult prjARes =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, sysAdminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("identifier", "tpl-prj-a", "name", "Template Prj A"))))
            .andExpect(status().isCreated())
            .andReturn();
    long prjAId =
        objectMapper.readTree(prjARes.getResponse().getContentAsString()).get("id").asLong();

    MvcResult prjBRes =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, sysAdminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("identifier", "tpl-prj-b", "name", "Template Prj B"))))
            .andExpect(status().isCreated())
            .andReturn();
    long prjBId =
        objectMapper.readTree(prjBRes.getResponse().getContentAsString()).get("id").asLong();

    String globalTemplateBody =
        objectMapper.writeValueAsString(
            Map.of(
                "name",
                "共通テンプレート",
                "active",
                true,
                "items",
                java.util.List.of(
                    Map.of(
                        "trackerId", trackerId,
                        "statusId", statusId,
                        "priorityId", priorityId,
                        "subject", "共通タスク"))));

    // 一般ユーザーはグローバルテンプレートを作成できないこと (403)
    mockMvc
        .perform(
            post("/api/issue-templates")
                .header(HttpHeaders.AUTHORIZATION, normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(globalTemplateBody))
        .andExpect(status().isForbidden());

    // システム管理者はグローバルテンプレートを作成できること (201)
    MvcResult globalRes =
        mockMvc
            .perform(
                post("/api/issue-templates")
                    .header(HttpHeaders.AUTHORIZATION, sysAdminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(globalTemplateBody))
            .andExpect(status().isCreated())
            .andReturn();
    long globalTemplateId =
        objectMapper.readTree(globalRes.getResponse().getContentAsString()).get("id").asLong();

    // 起票権限のない一般ユーザーは一括起票できないこと (403)
    mockMvc
        .perform(
            post("/api/issue-templates/" + globalTemplateId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("projectId", prjAId))))
        .andExpect(status().isForbidden());

    // プロジェクトA専用テンプレートを作成し、プロジェクトBへの一括起票は拒否されること (403)
    String prjATemplateBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId",
                prjAId,
                "name",
                "A専用テンプレート",
                "active",
                true,
                "items",
                java.util.List.of(
                    Map.of(
                        "trackerId", trackerId,
                        "statusId", statusId,
                        "priorityId", priorityId,
                        "subject", "A専用タスク"))));
    MvcResult prjATplRes =
        mockMvc
            .perform(
                post("/api/issue-templates")
                    .header(HttpHeaders.AUTHORIZATION, sysAdminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(prjATemplateBody))
            .andExpect(status().isCreated())
            .andReturn();
    long prjATplId =
        objectMapper.readTree(prjATplRes.getResponse().getContentAsString()).get("id").asLong();

    mockMvc
        .perform(
            post("/api/issue-templates/" + prjATplId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, sysAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("projectId", prjBId))))
        .andExpect(status().isForbidden());

    // 無効テンプレートでの一括起票は 400 で拒否されること
    String inactiveTemplateBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId",
                prjAId,
                "name",
                "無効テンプレート",
                "active",
                false,
                "items",
                java.util.List.of(
                    Map.of(
                        "trackerId", trackerId,
                        "statusId", statusId,
                        "priorityId", priorityId,
                        "subject", "無効タスク"))));
    MvcResult inactiveRes =
        mockMvc
            .perform(
                post("/api/issue-templates")
                    .header(HttpHeaders.AUTHORIZATION, sysAdminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(inactiveTemplateBody))
            .andExpect(status().isCreated())
            .andReturn();
    long inactiveTplId =
        objectMapper.readTree(inactiveRes.getResponse().getContentAsString()).get("id").asLong();

    mockMvc
        .perform(
            post("/api/issue-templates/" + inactiveTplId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, sysAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("projectId", prjAId))))
        .andExpect(status().isBadRequest());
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

  @Test
  void timeEntryRejectsCrossProjectIssueAndUnauthorizedProjectMove() throws Exception {
    ensureMastersExist();
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    String userAToken = registerAndGetToken("te_user_a", "te_user_a@example.com");
    String userBToken = registerAndGetToken("te_user_b", "te_user_b@example.com");

    // ユーザーAのプロジェクトA、ユーザーBの非公開プロジェクトB＋極秘チケットを作成
    MvcResult prjARes =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + userAToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "identifier", "te-prj-a",
                                "name", "TE Project A",
                                "publicProject", false))))
            .andExpect(status().isCreated())
            .andReturn();
    long projectAId =
        objectMapper.readTree(prjARes.getResponse().getContentAsString()).get("id").asLong();

    MvcResult prjBRes =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "identifier", "te-prj-b",
                                "name", "TE Private Project B",
                                "publicProject", false))))
            .andExpect(status().isCreated())
            .andReturn();
    long projectBId =
        objectMapper.readTree(prjBRes.getResponse().getContentAsString()).get("id").asLong();

    MvcResult secretIssueRes =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + userBToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "projectId", projectBId,
                                "trackerId", trackerId,
                                "statusId", statusId,
                                "priorityId", priorityId,
                                "subject", "極秘チケット題名"))))
            .andExpect(status().isCreated())
            .andReturn();
    long secretIssueId =
        objectMapper.readTree(secretIssueRes.getResponse().getContentAsString()).get("id").asLong();

    // 1. プロジェクトAへの工数登録で非公開プロジェクトBのチケットIDを指定 → 404 で拒否され題名も漏洩しない
    MvcResult crossIssueRes =
        mockMvc
            .perform(
                post("/api/time-entries")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + userAToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "projectId",
                                projectAId,
                                "issueId",
                                secretIssueId,
                                "activityName",
                                "開発",
                                "spentOn",
                                "2026-12-25",
                                "hours",
                                1.5))))
            .andExpect(status().isNotFound())
            .andReturn();
    assertThat(crossIssueRes.getResponse().getContentAsString()).doesNotContain("極秘チケット題名");

    // 2. プロジェクトAへ正常に工数登録したのち、権限のないプロジェクトBへの移動更新 → 403 で拒否
    MvcResult createdTeRes =
        mockMvc
            .perform(
                post("/api/time-entries")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + userAToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "projectId",
                                projectAId,
                                "activityName",
                                "開発",
                                "spentOn",
                                "2026-12-25",
                                "hours",
                                2.0))))
            .andExpect(status().isCreated())
            .andReturn();
    long timeEntryId =
        objectMapper.readTree(createdTeRes.getResponse().getContentAsString()).get("id").asLong();

    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                    "/api/time-entries/" + timeEntryId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "projectId",
                            projectBId,
                            "activityName",
                            "開発",
                            "spentOn",
                            "2026-12-25",
                            "hours",
                            2.0))))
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
