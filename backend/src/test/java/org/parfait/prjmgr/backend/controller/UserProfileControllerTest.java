package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

/** ユーザー自身のプロフィール編集・パスワード変更・権限制御 API の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserProfileControllerTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private RoleRepository roleRepository;
  @Autowired private ProjectRepository projectRepository;
  @Autowired private ProjectMemberRepository projectMemberRepository;
  @Autowired private PasswordEncoder passwordEncoder;

  private Role adminRole;
  private Role devRole;
  private Role reporterRole;
  private Project joinedProject;
  private Project unjoinedProject;
  private User normalUser;
  private User adminUser;
  private String normalToken;
  private String adminToken;

  @BeforeEach
  void setUp() throws Exception {
    adminRole = ensureRole("管理者", 1);
    devRole = ensureRole("開発者", 2);
    reporterRole = ensureRole("報告者", 3);

    normalUser = createUser("profile_user", "profile_user@example.com", "Profile User", false);
    adminUser = createUser("profile_admin", "profile_admin@example.com", "Profile Admin", true);

    joinedProject = new Project();
    joinedProject.setIdentifier("prof-joined");
    joinedProject.setName("参加プロジェクト");
    joinedProject = projectRepository.save(joinedProject);

    unjoinedProject = new Project();
    unjoinedProject.setIdentifier("prof-unjoined");
    unjoinedProject.setName("未参加プロジェクト");
    unjoinedProject = projectRepository.save(unjoinedProject);

    ProjectMember member = new ProjectMember();
    member.setProject(joinedProject);
    member.setUser(normalUser);
    member.setRoles(new HashSet<>(Set.of(devRole)));
    projectMemberRepository.save(member);

    normalToken = loginAndGetToken("profile_user", "password123");
    adminToken = loginAndGetToken("profile_admin", "password123");
  }

  @Test
  void unauthenticatedRequestIsRejected() throws Exception {
    mockMvc.perform(get("/api/users/me/profile")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            put("/api/users/me")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "displayName", "X",
                            "email", "x@example.com",
                            "language", "ja"))))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void getAndUpdateProfileSucceedsAndValidatesEmailUniqueness() throws Exception {
    mockMvc
        .perform(
            get("/api/users/me/profile").header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.user.username").value("profile_user"))
        .andExpect(jsonPath("$.projectRoles.length()").value(1))
        .andExpect(jsonPath("$.projectRoles[0].projectId").value(joinedProject.getId()))
        .andExpect(jsonPath("$.projectRoles[0].currentRoles[0].name").value("開発者"))
        .andExpect(jsonPath("$.projectRoles[0].addableRoles[0].name").value("報告者"));

    // 同じメールアドレスのまま表示名と言語を更新
    mockMvc
        .perform(
            put("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "displayName", "Updated Name",
                            "email", "profile_user@example.com",
                            "language", "en"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.displayName").value("Updated Name"))
        .andExpect(jsonPath("$.language").value("en"))
        .andExpect(jsonPath("$.username").value("profile_user"));

    // 他ユーザーが既に使用しているメールアドレスは 409 Conflict
    mockMvc
        .perform(
            put("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "displayName", "Updated Name",
                            "email", "profile_admin@example.com",
                            "language", "ja"))))
        .andExpect(status().isConflict());
  }

  @Test
  void changePasswordSucceedsAndRejectsInvalidInputs() throws Exception {
    // 現在のパスワード不一致
    mockMvc
        .perform(
            put("/api/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "currentPassword", "wrongpass",
                            "newPassword", "newpass123",
                            "confirmPassword", "newpass123"))))
        .andExpect(status().isBadRequest());

    // 確認用パスワード不一致
    mockMvc
        .perform(
            put("/api/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "currentPassword", "password123",
                            "newPassword", "newpass123",
                            "confirmPassword", "mismatch123"))))
        .andExpect(status().isBadRequest());

    // 8文字未満
    mockMvc
        .perform(
            put("/api/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "currentPassword", "password123",
                            "newPassword", "short",
                            "confirmPassword", "short"))))
        .andExpect(status().isBadRequest());

    // 正常変更
    mockMvc
        .perform(
            put("/api/users/me/password")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "currentPassword", "password123",
                            "newPassword", "newpass123",
                            "confirmPassword", "newpass123"))))
        .andExpect(status().isNoContent());

    // 新パスワードでログインできることを確認
    String newToken = loginAndGetToken("profile_user", "newpass123");
    assertThat(newToken).isNotBlank();
  }

  @Test
  void privilegeEscalationIsBlockedWhileDemotionAndLowerRoleAdditionSucceed() throws Exception {
    // 一般ユーザーによる管理者昇格は 403 Forbidden
    mockMvc
        .perform(
            put("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "displayName", "Profile User",
                            "email", "profile_user@example.com",
                            "language", "ja",
                            "admin", true))))
        .andExpect(status().isForbidden());

    // 上位ロール（管理者: displayOrder=1）への追加は 403 Forbidden
    mockMvc
        .perform(
            post("/api/users/me/projects/{projectId}/roles", joinedProject.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("roleId", adminRole.getId()))))
        .andExpect(status().isForbidden());

    // 未参加プロジェクトへのロール追加は 403 Forbidden
    mockMvc
        .perform(
            post("/api/users/me/projects/{projectId}/roles", unjoinedProject.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("roleId", reporterRole.getId()))))
        .andExpect(status().isForbidden());

    // 下位ロール（報告者: displayOrder=3）の追加は成功し、既存ロール（開発者）も維持される
    mockMvc
        .perform(
            post("/api/users/me/projects/{projectId}/roles", joinedProject.getId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + normalToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("roleId", reporterRole.getId()))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.currentRoles.length()").value(2));

    // システム管理者による自己降格は 200 OK
    mockMvc
        .perform(
            put("/api/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "displayName", "Profile Admin",
                            "email", "profile_admin@example.com",
                            "language", "ja",
                            "admin", false))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.admin").value(false));
  }

  private Role ensureRole(String name, int displayOrder) {
    return roleRepository
        .findByName(name)
        .orElseGet(
            () -> {
              Role role = new Role();
              role.setName(name);
              role.setDisplayOrder(displayOrder);
              role.setPermissions(java.util.List.of("ISSUE_VIEW"));
              return roleRepository.save(role);
            });
  }

  private User createUser(String username, String email, String displayName, boolean admin) {
    User user = new User();
    user.setUsername(username);
    user.setEmail(email);
    user.setDisplayName(displayName);
    user.setPasswordHash(passwordEncoder.encode("password123"));
    user.setAdmin(admin);
    user.setActive(true);
    user.setLanguage("ja");
    return userRepository.save(user);
  }

  private String loginAndGetToken(String username, String password) throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("username", username, "password", password))))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
    return json.get("accessToken").asText();
  }
}
