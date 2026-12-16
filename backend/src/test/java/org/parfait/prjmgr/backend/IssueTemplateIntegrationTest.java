package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.parfait.prjmgr.backend.repository.IssueRepository;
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

/** チケットテンプレート一括起票（{@code POST /api/issue-templates/{id}/bulk-create}）における共通開始日統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueTemplateIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private IssueRepository issueRepository;

  private Long trackerId;
  private Long statusNewId;
  private Long priorityId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    if (issueStatusRepository.findByName("新規").isEmpty()) {
      IssueStatus s = new IssueStatus();
      s.setName("新規");
      s.setClosed(false);
      s.setDisplayOrder(1);
      issueStatusRepository.save(s);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      p.setDefaultPriority(true);
      p.setDisplayOrder(1);
      priorityRepository.save(p);
    }
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    statusNewId = issueStatusRepository.findByName("新規").orElseThrow().getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
  }

  @Test
  void bulkCreateAppliesCommonStartDateAndSupportsOmissionAndRejectsInvalidDate() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndGetToken("tpl_sd_" + suffix);
    Long projectId = createProject(token, "tpl-sd-" + suffix);
    Long templateId = createTwoItemTemplate(token, projectId, "開始日テストテンプレート");

    // 1. 共通開始日指定あり（通常一括起票）→ 全明細のチケットへ設定される
    Map<String, Object> withDateReq = new LinkedHashMap<>();
    withDateReq.put("projectId", projectId);
    withDateReq.put("startDate", "2026-12-20");
    MvcResult withDateRes =
        mockMvc
            .perform(
                post("/api/issue-templates/" + templateId + "/bulk-create")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(withDateReq)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode withDateJson = objectMapper.readTree(withDateRes.getResponse().getContentAsString());
    assertThat(withDateJson.get("createdCount").asInt()).isEqualTo(2);
    assertThat(withDateJson.get("issues").get(0).get("startDate").asText()).isEqualTo("2026-12-20");
    assertThat(withDateJson.get("issues").get(1).get("startDate").asText()).isEqualTo("2026-12-20");

    // 2. 親子セット同時起票＋共通開始日指定 → 親・子双方に同じ開始日が設定される
    Map<String, Object> parentChildReq = new LinkedHashMap<>();
    parentChildReq.put("projectId", projectId);
    parentChildReq.put("createParentChildSet", true);
    parentChildReq.put("startDate", "2026-12-25");
    MvcResult parentChildRes =
        mockMvc
            .perform(
                post("/api/issue-templates/" + templateId + "/bulk-create")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(parentChildReq)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode pcJson = objectMapper.readTree(parentChildRes.getResponse().getContentAsString());
    assertThat(pcJson.get("createdCount").asInt()).isEqualTo(2);
    Long parentId = pcJson.get("issues").get(0).get("id").asLong();
    assertThat(pcJson.get("issues").get(0).get("startDate").asText()).isEqualTo("2026-12-25");
    assertThat(pcJson.get("issues").get(1).get("parentId").asLong()).isEqualTo(parentId);
    assertThat(pcJson.get("issues").get(1).get("startDate").asText()).isEqualTo("2026-12-25");

    // 3. 共通開始日未指定（省略）→ 既存どおり開始日 null で作成される
    Map<String, Object> withoutDateReq = Map.of("projectId", projectId);
    MvcResult withoutDateRes =
        mockMvc
            .perform(
                post("/api/issue-templates/" + templateId + "/bulk-create")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(withoutDateReq)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode withoutDateJson =
        objectMapper.readTree(withoutDateRes.getResponse().getContentAsString());
    assertThat(withoutDateJson.get("createdCount").asInt()).isEqualTo(2);
    assertThat(withoutDateJson.get("issues").get(0).get("startDate").isNull()).isTrue();
    assertThat(withoutDateJson.get("issues").get(1).get("startDate").isNull()).isTrue();

    // 4. 不正な日付形式 → 400 Bad Request で拒否され、1 件も登録されない
    long countBeforeInvalid = issueRepository.count();
    Map<String, Object> invalidDateReq = new LinkedHashMap<>();
    invalidDateReq.put("projectId", projectId);
    invalidDateReq.put("startDate", "2026-99-99");
    mockMvc
        .perform(
            post("/api/issue-templates/" + templateId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidDateReq)))
        .andExpect(status().isBadRequest());
    assertThat(issueRepository.count()).isEqualTo(countBeforeInvalid);
  }

  private String registerAndGetToken(String username) throws Exception {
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

  private Long createProject(String token, String identifier) throws Exception {
    Map<String, Object> req =
        Map.of("identifier", identifier, "name", identifier, "publicProject", true);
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

  private Long createTwoItemTemplate(String token, Long projectId, String name) throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("name", name);
    req.put("active", true);
    req.put(
        "items",
        List.of(
            Map.of(
                "displayOrder",
                1,
                "trackerId",
                trackerId,
                "statusId",
                statusNewId,
                "priorityId",
                priorityId,
                "subject",
                "明細1"),
            Map.of(
                "displayOrder",
                2,
                "trackerId",
                trackerId,
                "statusId",
                statusNewId,
                "priorityId",
                priorityId,
                "subject",
                "明細2")));
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issue-templates")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }
}
