package org.parfait.prjmgr.backend.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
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

/** {@link RoadmapController} の MockMvc 統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class RoadmapControllerIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  private Long featureTrackerId;
  private Long bugTrackerId;
  private Long openStatusId;
  private Long closedStatusId;
  private Long rejectedStatusId;
  private Long priorityId;

  @BeforeEach
  void setUpMasters() {
    List<Tracker> existingTrackers = trackerRepository.findAllByOrderByDisplayOrderAsc();
    if (existingTrackers.stream().noneMatch(t -> "Feature".equals(t.getName()))) {
      Tracker t1 = new Tracker();
      t1.setName("Feature");
      t1.setDisplayOrder(1);
      trackerRepository.save(t1);
    }
    if (existingTrackers.stream().noneMatch(t -> "Bug".equals(t.getName()))) {
      Tracker t2 = new Tracker();
      t2.setName("Bug");
      t2.setDisplayOrder(2);
      trackerRepository.save(t2);
    }
    List<Tracker> trackers = trackerRepository.findAllByOrderByDisplayOrderAsc();
    featureTrackerId = trackers.get(0).getId();
    bugTrackerId = trackers.get(1).getId();

    List<IssueStatus> existingStatuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    if (existingStatuses.stream().noneMatch(s -> !s.isClosed())) {
      IssueStatus open = new IssueStatus();
      open.setName("進行中");
      open.setClosed(false);
      open.setDisplayOrder(1);
      issueStatusRepository.save(open);
    }
    if (existingStatuses.stream().noneMatch(s -> s.isClosed() && !"却下".equals(s.getName()))) {
      IssueStatus closed = new IssueStatus();
      closed.setName("完了");
      closed.setClosed(true);
      closed.setDisplayOrder(2);
      issueStatusRepository.save(closed);
    }
    if (existingStatuses.stream().noneMatch(s -> "却下".equals(s.getName()))) {
      IssueStatus rejected = new IssueStatus();
      rejected.setName("却下");
      rejected.setClosed(true);
      rejected.setDisplayOrder(3);
      issueStatusRepository.save(rejected);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      p.setDisplayOrder(1);
      priorityRepository.save(p);
    }

    List<IssueStatus> statuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    openStatusId = statuses.stream().filter(s -> !s.isClosed()).findFirst().orElseThrow().getId();
    closedStatusId =
        statuses.stream()
            .filter(s -> s.isClosed() && !"却下".equals(s.getName()))
            .findFirst()
            .orElseThrow()
            .getId();
    rejectedStatusId =
        statuses.stream().filter(s -> "却下".equals(s.getName())).findFirst().orElseThrow().getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
  }

  @Test
  void enforcesAuthzAndAggregatesVersionsTrackersAndTimeEntries() throws Exception {
    mockMvc.perform(get("/api/projects/999999/roadmap")).andExpect(status().isUnauthorized());

    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("rm_owner_" + suffix);
    AuthInfo outsider = register("rm_out_" + suffix);

    Long privProjectId = createProject(owner.token(), "rm-priv-" + suffix, false);

    // 非公開プロジェクトの非メンバーは 403、不存在プロジェクトは 404
    mockMvc
        .perform(
            get("/api/projects/{projectId}/roadmap", privProjectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/projects/999999/roadmap")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isNotFound());

    LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
    Long openVersionId =
        createVersion(owner.token(), privProjectId, "v1.0", today.minusDays(1), "OPEN");
    createVersion(owner.token(), privProjectId, "v0.1", today.minusDays(10), "CLOSED");

    Long fClosedId =
        createIssue(
            owner.token(),
            privProjectId,
            featureTrackerId,
            closedStatusId,
            openVersionId,
            "完了Feature",
            100,
            new BigDecimal("4.00"));
    Long bOpenId =
        createIssue(
            owner.token(),
            privProjectId,
            bugTrackerId,
            openStatusId,
            openVersionId,
            "進行中Bug",
            50,
            new BigDecimal("4.00"));
    createIssue(
        owner.token(),
        privProjectId,
        featureTrackerId,
        rejectedStatusId,
        openVersionId,
        "却下Feature",
        0,
        new BigDecimal("10.00"));
    createIssue(
        owner.token(), privProjectId, featureTrackerId, openStatusId, null, "未設定Feature", 20, null);

    // 実績工数を記録（合計 10.00h > 予定 8.00h）
    createTimeEntry(owner.token(), privProjectId, fClosedId, new BigDecimal("6.00"), today);
    createTimeEntry(owner.token(), privProjectId, bOpenId, new BigDecimal("4.00"), today);

    // 既定（includeClosed=false, trackerId なし）
    mockMvc
        .perform(
            get("/api/projects/{projectId}/roadmap", privProjectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.versions.length()").value(1))
        .andExpect(jsonPath("$.versions[0].name").value("v1.0"))
        .andExpect(jsonPath("$.versions[0].overdue").value(true))
        .andExpect(jsonPath("$.versions[0].totalIssueCount").value(2))
        .andExpect(jsonPath("$.versions[0].closedIssueCount").value(1))
        .andExpect(jsonPath("$.versions[0].openIssueCount").value(1))
        .andExpect(jsonPath("$.versions[0].rejectedIssueCount").value(1))
        .andExpect(jsonPath("$.versions[0].progressRate").value(75))
        .andExpect(jsonPath("$.versions[0].overBudget").value(true))
        .andExpect(jsonPath("$.unassignedOpenCount").value(1));

    // includeClosed=true & trackerId=featureTrackerId で再集計確認
    mockMvc
        .perform(
            get("/api/projects/{projectId}/roadmap", privProjectId)
                .param("includeClosed", "true")
                .param("trackerId", String.valueOf(featureTrackerId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.versions.length()").value(2))
        .andExpect(jsonPath("$.versions[1].name").value("v1.0"))
        .andExpect(jsonPath("$.versions[1].totalIssueCount").value(1))
        .andExpect(jsonPath("$.versions[1].progressRate").value(100))
        .andExpect(jsonPath("$.versions[1].overdue").value(false))
        .andExpect(jsonPath("$.unassignedOpenCount").value(1));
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

  private Long createVersion(
      String token, Long projectId, String name, LocalDate dueDate, String status)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("name", name);
    req.put("dueDate", dueDate.toString());
    req.put("status", status);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects/{projectId}/versions", projectId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private Long createIssue(
      String token,
      Long projectId,
      Long trackerId,
      Long statusId,
      Long versionId,
      String subject,
      int doneRatio,
      BigDecimal estimatedHours)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", statusId);
    req.put("priorityId", priorityId);
    if (versionId != null) {
      req.put("versionId", versionId);
    }
    req.put("subject", subject);
    req.put("doneRatio", doneRatio);
    if (estimatedHours != null) {
      req.put("estimatedHours", estimatedHours);
    }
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
}
