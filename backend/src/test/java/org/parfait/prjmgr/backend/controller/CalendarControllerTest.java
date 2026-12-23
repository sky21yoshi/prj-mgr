package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.ArrayList;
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

/** カレンダー API（{@code GET /api/calendar}）の認証・認可・期間抽出・絞り込み統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class CalendarControllerTest {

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
    mockMvc.perform(get("/api/calendar")).andExpect(status().isUnauthorized());
  }

  @Test
  void returnsDateFilteredIssuesMilestonesAndProtectsPrivateProjects() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String ownerToken = register("cal_owner_" + suffix);
    String outsiderToken = register("cal_other_" + suffix);

    Long publicProjectId = createProject(ownerToken, "cal-pub-" + suffix, true);
    Long privateProjectId = createProject(ownerToken, "cal-prv-" + suffix, false);

    // 公開プロジェクト: 2026-12 内（未クローズ）、2026-12 内（クローズ）、日付未設定、範囲外
    Long inRangeOpenId =
        createIssue(
            ownerToken,
            publicProjectId,
            openStatusId,
            "カレンダー対象_" + suffix,
            LocalDate.of(2026, 12, 10),
            LocalDate.of(2026, 12, 15));
    Long inRangeClosedId =
        createIssue(
            ownerToken,
            publicProjectId,
            closedStatusId,
            "カレンダー完了_" + suffix,
            LocalDate.of(2026, 12, 12),
            LocalDate.of(2026, 12, 12));
    createIssue(ownerToken, publicProjectId, openStatusId, "日付未設定_" + suffix, null, null);
    createIssue(
        ownerToken,
        publicProjectId,
        openStatusId,
        "範囲外_" + suffix,
        LocalDate.of(2026, 6, 1),
        LocalDate.of(2026, 6, 10));

    // 非公開プロジェクトのチケットとバージョン（outsider には非公開）
    createIssue(
        ownerToken,
        privateProjectId,
        openStatusId,
        "非公開チケット_" + suffix,
        LocalDate.of(2026, 12, 14),
        LocalDate.of(2026, 12, 18));
    createVersion(ownerToken, publicProjectId, "pub-v1-" + suffix, LocalDate.of(2026, 12, 24));
    createVersion(ownerToken, privateProjectId, "prv-v1-" + suffix, LocalDate.of(2026, 12, 24));

    // outsider で 2026-12 を openOnly=true + keyword で取得
    MvcResult result =
        mockMvc
            .perform(
                get("/api/calendar")
                    .param("view", "month")
                    .param("year", "2026")
                    .param("month", "12")
                    .param("openOnly", "true")
                    .param("keyword", suffix)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.view").value("month"))
            .andExpect(jsonPath("$.year").value(2026))
            .andExpect(jsonPath("$.month").value(12))
            .andReturn();

    JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(body.get("items").size()).isEqualTo(1);
    assertThat(body.get("items").get(0).get("id").asLong()).isEqualTo(inRangeOpenId);

    // マイルストーンに公開 PJ は含まれ、非公開 PJ は除外されること
    List<String> milestoneNames = body.get("milestones").findValuesAsText("name");
    assertThat(milestoneNames).contains("pub-v1-" + suffix);
    assertThat(milestoneNames).doesNotContain("prv-v1-" + suffix);

    // openOnly 未指定（すべて）では完了チケットも含まれる
    MvcResult allResult =
        mockMvc
            .perform(
                get("/api/calendar")
                    .param("year", "2026")
                    .param("month", "12")
                    .param("keyword", suffix)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode allBody = objectMapper.readTree(allResult.getResponse().getContentAsString());
    List<Long> allIds = new ArrayList<>();
    allBody.get("items").forEach(n -> allIds.add(n.get("id").asLong()));
    assertThat(allIds).containsExactlyInAnyOrder(inRangeOpenId, inRangeClosedId);

    // 非公開プロジェクトの明示指定は 403 Forbidden
    mockMvc
        .perform(
            get("/api/calendar")
                .param("projectId", String.valueOf(privateProjectId))
                .param("year", "2026")
                .param("month", "12")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isForbidden());

    // 週表示（2026-12-16 水曜 → 2026-12-13〜2026-12-19 の週）では期日 12/15 のチケットがヒット
    mockMvc
        .perform(
            get("/api/calendar")
                .param("view", "week")
                .param("date", "2026-12-16")
                .param("projectId", String.valueOf(publicProjectId))
                .param("keyword", suffix)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.view").value("week"))
        .andExpect(jsonPath("$.gridStart").value("2026-12-13"))
        .andExpect(jsonPath("$.gridEnd").value("2026-12-19"))
        .andExpect(jsonPath("$.items.length()").value(1));
  }

  private String register(String username) throws Exception {
    Map<String, Object> req =
        Map.of(
            "username",
            username,
            "email",
            username + "@example.com",
            "displayName",
            username,
            "password",
            "password123");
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

  private Long createProject(String token, String identifier, boolean isPublic) throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("name", identifier);
    req.put("identifier", identifier);
    req.put("description", "desc");
    req.put("status", "ACTIVE");
    req.put("publicProject", isPublic);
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

  private Long createIssue(
      String token,
      Long projectId,
      Long statusId,
      String subject,
      LocalDate startDate,
      LocalDate dueDate)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", statusId);
    req.put("priorityId", priorityId);
    req.put("subject", subject);
    if (startDate != null) {
      req.put("startDate", startDate.toString());
    }
    if (dueDate != null) {
      req.put("dueDate", dueDate.toString());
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

  private void createVersion(String token, Long projectId, String name, LocalDate dueDate)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("name", name);
    req.put("dueDate", dueDate.toString());
    req.put("description", "milestone");
    mockMvc
        .perform(
            post("/api/projects/{projectId}/versions", projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(status().isCreated());
  }
}
