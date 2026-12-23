package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** コメント編集・削除機能および操作権限・監査証跡保護の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueCommentEditDeleteIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private RoleRepository roleRepository;
  @Autowired private UserRepository userRepository;

  private Long trackerId;
  private Long statusNewId;
  private Long statusInProgressId;
  private Long priorityId;
  private Long managerRoleId;
  private Long memberRoleId;

  @BeforeEach
  void setUpMasters() {
    trackerId = ensureTracker("Feature", 1);
    statusNewId = ensureStatus("新規", false, 1);
    statusInProgressId = ensureStatus("進行中", false, 2);
    priorityId = ensurePriority("通常", true, 2);
    managerRoleId =
        ensureRole("テスト管理者ロール", List.of("PROJECT_MANAGE", "ISSUE_EDIT", "ISSUE_DELETE"));
    memberRoleId = ensureRole("テスト一般ロール", List.of("ISSUE_EDIT"));
  }

  @Test
  void authorCanEditAndDeleteOwnCommentWithUpdatedAtAndEditableFlags() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo manager = register("ced_mgr_" + suffix, "PJ管理者");
    AuthInfo author = register("ced_aut_" + suffix, "投稿者");
    AuthInfo otherMember = register("ced_oth_" + suffix, "他メンバー");
    AuthInfo sysAdmin = registerAdmin("ced_adm_" + suffix, "システム管理者");

    Long projectId = createProject(manager.token(), "ced-pj-" + suffix, true);
    addMember(manager.token(), projectId, author.userId(), Set.of(memberRoleId));
    addMember(manager.token(), projectId, otherMember.userId(), Set.of(memberRoleId));
    Long issueId = createIssue(manager.token(), projectId, "コメント編集テストチケット");

    // 1. 投稿者本人がコメント投稿 → 初期状態は updatedAt = null
    JsonNode created = addComment(author.token(), issueId, "初期コメント本文");
    Long journalId = created.get("id").asLong();
    assertThat(created.get("updatedAt").isNull()).isTrue();
    assertThat(created.get("editable").asBoolean()).isTrue();

    // 2. 各ロール別の editable フラグ検証
    assertThat(getJournals(author.token(), issueId).get(0).get("editable").asBoolean()).isTrue();
    assertThat(getJournals(manager.token(), issueId).get(0).get("editable").asBoolean()).isTrue();
    assertThat(getJournals(sysAdmin.token(), issueId).get(0).get("editable").asBoolean()).isTrue();
    assertThat(getJournals(otherMember.token(), issueId).get(0).get("editable").asBoolean())
        .isFalse();

    // 3. 空白本文の編集は 400 Bad Request
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issueId, journalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + author.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "   "))))
        .andExpect(status().isBadRequest());

    // 4. 投稿者本人が編集 → 200 OK、本文トリム更新・updatedAt 記録
    MvcResult editResult =
        mockMvc
            .perform(
                put("/api/issues/{issueId}/journals/{journalId}", issueId, journalId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + author.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("notes", "  **編集後**コメント  "))))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode edited = objectMapper.readTree(editResult.getResponse().getContentAsString());
    assertThat(edited.get("notes").asText()).isEqualTo("**編集後**コメント");
    assertThat(edited.get("updatedAt").isNull()).isFalse();
    assertThat(edited.get("editable").asBoolean()).isTrue();

    // 5. コメントのみ履歴の削除 → 204 No Content でレコードごと物理削除
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issueId, journalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + author.token()))
        .andExpect(status().isNoContent());

    assertThat(getJournals(author.token(), issueId).size()).isZero();

    // 6. 削除済みコメントへの再削除 → 404 Not Found
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issueId, journalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + author.token()))
        .andExpect(status().isNotFound());
  }

  @Test
  void enforcesAuthorizationBoundariesAcrossRolesAndPrivateProjects() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo manager = register("ced_s_mgr_" + suffix, "PJ管理者");
    AuthInfo author = register("ced_s_aut_" + suffix, "投稿者");
    AuthInfo otherMember = register("ced_s_oth_" + suffix, "一般メンバー");
    AuthInfo outsider = register("ced_s_out_" + suffix, "部外者");
    AuthInfo sysAdmin = registerAdmin("ced_s_adm_" + suffix, "システム管理者");

    Long privateProjectId = createProject(manager.token(), "ced-prv-" + suffix, false);
    addMember(manager.token(), privateProjectId, author.userId(), Set.of(memberRoleId));
    addMember(manager.token(), privateProjectId, otherMember.userId(), Set.of(memberRoleId));
    Long issueId = createIssue(manager.token(), privateProjectId, "非公開PJチケット");

    Long journal1Id = addComment(author.token(), issueId, "コメント1").get("id").asLong();
    Long journal2Id = addComment(author.token(), issueId, "コメント2").get("id").asLong();

    // 未認証 → 401
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issueId, journal1Id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "不正編集"))))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(delete("/api/issues/{issueId}/journals/{journalId}", issueId, journal1Id))
        .andExpect(status().isUnauthorized());

    // 一般他メンバー → 403
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issueId, journal1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherMember.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "他者編集"))))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issueId, journal1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherMember.token()))
        .andExpect(status().isForbidden());

    // 非公開プロジェクトの部外者 → 403
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issueId, journal1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "部外者編集"))))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issueId, journal1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());

    // プロジェクト管理者（PROJECT_MANAGE）による編集・削除 → 成功
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issueId, journal1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + manager.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "PJ管理者による修正"))))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issueId, journal1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + manager.token()))
        .andExpect(status().isNoContent());

    // システム管理者による編集・削除 → 成功
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issueId, journal2Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + sysAdmin.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "管理者による修正"))))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issueId, journal2Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + sysAdmin.token()))
        .andExpect(status().isNoContent());

    assertThat(getJournals(manager.token(), issueId).size()).isZero();
  }

  @Test
  void preservesAttributeDetailsOnDeleteAndRejectsMismatchedIssueOrDiffOnlyJournals()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("ced_d_own_" + suffix, "所有者");
    Long projectId = createProject(owner.token(), "ced-dtl-" + suffix, true);
    Long issue1Id = createIssue(owner.token(), projectId, "チケット1");
    Long issue2Id = createIssue(owner.token(), projectId, "チケット2");

    // 1. 属性変更 + コメント付きの履歴を作成
    Map<String, Object> updateWithNotes = new LinkedHashMap<>();
    updateWithNotes.put("projectId", projectId);
    updateWithNotes.put("trackerId", trackerId);
    updateWithNotes.put("statusId", statusInProgressId);
    updateWithNotes.put("priorityId", priorityId);
    updateWithNotes.put("subject", "チケット1（更新）");
    updateWithNotes.put("notes", "ステータス変更時のコメント");
    mockMvc
        .perform(
            put("/api/issues/{id}", issue1Id)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateWithNotes)))
        .andExpect(status().isOk());

    JsonNode beforeDelete = getJournals(owner.token(), issue1Id);
    assertThat(beforeDelete.size()).isEqualTo(1);
    Long diffJournalId = beforeDelete.get(0).get("id").asLong();
    assertThat(beforeDelete.get(0).get("editable").asBoolean()).isTrue();

    // 2. 別チケット ID を指定した編集・削除 → 404 Not Found
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issue2Id, diffJournalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "別チケット指定"))))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issue2Id, diffJournalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isNotFound());

    // 3. まず編集して updatedAt をセット
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issue1Id, diffJournalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "編集済みコメント"))))
        .andExpect(status().isOk());

    // 4. 属性差分付き履歴のコメント削除 → 204 No Content、details は保持し notes/updatedAt のみ null
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issue1Id, diffJournalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isNoContent());

    JsonNode afterDelete = getJournals(owner.token(), issue1Id);
    assertThat(afterDelete.size()).isEqualTo(1);
    JsonNode preserved = afterDelete.get(0);
    assertThat(preserved.get("notes").isNull()).isTrue();
    assertThat(preserved.get("updatedAt").isNull()).isTrue();
    assertThat(preserved.get("editable").asBoolean()).isFalse();
    assertThat(preserved.get("details").size()).isGreaterThan(0);
    assertThat(preserved.get("displayDetails").size()).isGreaterThan(0);

    // 5. コメントなし（属性差分のみ）履歴に対する編集・削除 → 400 Bad Request
    mockMvc
        .perform(
            put("/api/issues/{issueId}/journals/{journalId}", issue1Id, diffJournalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", "復活試行"))))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            delete("/api/issues/{issueId}/journals/{journalId}", issue1Id, diffJournalId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isBadRequest());
  }

  private AuthInfo register(String username, String displayName) throws Exception {
    Map<String, Object> body =
        Map.of(
            "username",
            username,
            "email",
            username + "@example.com",
            "password",
            "Password123!",
            "displayName",
            displayName);
    MvcResult result =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
    return new AuthInfo(json.get("user").get("id").asLong(), json.get("accessToken").asText());
  }

  private AuthInfo registerAdmin(String username, String displayName) throws Exception {
    AuthInfo info = register(username, displayName);
    User user = userRepository.findById(info.userId()).orElseThrow();
    user.setAdmin(true);
    userRepository.save(user);
    return info;
  }

  private Long createProject(String token, String identifier, boolean isPublic) throws Exception {
    Map<String, Object> body =
        Map.of(
            "identifier",
            identifier,
            "name",
            "PJ " + identifier,
            "description",
            "テストプロジェクト",
            "publicProject",
            isPublic);
    MvcResult result =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
  }

  private void addMember(String token, Long projectId, Long userId, Set<Long> roleIds)
      throws Exception {
    Map<String, Object> body = Map.of("userId", userId, "roleIds", roleIds);
    mockMvc
        .perform(
            put("/api/projects/{projectId}/members", projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
        .andExpect(status().isOk());
  }

  private Long createIssue(String token, Long projectId, String subject) throws Exception {
    Map<String, Object> body =
        Map.of(
            "projectId", projectId,
            "trackerId", trackerId,
            "statusId", statusNewId,
            "priorityId", priorityId,
            "subject", subject);
    MvcResult result =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
  }

  private JsonNode addComment(String token, Long issueId, String notes) throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                post("/api/issues/{id}/journals", issueId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("notes", notes))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString());
  }

  private JsonNode getJournals(String token, Long issueId) throws Exception {
    MvcResult result =
        mockMvc
            .perform(
                get("/api/issues/{id}/journals", issueId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString());
  }

  private Long ensureTracker(String name, int position) {
    return trackerRepository.findAll().stream()
        .filter(t -> name.equals(t.getName()))
        .findFirst()
        .map(Tracker::getId)
        .orElseGet(
            () -> {
              Tracker t = new Tracker();
              t.setName(name);
              t.setDisplayOrder(position);
              return trackerRepository.save(t).getId();
            });
  }

  private Long ensureStatus(String name, boolean closed, int position) {
    return issueStatusRepository.findAll().stream()
        .filter(s -> name.equals(s.getName()))
        .findFirst()
        .map(IssueStatus::getId)
        .orElseGet(
            () -> {
              IssueStatus s = new IssueStatus();
              s.setName(name);
              s.setClosed(closed);
              s.setDisplayOrder(position);
              return issueStatusRepository.save(s).getId();
            });
  }

  private Long ensurePriority(String name, boolean isDefault, int position) {
    return priorityRepository.findAll().stream()
        .filter(p -> name.equals(p.getName()))
        .findFirst()
        .map(Priority::getId)
        .orElseGet(
            () -> {
              Priority p = new Priority();
              p.setName(name);
              p.setDefaultPriority(isDefault);
              p.setDisplayOrder(position);
              return priorityRepository.save(p).getId();
            });
  }

  private Long ensureRole(String name, List<String> permissions) {
    return roleRepository.findAll().stream()
        .filter(r -> name.equals(r.getName()))
        .findFirst()
        .map(Role::getId)
        .orElseGet(
            () -> {
              Role r = new Role();
              r.setName(name);
              r.setPermissions(permissions);
              return roleRepository.save(r).getId();
            });
  }

  private record AuthInfo(Long userId, String token) {}
}
