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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** マイページ API（{@code GET /api/mypage}）の認可・非公開除外・担当/ウォッチ/期限間近統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class MyPageControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private RoleRepository roleRepository;

  private Long trackerId;
  private Long openStatusId;
  private Long closedStatusId;
  private Long priorityId;
  private Long devRoleId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    if (issueStatusRepository.findAllByOrderByDisplayOrderAsc().stream()
        .noneMatch(s -> !s.isClosed())) {
      IssueStatus open = new IssueStatus();
      open.setName("新規");
      open.setClosed(false);
      open.setDisplayOrder(1);
      issueStatusRepository.save(open);
    }
    if (issueStatusRepository.findAllByOrderByDisplayOrderAsc().stream()
        .noneMatch(IssueStatus::isClosed)) {
      IssueStatus closed = new IssueStatus();
      closed.setName("完了");
      closed.setClosed(true);
      closed.setDisplayOrder(99);
      issueStatusRepository.save(closed);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      p.setDefaultPriority(true);
      p.setDisplayOrder(1);
      priorityRepository.save(p);
    }
    if (roleRepository.count() == 0) {
      Role r = new Role();
      r.setName("開発者");
      r.setPermissions(List.of("ISSUE_VIEW", "ISSUE_CREATE", "ISSUE_EDIT"));
      r.setDisplayOrder(2);
      roleRepository.save(r);
    }
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    List<IssueStatus> statuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    openStatusId = statuses.stream().filter(s -> !s.isClosed()).findFirst().orElseThrow().getId();
    closedStatusId =
        statuses.stream().filter(IssueStatus::isClosed).findFirst().orElseThrow().getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    devRoleId = roleRepository.findAll().get(0).getId();
  }

  @Test
  void requiresAuthAndExcludesPrivateIssuesAfterMemberRemoval() throws Exception {
    mockMvc.perform(get("/api/mypage")).andExpect(status().isUnauthorized());

    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("mp_owner_" + suffix);
    AuthInfo member = register("mp_member_" + suffix);

    Long pubProjectId = createProject(owner.token(), "mp-pub-" + suffix, true);
    Long privProjectId = createProject(owner.token(), "mp-priv-" + suffix, false);

    // 非公開プロジェクトへ一時的にメンバー追加して担当・ウォッチ登録
    addProjectMember(owner.token(), privProjectId, member.userId(), devRoleId);

    LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
    Long pubAssignedId =
        createIssue(
            owner.token(), pubProjectId, openStatusId, member.userId(), "公開担当", today.plusDays(2));
    Long pubWatchedId =
        createIssue(owner.token(), pubProjectId, openStatusId, null, "公開ウォッチ", today.minusDays(1));
    createIssue(
        owner.token(), pubProjectId, closedStatusId, member.userId(), "公開完了", today.minusDays(2));
    Long privAssignedId =
        createIssue(
            owner.token(),
            privProjectId,
            openStatusId,
            member.userId(),
            "非公開担当",
            today.plusDays(1));

    addWatcher(owner.token(), pubWatchedId, member.userId());
    addWatcher(owner.token(), privAssignedId, member.userId());

    // メンバー所属中は公開＋非公開の両方が見える
    mockMvc
        .perform(get("/api/mypage").header(HttpHeaders.AUTHORIZATION, "Bearer " + member.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.assignedTotalCount").value(2))
        .andExpect(jsonPath("$.watchedTotalCount").value(2))
        .andExpect(jsonPath("$.overdueTotalCount").value(1))
        .andExpect(jsonPath("$.dueSoonTotalCount").value(2));

    // 非公開プロジェクトからメンバー除外後は、非公開チケットがサマリー・全一覧から完全に消えること
    mockMvc
        .perform(
            delete("/api/projects/{projectId}/members/{userId}", privProjectId, member.userId())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isNoContent());

    MvcResult afterRemoval =
        mockMvc
            .perform(
                get("/api/mypage").header(HttpHeaders.AUTHORIZATION, "Bearer " + member.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignedTotalCount").value(1))
            .andExpect(jsonPath("$.watchedTotalCount").value(1))
            .andExpect(jsonPath("$.overdueTotalCount").value(1))
            .andExpect(jsonPath("$.dueSoonTotalCount").value(1))
            .andReturn();

    JsonNode body = objectMapper.readTree(afterRemoval.getResponse().getContentAsString());
    assertThat(body.get("assignedIssues").get(0).get("id").asLong()).isEqualTo(pubAssignedId);
    assertThat(body.get("watchedIssues").get(0).get("id").asLong()).isEqualTo(pubWatchedId);
    for (JsonNode item : body.get("dueIssues")) {
      assertThat(item.get("id").asLong()).isNotEqualTo(privAssignedId);
    }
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

  private Long createProject(String token, String identifier, boolean publicProject)
      throws Exception {
    Map<String, Object> req =
        Map.of(
            "identifier", identifier, "name", "PJ " + identifier, "publicProject", publicProject);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private void addProjectMember(String token, Long projectId, Long userId, Long roleId)
      throws Exception {
    Map<String, Object> req = Map.of("userId", userId, "roleIds", List.of(roleId));
    mockMvc
        .perform(
            put("/api/projects/{projectId}/members", projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(status().isOk());
  }

  private Long createIssue(
      String token,
      Long projectId,
      Long statusId,
      Long assigneeId,
      String subject,
      LocalDate dueDate)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", statusId);
    req.put("priorityId", priorityId);
    if (assigneeId != null) {
      req.put("assigneeId", assigneeId);
    }
    req.put("subject", subject);
    if (dueDate != null) {
      req.put("dueDate", dueDate.toString());
    }
    req.put("doneRatio", 30);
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

  private void addWatcher(String token, Long issueId, Long userId) throws Exception {
    mockMvc
        .perform(
            post("/api/issues/{issueId}/watchers/{userId}", issueId, userId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isCreated());
  }
}
