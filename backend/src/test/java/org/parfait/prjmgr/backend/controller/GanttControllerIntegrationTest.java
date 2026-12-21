package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** ガントチャート API（{@code GET /api/gantt}）の認可・階層ソート・マイルストーン統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class GanttControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  private Long trackerId;
  private Long openStatusId;
  private Long closedStatusId;
  private Long priorityId;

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
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    List<IssueStatus> statuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    openStatusId = statuses.stream().filter(s -> !s.isClosed()).findFirst().orElseThrow().getId();
    closedStatusId =
        statuses.stream().filter(IssueStatus::isClosed).findFirst().orElseThrow().getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
  }

  @Test
  void requiresAuthentication() throws Exception {
    mockMvc.perform(get("/api/gantt")).andExpect(status().isUnauthorized());
  }

  @Test
  void returnsHierarchicalStartDateOrderedItemsAndMilestonesAndProtectsPrivateProjects()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    // 1 人目（オーナー）と 2 人目（非メンバー一般ユーザー）
    String ownerToken = register("gantt_owner_" + suffix);
    String outsiderToken = register("gantt_other_" + suffix);

    Long publicProjectId = createProject(ownerToken, "gantt-pub-" + suffix, true);
    Long privateProjectId = createProject(ownerToken, "gantt-priv-" + suffix, false);

    // 公開プロジェクトにマイルストーン（期日あり・期日なし）と親子チケットを登録
    createVersion(ownerToken, publicProjectId, "v1.0", LocalDate.of(2027, 2, 1));
    createVersion(ownerToken, publicProjectId, "v-nodue", null);
    Long parentId =
        createIssue(
            ownerToken,
            publicProjectId,
            openStatusId,
            null,
            "親チケット",
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 20));
    Long childLate =
        createIssue(
            ownerToken,
            publicProjectId,
            openStatusId,
            parentId,
            "子チケット遅",
            LocalDate.of(2026, 12, 10),
            LocalDate.of(2026, 12, 18));
    Long childEarly =
        createIssue(
            ownerToken,
            publicProjectId,
            openStatusId,
            parentId,
            "子チケット早",
            LocalDate.of(2026, 12, 2),
            LocalDate.of(2026, 12, 8));

    // 非公開プロジェクトにもチケット・バージョンを登録
    createVersion(ownerToken, privateProjectId, "secret-v1", LocalDate.of(2027, 3, 1));
    Long privateIssueId =
        createIssue(
            ownerToken,
            privateProjectId,
            openStatusId,
            null,
            "非公開チケット",
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 10));

    // 公開プロジェクト指定取得：階層・開始予定日順・期日ありマイルストーンのみ返却
    MvcResult pubRes =
        mockMvc
            .perform(
                get("/api/gantt")
                    .param("projectId", String.valueOf(publicProjectId))
                    .param("openOnly", "true")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.maxItems").value(100))
            .andExpect(jsonPath("$.truncated").value(false))
            .andExpect(jsonPath("$.milestones.length()").value(1))
            .andExpect(jsonPath("$.milestones[0].name").value("v1.0"))
            .andExpect(jsonPath("$.holidays").isArray())
            .andReturn();

    JsonNode body = objectMapper.readTree(pubRes.getResponse().getContentAsString());
    assertThat(body.get("items").size()).isEqualTo(3);
    assertThat(body.get("items").get(0).get("id").asLong()).isEqualTo(parentId);
    assertThat(body.get("items").get(0).get("hasChildren").asBoolean()).isTrue();
    assertThat(body.get("items").get(1).get("id").asLong()).isEqualTo(childEarly);
    assertThat(body.get("items").get(1).get("depth").asInt()).isEqualTo(1);
    assertThat(body.get("items").get(2).get("id").asLong()).isEqualTo(childLate);

    // 非公開プロジェクトの直接指定は 403 Forbidden
    mockMvc
        .perform(
            get("/api/gantt")
                .param("projectId", String.valueOf(privateProjectId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isForbidden());

    // 存在しないプロジェクト指定は 404 Not Found
    mockMvc
        .perform(
            get("/api/gantt")
                .param("projectId", "99999999")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isNotFound());

    // 横断取得で非公開プロジェクトのチケット・バージョンが一切含まれないこと
    MvcResult allRes =
        mockMvc
            .perform(get("/api/gantt").header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode allBody = objectMapper.readTree(allRes.getResponse().getContentAsString());
    for (JsonNode item : allBody.get("items")) {
      assertThat(item.get("id").asLong()).isNotEqualTo(privateIssueId);
      assertThat(item.get("projectId").asLong()).isNotEqualTo(privateProjectId);
    }
    for (JsonNode ms : allBody.get("milestones")) {
      assertThat(ms.get("projectId").asLong()).isNotEqualTo(privateProjectId);
    }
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

  private Long createProject(String token, String identifier, boolean publicProject)
      throws Exception {
    Map<String, Object> req =
        Map.of(
            "identifier", identifier,
            "name", "PJ " + identifier,
            "publicProject", publicProject);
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

  private void createVersion(String token, Long projectId, String name, LocalDate dueDate)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("name", name);
    if (dueDate != null) {
      req.put("dueDate", dueDate.toString());
    }
    mockMvc
        .perform(
            post("/api/projects/{projectId}/versions", projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(status().isCreated());
  }

  private Long createIssue(
      String token,
      Long projectId,
      Long statusId,
      Long parentId,
      String subject,
      LocalDate startDate,
      LocalDate dueDate)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", statusId);
    req.put("priorityId", priorityId);
    if (parentId != null) {
      req.put("parentId", parentId);
    }
    req.put("subject", subject);
    if (startDate != null) {
      req.put("startDate", startDate.toString());
    }
    if (dueDate != null) {
      req.put("dueDate", dueDate.toString());
    }
    req.put("doneRatio", 40);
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
