package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

/** 整合性・楽観ロック・バリデーション・集計バグ修正（BUG-H1, BUG-M2, BUG-M3, BUG-M6）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class UxConsistencyFixesTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  @Test
  void wikiRestoreHandlesSameContentAndExpectedVersionConflictAndIssueEnforcesLockVersion()
      throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = register("ux_h1_" + suffix);
    long projectId = createProject(token, "ux-h1-" + suffix);

    // Wiki ページを作成（v1）→ 内容変更（v2）→ v1 と同内容へ更新（v3）
    MvcResult createdWiki =
        mockMvc
            .perform(
                post("/api/projects/" + projectId + "/wiki")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(Map.of("title", "設計書", "content", "初版本文"))))
            .andExpect(status().isCreated())
            .andReturn();
    long pageId =
        objectMapper.readTree(createdWiki.getResponse().getContentAsString()).get("id").asLong();

    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/wiki/" + pageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "設計書", "content", "第2版本文", "expectedVersion", 1))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(2));

    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/wiki/" + pageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "設計書", "content", "初版本文", "expectedVersion", 2))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(3));

    // BUG-H1: 古い expectedVersion で復元すると 409 Conflict になること
    mockMvc
        .perform(
            post("/api/projects/" + projectId + "/wiki/" + pageId + "/revisions/2/restore")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .param("expectedVersion", "2"))
        .andExpect(status().isConflict());

    // BUG-H1: 現版 v3 と同一内容の v1 へ復元しても 409 にならず unchanged=true で 200 を返すこと
    mockMvc
        .perform(
            post("/api/projects/" + projectId + "/wiki/" + pageId + "/revisions/1/restore")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .param("expectedVersion", "3"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.unchanged").value(true))
        .andExpect(jsonPath("$.version").value(3));

    // BUG-H1: チケット更新で lockVersion が返却され、古い lockVersion で更新すると 409 になること
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    JsonNode issueNode =
        createIssueNode(
            token, projectId, trackerId, statusId, priorityId, "楽観ロック対象", null, null, null);
    long issueId = issueNode.get("id").asLong();
    int initialLockVersion = issueNode.get("lockVersion").asInt();

    // 正しい lockVersion なら更新成功し lockVersion がインクリメントされる
    MvcResult updatedIssue =
        mockMvc
            .perform(
                put("/api/issues/" + issueId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "projectId",
                                projectId,
                                "trackerId",
                                trackerId,
                                "statusId",
                                statusId,
                                "priorityId",
                                priorityId,
                                "subject",
                                "更新後題名",
                                "lockVersion",
                                initialLockVersion))))
            .andExpect(status().isOk())
            .andReturn();
    int nextLockVersion =
        objectMapper
            .readTree(updatedIssue.getResponse().getContentAsString())
            .get("lockVersion")
            .asInt();
    assertThat(nextLockVersion).isGreaterThan(initialLockVersion);

    // 古い lockVersion での更新は 409 Conflict
    mockMvc
        .perform(
            put("/api/issues/" + issueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "projectId",
                            projectId,
                            "trackerId",
                            trackerId,
                            "statusId",
                            statusId,
                            "priorityId",
                            priorityId,
                            "subject",
                            "競合上書き",
                            "lockVersion",
                            initialLockVersion))))
        .andExpect(status().isConflict());
  }

  @Test
  void rejectsNegativeAndOverflowEstimatedHoursAndSameBatchCsvMutualCycle() throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = register("ux_m23_" + suffix);
    long projectId = createProject(token, "ux-m23-" + suffix);
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    // テンプレート作成
    MvcResult tplRes =
        mockMvc
            .perform(
                post("/api/issue-templates")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "projectId",
                                projectId,
                                "name",
                                "検証テンプレート",
                                "active",
                                true,
                                "items",
                                List.of(
                                    Map.of(
                                        "displayOrder",
                                        1,
                                        "trackerId",
                                        trackerId,
                                        "statusId",
                                        statusId,
                                        "priorityId",
                                        priorityId,
                                        "subject",
                                        "明細1",
                                        "estimatedHours",
                                        new BigDecimal("2.00")))))))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode tplNode = objectMapper.readTree(tplRes.getResponse().getContentAsString());
    long templateId = tplNode.get("id").asLong();
    long itemId = tplNode.get("items").get(0).get("id").asLong();

    // BUG-M2: テンプレート一括起票で負の予定工数は 400 Bad Request
    mockMvc
        .perform(
            post("/api/issue-templates/" + templateId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "projectId",
                            projectId,
                            "items",
                            List.of(
                                Map.of(
                                    "templateItemId",
                                    itemId,
                                    "included",
                                    true,
                                    "estimatedHours",
                                    new BigDecimal("-1.50")))))))
        .andExpect(status().isBadRequest());

    // BUG-M2: 整数部 7 桁超過（NUMERIC(8,2) 超過）は 400 Bad Request
    mockMvc
        .perform(
            post("/api/issue-templates/" + templateId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "projectId",
                            projectId,
                            "items",
                            List.of(
                                Map.of(
                                    "templateItemId",
                                    itemId,
                                    "included",
                                    true,
                                    "estimatedHours",
                                    new BigDecimal("1000000.00")))))))
        .andExpect(status().isBadRequest());

    // BUG-M2: CSV インポートで整数部 7 桁超過は 400 Bad Request
    Map<String, Object> overflowRow = new LinkedHashMap<>();
    overflowRow.put("rowNumber", 2);
    overflowRow.put("subject", "桁あふれ");
    overflowRow.put("estimatedHours", "1000000");
    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "mode",
                            "CREATE_ONLY",
                            "defaultProjectId",
                            projectId,
                            "presentColumns",
                            List.of("subject", "estimatedHours"),
                            "rows",
                            List.of(overflowRow)))))
        .andExpect(status().isBadRequest());

    // BUG-M3: CSV UPSERT の同一バッチ内で #A -> parent=#B かつ #B -> parent=#A の相互循環を 400 で拒否
    long issueA =
        createIssueNode(token, projectId, trackerId, statusId, priorityId, "循環A", null, null, null)
            .get("id")
            .asLong();
    long issueB =
        createIssueNode(token, projectId, trackerId, statusId, priorityId, "循環B", null, null, null)
            .get("id")
            .asLong();

    Map<String, Object> rowA = new LinkedHashMap<>();
    rowA.put("rowNumber", 2);
    rowA.put("id", String.valueOf(issueA));
    rowA.put("subject", "循環A");
    rowA.put("parentId", String.valueOf(issueB));
    Map<String, Object> rowB = new LinkedHashMap<>();
    rowB.put("rowNumber", 3);
    rowB.put("id", String.valueOf(issueB));
    rowB.put("subject", "循環B");
    rowB.put("parentId", String.valueOf(issueA));

    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "mode",
                            "UPSERT",
                            "defaultProjectId",
                            projectId,
                            "presentColumns",
                            List.of("id", "subject", "parentId"),
                            "rows",
                            List.of(rowA, rowB)))))
        .andExpect(status().isBadRequest());
  }

  @Test
  void countsParentEstimatedHoursWhenChildIsInDifferentVersion() throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = register("ux_m6_" + suffix);
    long projectId = createProject(token, "ux-m6-" + suffix);
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    long versionA = createVersion(token, projectId, "v1.0");
    long versionB = createVersion(token, projectId, "v2.0");

    // 親チケットを v1.0、子チケットを v2.0 に配置（親は子からの自動集計で予定工数 6.00h になる）
    long parentId =
        createIssueNode(
                token,
                projectId,
                trackerId,
                statusId,
                priorityId,
                "親チケット",
                null,
                versionA,
                new BigDecimal("10.00"))
            .get("id")
            .asLong();
    createIssueNode(
        token,
        projectId,
        trackerId,
        statusId,
        priorityId,
        "子チケット",
        parentId,
        versionB,
        new BigDecimal("6.00"));

    // BUG-M6: 予実比較レポート（versionId=v1.0）で、子が v2.0 にいるため v1.0 側で親予定工数が 0 に落ちず 6.00h 計上されること
    MvcResult budgetRes =
        mockMvc
            .perform(
                get("/api/time-entries/report/budget")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .param("projectId", String.valueOf(projectId))
                    .param("versionId", String.valueOf(versionA)))
            .andExpect(status().isOk())
            .andReturn();
    BigDecimal budgetEstimated =
        objectMapper
            .readTree(budgetRes.getResponse().getContentAsString())
            .get("totalEstimatedHours")
            .decimalValue();
    assertThat(budgetEstimated).isEqualByComparingTo(new BigDecimal("6.00"));

    // BUG-M6: ロードマップの v1.0 でも同様に親予定工数 6.00h が計上されること
    MvcResult roadmapRes =
        mockMvc
            .perform(
                get("/api/projects/" + projectId + "/roadmap")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode versions =
        objectMapper.readTree(roadmapRes.getResponse().getContentAsString()).get("versions");
    BigDecimal v1Estimated = null;
    for (JsonNode v : versions) {
      if (v.get("id").asLong() == versionA) {
        v1Estimated = v.get("estimatedHoursTotal").decimalValue();
      }
    }
    assertThat(v1Estimated).isEqualByComparingTo(new BigDecimal("6.00"));
  }

  private void ensureMastersExist() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    if (issueStatusRepository.count() == 0) {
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
  }

  private String register(String username) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "username",
                                username,
                                "email",
                                username + "@example.com",
                                "displayName",
                                username,
                                "password",
                                "Pass1234!"))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper
        .readTree(res.getResponse().getContentAsString())
        .get("accessToken")
        .asText();
  }

  private long createProject(String token, String identifier) throws Exception {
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

  private long createVersion(String token, long projectId, String name) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects/" + projectId + "/versions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(Map.of("name", name, "status", "OPEN"))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private JsonNode createIssueNode(
      String token,
      long projectId,
      long trackerId,
      long statusId,
      long priorityId,
      String subject,
      Long parentId,
      Long versionId,
      BigDecimal estimatedHours)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("projectId", projectId);
    body.put("trackerId", trackerId);
    body.put("statusId", statusId);
    body.put("priorityId", priorityId);
    body.put("subject", subject);
    if (parentId != null) {
      body.put("parentId", parentId);
    }
    if (versionId != null) {
      body.put("versionId", versionId);
    }
    if (estimatedHours != null) {
      body.put("estimatedHours", estimatedHours);
    }
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }
}
