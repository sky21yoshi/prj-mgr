package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** グループ管理 API（{@code /api/groups/**}）の MockMvc 統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class GroupManagementIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private IssueRepository issueRepository;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  private Long trackerId;
  private Long openStatusId;
  private Long priorityId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    if (issueStatusRepository.count() == 0) {
      IssueStatus s = new IssueStatus();
      s.setName("進行中");
      s.setClosed(false);
      s.setDisplayOrder(1);
      issueStatusRepository.save(s);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      p.setDisplayOrder(1);
      priorityRepository.save(p);
    }
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    List<IssueStatus> statuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    openStatusId = statuses.stream().filter(s -> !s.isClosed()).findFirst().orElseThrow().getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
  }

  @Test
  void supportsFullGroupLifecycleMemberManagementAndClearsIssueAssigneeOnDelete() throws Exception {
    mockMvc.perform(get("/api/groups")).andExpect(status().isUnauthorized());

    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo admin = register("grp_adm_" + suffix);
    promoteToAdmin(admin.userId());
    AuthInfo member = register("grp_mem_" + suffix);
    AuthInfo inactive = register("grp_ina_" + suffix);
    deactivateUser(inactive.userId());

    // 非管理者は作成・更新・削除・メンバー追加すべて 403
    mockMvc
        .perform(
            post("/api/groups")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + member.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "NG_" + suffix))))
        .andExpect(status().isForbidden());

    // 管理者がグループ 2 件を作成
    Long groupAId = createGroup(admin.token(), "A_Group_" + suffix, "説明A");
    Long groupBId = createGroup(admin.token(), "B_Group_" + suffix, "説明B");

    // 同名重複は 409
    mockMvc
        .perform(
            post("/api/groups")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "A_Group_" + suffix))))
        .andExpect(status().isConflict());

    // グループ更新（自身の名称維持＋説明変更は許可、他グループ名との重複は 409）
    mockMvc
        .perform(
            put("/api/groups/{id}", groupAId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("name", "A_Group_" + suffix, "description", "更新後の説明A"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.description").value("更新後の説明A"));

    mockMvc
        .perform(
            put("/api/groups/{id}", groupAId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "B_Group_" + suffix))))
        .andExpect(status().isConflict());

    // メンバー追加：有効ユーザーは 204、重複は 409、無効ユーザーは 400
    mockMvc
        .perform(
            post("/api/groups/{gid}/members/{uid}", groupAId, member.userId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(
            post("/api/groups/{gid}/members/{uid}", groupAId, member.userId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
        .andExpect(status().isConflict());
    mockMvc
        .perform(
            post("/api/groups/{gid}/members/{uid}", groupAId, inactive.userId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
        .andExpect(status().isBadRequest());

    // GET /api/groups にメンバー一覧が同梱されること
    MvcResult listRes =
        mockMvc
            .perform(
                get("/api/groups").header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode groupsJson = objectMapper.readTree(listRes.getResponse().getContentAsString());
    JsonNode foundA = null;
    for (JsonNode g : groupsJson) {
      if (g.get("id").asLong() == groupAId) {
        foundA = g;
        break;
      }
    }
    assertThat(foundA).isNotNull();
    assertThat(foundA.get("members")).hasSize(1);
    assertThat(foundA.get("members").get(0).get("userId").asLong()).isEqualTo(member.userId());

    // メンバー除外（非管理者は 403、管理者は 204）
    mockMvc
        .perform(
            delete("/api/groups/{gid}/members/{uid}", groupAId, member.userId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + member.token()))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            delete("/api/groups/{gid}/members/{uid}", groupAId, member.userId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
        .andExpect(status().isNoContent());

    // チケットの担当グループに groupB を設定した状態で groupB を削除 -> チケット担当グループが null に解除されること
    Long projectId = createProject(admin.token(), "grp-prj-" + suffix);
    Long issueId = createGroupAssignedIssue(admin.token(), projectId, groupBId, "グループ担当チケット");

    mockMvc
        .perform(
            delete("/api/groups/{id}", groupBId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
        .andExpect(status().isNoContent());

    Issue reloaded = issueRepository.findById(issueId).orElseThrow();
    assertThat(reloaded.getAssigneeGroup()).isNull();
  }

  private record AuthInfo(String token, Long userId) {}

  private AuthInfo register(String username) throws Exception {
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
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(json.get("accessToken").asText(), json.get("user").get("id").asLong());
  }

  private void promoteToAdmin(Long userId) {
    User u = userRepository.findById(userId).orElseThrow();
    u.setAdmin(true);
    userRepository.save(u);
  }

  private void deactivateUser(Long userId) {
    User u = userRepository.findById(userId).orElseThrow();
    u.setActive(false);
    userRepository.save(u);
  }

  private Long createGroup(String token, String name, String description) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/groups")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("name", name, "description", description))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private Long createProject(String token, String identifier) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "identifier",
                                identifier,
                                "name",
                                "PJ " + identifier,
                                "publicProject",
                                true))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private Long createGroupAssignedIssue(String token, Long projectId, Long groupId, String subject)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", openStatusId);
    req.put("priorityId", priorityId);
    req.put("assigneeGroupId", groupId);
    req.put("subject", subject);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }
}
