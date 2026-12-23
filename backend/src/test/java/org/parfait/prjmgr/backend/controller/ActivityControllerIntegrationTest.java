package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectRepository;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepositoryRepository;
import org.parfait.prjmgr.backend.repository.RepositoryCommitRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** {@link ActivityController} の MockMvc 統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class ActivityControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private org.parfait.prjmgr.backend.repository.ProjectRepository projectRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private ProjectRepositoryRepository projectRepositoryRepository;
  @Autowired private RepositoryCommitRepository repositoryCommitRepository;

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
  void aggregatesAllFourTypesAndExcludesPrivateProjectActivities() throws Exception {
    mockMvc.perform(get("/api/activities")).andExpect(status().isUnauthorized());

    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("act_owner_" + suffix);
    AuthInfo outsider = register("act_out_" + suffix);

    Long pubProjectId = createProject(owner.token(), "act-pub-" + suffix, true);
    Long privProjectId = createProject(owner.token(), "act-priv-" + suffix, false);

    // 公開 PJ に 4 種別すべてのイベントを作成
    Long pubIssueId = createIssue(owner.token(), pubProjectId, "公開チケット_" + suffix);
    addComment(owner.token(), pubIssueId, "公開コメント_" + suffix);
    createTimeEntry(
        owner.token(),
        pubProjectId,
        pubIssueId,
        new BigDecimal("1.50"),
        LocalDate.now(ZoneId.of("Asia/Tokyo")));
    createCommit(pubProjectId, owner.userId(), "pubsha_" + suffix, "feat: 公開コミット");

    // 非公開 PJ にもイベントを作成
    createIssue(owner.token(), privProjectId, "非公開チケット_" + suffix);

    // 非メンバーは非公開 PJ 直接指定で 403、不存在 PJ は 404
    mockMvc
        .perform(
            get("/api/activities")
                .param("projectId", String.valueOf(privProjectId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/activities")
                .param("projectId", "999999")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isNotFound());

    // 非メンバーの全体表示には非公開 PJ のイベントが含まれないこと
    MvcResult outRes =
        mockMvc
            .perform(
                get("/api/activities")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode outItems =
        objectMapper.readTree(outRes.getResponse().getContentAsString()).get("items");
    for (JsonNode item : outItems) {
      assertThat(item.get("projectId").asLong()).isNotEqualTo(privProjectId);
    }

    // 公開 PJ 指定で 4 種別すべてが返ること
    MvcResult pubRes =
        mockMvc
            .perform(
                get("/api/activities")
                    .param("projectId", String.valueOf(pubProjectId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.items.length()").value(4))
            .andReturn();
    List<String> types =
        objectMapper
            .readTree(pubRes.getResponse().getContentAsString())
            .get("items")
            .findValuesAsText("eventType");
    assertThat(types)
        .containsExactlyInAnyOrder("ISSUE_CREATED", "ISSUE_UPDATED", "TIME_ENTRY", "COMMIT");

    // 種別絞り込み（COMMIT のみ）
    mockMvc
        .perform(
            get("/api/activities")
                .param("projectId", String.valueOf(pubProjectId))
                .param("types", "COMMIT")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.items.length()").value(1))
        .andExpect(jsonPath("$.items[0].eventType").value("COMMIT"));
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

  private Long createIssue(String token, Long projectId, String subject) throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", openStatusId);
    req.put("priorityId", priorityId);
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

  private void addComment(String token, Long issueId, String notes) throws Exception {
    mockMvc
        .perform(
            post("/api/issues/{issueId}/journals", issueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("notes", notes))))
        .andExpect(status().isCreated());
  }

  private void createTimeEntry(
      String token, Long projectId, Long issueId, BigDecimal hours, LocalDate spentOn)
      throws Exception {
    Map<String, Object> req =
        Map.of(
            "projectId",
            projectId,
            "issueId",
            issueId,
            "activityName",
            "開発",
            "hours",
            hours,
            "spentOn",
            spentOn.toString());
    mockMvc
        .perform(
            post("/api/time-entries")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(status().isCreated());
  }

  private void createCommit(Long projectId, Long userId, String sha, String message) {
    Project project = projectRepository.findById(projectId).orElseThrow();
    User user = userRepository.findById(userId).orElseThrow();
    ProjectRepository repo = new ProjectRepository();
    repo.setProject(project);
    repo.setOwner("org");
    repo.setRepoName("repo-" + sha);
    repo.setTargetBranch("main");
    repo.setEncryptedWebhookSecret("enc-secret");
    repo.setWebhookToken("tok-" + sha);
    repo.setCreatedBy(user);
    ProjectRepository savedRepo = projectRepositoryRepository.save(repo);

    RepositoryCommit commit = new RepositoryCommit();
    commit.setRepository(savedRepo);
    commit.setCommitSha(sha);
    commit.setMessage(message);
    commit.setAuthorName("dev-user");
    commit.setCommittedAt(OffsetDateTime.now(ZoneId.of("Asia/Tokyo")));
    commit.setHtmlUrl("https://github.com/org/repo/commit/" + sha);
    repositoryCommitRepository.save(commit);
  }
}
