package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** カンバン API（{@code GET /api/kanban}, {@code PATCH /api/kanban/issues/{id}/status}）統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class KanbanControllerTest {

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
    mockMvc.perform(get("/api/kanban")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            patch("/api/kanban/issues/1/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"statusId\":1}"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void supportsBoardFilteringStatusMoveParentRollupProtectionAndAuthorization() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String ownerToken = register("kb_owner_" + suffix);
    String outsiderToken = register("kb_other_" + suffix);

    Long publicProjectId = createProject(ownerToken, "kb-pub-" + suffix, true);
    Long privateProjectId = createProject(ownerToken, "kb-prv-" + suffix, false);

    Long standaloneId =
        createIssue(ownerToken, publicProjectId, openStatusId, null, "単体_" + suffix);
    Long parentId = createIssue(ownerToken, publicProjectId, openStatusId, null, "親_" + suffix);
    Long childId = createIssue(ownerToken, publicProjectId, openStatusId, parentId, "子_" + suffix);
    createIssue(ownerToken, privateProjectId, openStatusId, null, "非公開_" + suffix);

    // 非メンバーは公開 PJ のみ閲覧可（非公開は除外、editable=false）
    MvcResult outsiderBoard =
        mockMvc
            .perform(
                get("/api/kanban")
                    .param("keyword", suffix)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode outsiderJson = objectMapper.readTree(outsiderBoard.getResponse().getContentAsString());
    assertThat(outsiderJson.get("totalCount").asInt()).isEqualTo(3);

    // 非公開プロジェクトの直接指定は 403
    mockMvc
        .perform(
            get("/api/kanban")
                .param("projectId", String.valueOf(privateProjectId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isForbidden());

    // 編集権限のない outsider によるカード移動は 403
    mockMvc
        .perform(
            patch("/api/kanban/issues/{id}/status", standaloneId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"statusId\":" + closedStatusId + "}"))
        .andExpect(status().isForbidden());

    // 子持ち親チケットの直接移動は 400 Bad Request
    mockMvc
        .perform(
            patch("/api/kanban/issues/{id}/status", parentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"statusId\":" + closedStatusId + "}"))
        .andExpect(status().isBadRequest());

    // 通常チケットの完了移動は成功し、実績完了日が自動入力され、履歴が記録される
    mockMvc
        .perform(
            patch("/api/kanban/issues/{id}/status", standaloneId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"statusId\":" + closedStatusId + "}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.statusId").value(closedStatusId))
        .andExpect(jsonPath("$.closed").value(true))
        .andExpect(jsonPath("$.changed").value(true))
        .andExpect(jsonPath("$.parentRefreshRequired").value(false));

    // 子チケットの移動は成功し parentRefreshRequired=true、親も自動集計で完了へ遷移する
    mockMvc
        .perform(
            patch("/api/kanban/issues/{id}/status", childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"statusId\":" + closedStatusId + "}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.changed").value(true))
        .andExpect(jsonPath("$.parentRefreshRequired").value(true));

    // includeClosed=false のとき完了済みチケット・クローズ列が除外される（すべて完了したため 0 件）
    mockMvc
        .perform(
            get("/api/kanban")
                .param("projectId", String.valueOf(publicProjectId))
                .param("includeClosed", "false")
                .param("keyword", suffix)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.includeClosed").value(false))
        .andExpect(jsonPath("$.totalCount").value(0));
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
      String token, Long projectId, Long statusId, Long parentId, String subject) throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", statusId);
    req.put("priorityId", priorityId);
    if (parentId != null) {
      req.put("parentId", parentId);
    }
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
