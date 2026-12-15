package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** 親チケットへの子チケットのステータス・予定工数・進捗率自動反映および保護機能の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueParentRollupTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private IssueJournalRepository issueJournalRepository;

  private Long trackerId;
  private Long priorityId;
  private Long statusNewId;
  private Long statusInProgressId;
  private Long statusCompletedId;
  private Long statusRejectedId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    ensureStatus("新規", false, 1);
    ensureStatus("進行中", false, 2);
    ensureStatus("レビュー中", false, 3);
    ensureStatus("完了", true, 4);
    ensureStatus("却下", true, 5);
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      p.setDefaultPriority(true);
      p.setDisplayOrder(1);
      priorityRepository.save(p);
    }
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    statusNewId = issueStatusRepository.findByName("新規").orElseThrow().getId();
    statusInProgressId = issueStatusRepository.findByName("進行中").orElseThrow().getId();
    statusCompletedId = issueStatusRepository.findByName("完了").orElseThrow().getId();
    statusRejectedId = issueStatusRepository.findByName("却下").orElseThrow().getId();
  }

  private void ensureStatus(String name, boolean closed, int order) {
    if (issueStatusRepository.findByName(name).isEmpty()) {
      IssueStatus s = new IssueStatus();
      s.setName(name);
      s.setClosed(closed);
      s.setDisplayOrder(order);
      issueStatusRepository.save(s);
    }
  }

  @Test
  void rollsUpStatusHoursProgressIgnoresRejectedProtectsParentAndRecordsJournals()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("rollup_basic_" + suffix);
    Long projectId = createProject(auth.token(), "rollup-basic-" + suffix);

    // 親チケット作成（初期工数 9.0h、子なし）
    Long parentId =
        createIssue(auth.token(), projectId, statusNewId, null, "親A", new BigDecimal("9.00"), 0);
    JsonNode initialParent = getIssue(auth.token(), parentId);
    assertThat(initialParent.get("hasChildren").asBoolean()).isFalse();

    // 子1（新規, 2.0h, 0%）作成 → 親は子合計 2.00h で上書き、ステータス新規、進捗0%、hasChildren=true
    Long child1 =
        createIssue(
            auth.token(), projectId, statusNewId, parentId, "子A-1", new BigDecimal("2.00"), 0);
    JsonNode parentAfterC1 = getIssue(auth.token(), parentId);
    assertThat(parentAfterC1.get("hasChildren").asBoolean()).isTrue();
    assertThat(parentAfterC1.get("statusName").asText()).isEqualTo("新規");
    assertThat(new BigDecimal(parentAfterC1.get("estimatedHours").asText()))
        .isEqualByComparingTo("2.00");
    assertThat(parentAfterC1.get("doneRatio").asInt()).isEqualTo(0);

    // 子2（新規, 6.0h, 0%）作成 → 親は 8.00h、新規、0%
    Long child2 =
        createIssue(
            auth.token(), projectId, statusNewId, parentId, "子A-2", new BigDecimal("6.00"), 0);
    JsonNode parentAfterC2 = getIssue(auth.token(), parentId);
    assertThat(parentAfterC2.get("statusName").asText()).isEqualTo("新規");
    assertThat(new BigDecimal(parentAfterC2.get("estimatedHours").asText()))
        .isEqualByComparingTo("8.00");

    // 子1を進行中 50%、子2を完了 100% へ更新 → 親は進行中、8.00h、((2*50+6*100)/8)=87.5→88%
    updateIssue(
        auth.token(),
        child1,
        projectId,
        statusInProgressId,
        parentId,
        "子A-1",
        new BigDecimal("2.00"),
        50);
    updateIssue(
        auth.token(),
        child2,
        projectId,
        statusCompletedId,
        parentId,
        "子A-2",
        new BigDecimal("6.00"),
        100);
    JsonNode parentMixed = getIssue(auth.token(), parentId);
    assertThat(parentMixed.get("statusName").asText()).isEqualTo("進行中");
    assertThat(new BigDecimal(parentMixed.get("estimatedHours").asText()))
        .isEqualByComparingTo("8.00");
    assertThat(parentMixed.get("doneRatio").asInt()).isEqualTo(88);

    // 子1を却下へ更新 → 却下は全項目から除外、子2（完了, 6.0h, 100%）のみで親は完了・6.00h・100%
    updateIssue(
        auth.token(),
        child1,
        projectId,
        statusRejectedId,
        parentId,
        "子A-1",
        new BigDecimal("2.00"),
        50);
    JsonNode parentAfterReject1 = getIssue(auth.token(), parentId);
    assertThat(parentAfterReject1.get("statusName").asText()).isEqualTo("完了");
    assertThat(new BigDecimal(parentAfterReject1.get("estimatedHours").asText()))
        .isEqualByComparingTo("6.00");
    assertThat(parentAfterReject1.get("doneRatio").asInt()).isEqualTo(100);

    int journalCountBeforeAllRejected =
        issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(parentId).size();
    assertThat(journalCountBeforeAllRejected).isGreaterThanOrEqualTo(3);

    // 子2も却下へ更新 → 全子却下のため親は現状維持、不要な履歴も増えない
    updateIssue(
        auth.token(),
        child2,
        projectId,
        statusRejectedId,
        parentId,
        "子A-2",
        new BigDecimal("6.00"),
        100);
    JsonNode parentAllRejected = getIssue(auth.token(), parentId);
    assertThat(parentAllRejected.get("statusName").asText()).isEqualTo("完了");
    assertThat(new BigDecimal(parentAllRejected.get("estimatedHours").asText()))
        .isEqualByComparingTo("6.00");
    assertThat(parentAllRejected.get("doneRatio").asInt()).isEqualTo(100);
    assertThat(issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(parentId))
        .hasSize(journalCountBeforeAllRejected);

    // 子持ち親に対する手動更新では題名のみ反映され、ステータス・工数・進捗率は自動集計値が維持される
    JsonNode manualUpdateRes =
        updateIssue(
            auth.token(),
            parentId,
            projectId,
            statusNewId,
            null,
            "親A（題名更新）",
            new BigDecimal("99.00"),
            10);
    assertThat(manualUpdateRes.get("subject").asText()).isEqualTo("親A（題名更新）");
    assertThat(manualUpdateRes.get("statusName").asText()).isEqualTo("完了");
    assertThat(new BigDecimal(manualUpdateRes.get("estimatedHours").asText()))
        .isEqualByComparingTo("6.00");
    assertThat(manualUpdateRes.get("doneRatio").asInt()).isEqualTo(100);
    assertThat(manualUpdateRes.get("hasChildren").asBoolean()).isTrue();
  }

  @Test
  void avoidsDivisionByZeroUsingSimpleAverageWhenEstimatedHoursAbsent() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("rollup_zero_" + suffix);
    Long projectId = createProject(auth.token(), "rollup-zero-" + suffix);

    Long parentId = createIssue(auth.token(), projectId, statusNewId, null, "工数なし親", null, 0);
    createIssue(auth.token(), projectId, statusInProgressId, parentId, "工数なし子1", null, 20);
    createIssue(auth.token(), projectId, statusCompletedId, parentId, "工数なし子2", null, 80);

    JsonNode parent = getIssue(auth.token(), parentId);
    assertThat(parent.get("statusName").asText()).isEqualTo("進行中");
    assertThat(parent.get("estimatedHours").isNull()).isTrue();
    assertThat(parent.get("doneRatio").asInt()).isEqualTo(50);
  }

  @Test
  void propagatesAcrossThreeLevelsHandlesDeleteReparentAndCyclesSafely() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("rollup_deep_" + suffix);
    Long projectId = createProject(auth.token(), "rollup-deep-" + suffix);

    Long grandParent = createIssue(auth.token(), projectId, statusNewId, null, "祖父", null, 0);
    Long parentB = createIssue(auth.token(), projectId, statusNewId, null, "別親B", null, 0);
    Long child =
        createIssue(
            auth.token(), projectId, statusNewId, grandParent, "子", new BigDecimal("1.00"), 0);
    Long grandChild =
        createIssue(auth.token(), projectId, statusNewId, child, "孫", new BigDecimal("4.00"), 0);

    // 孫を完了 100% へ更新 → 子も完了 4.00h 100% → 祖父も完了 4.00h 100% へ連鎖反映
    updateIssue(
        auth.token(),
        grandChild,
        projectId,
        statusCompletedId,
        child,
        "孫",
        new BigDecimal("4.00"),
        100);
    assertThat(getIssue(auth.token(), child).get("statusName").asText()).isEqualTo("完了");
    assertThat(getIssue(auth.token(), grandParent).get("statusName").asText()).isEqualTo("完了");
    assertThat(getIssue(auth.token(), grandParent).get("doneRatio").asInt()).isEqualTo(100);

    // もう1件の孫（新規 4.00h 0%）を追加 → 子と祖父が 進行中・8.00h・50% になる
    Long grandChild2 =
        createIssue(auth.token(), projectId, statusNewId, child, "孫2", new BigDecimal("4.00"), 0);
    assertThat(getIssue(auth.token(), grandParent).get("statusName").asText()).isEqualTo("進行中");
    assertThat(getIssue(auth.token(), grandParent).get("doneRatio").asInt()).isEqualTo(50);

    // 孫2を別親Bへ付け替え → 旧祖父は完了 4.00h 100% に戻り、新親Bは新規 4.00h 0% に更新
    updateIssue(
        auth.token(),
        grandChild2,
        projectId,
        statusNewId,
        parentB,
        "孫2",
        new BigDecimal("4.00"),
        0);
    assertThat(getIssue(auth.token(), grandParent).get("statusName").asText()).isEqualTo("完了");
    assertThat(getIssue(auth.token(), grandParent).get("doneRatio").asInt()).isEqualTo(100);
    assertThat(new BigDecimal(getIssue(auth.token(), parentB).get("estimatedHours").asText()))
        .isEqualByComparingTo("4.00");

    // 孫2を削除してもエラーなく処理完了
    mockMvc
        .perform(
            delete("/api/issues/" + grandChild2)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token()))
        .andExpect(status().isNoContent());

    // 循環参照データでも更新時に無限ループせず安全に完了すること
    Long cycleA = createIssue(auth.token(), projectId, statusNewId, null, "循環A", null, 0);
    Long cycleB =
        createIssue(auth.token(), projectId, statusNewId, cycleA, "循環B", new BigDecimal("2.00"), 0);
    jdbcTemplate.update("UPDATE issues SET parent_id = ? WHERE id = ?", cycleB, cycleA);
    updateIssue(
        auth.token(),
        cycleB,
        projectId,
        statusCompletedId,
        cycleA,
        "循環B更新",
        new BigDecimal("2.00"),
        100);
    assertThat(getIssue(auth.token(), cycleB).get("subject").asText()).isEqualTo("循環B更新");
  }

  @Test
  void integratesWithBulkEditCsvImportAndTemplateBulkCreate() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("rollup_bulk_" + suffix);
    String projectIdentifier = "rollup-bulk-" + suffix;
    Long projectId = createProject(auth.token(), projectIdentifier);

    Long parentId = createIssue(auth.token(), projectId, statusNewId, null, "一括親", null, 0);
    Long child1 =
        createIssue(
            auth.token(), projectId, statusNewId, parentId, "一括子1", new BigDecimal("2.00"), 0);
    Long child2 =
        createIssue(
            auth.token(), projectId, statusNewId, parentId, "一括子2", new BigDecimal("2.00"), 0);

    // 親と子1を同時に一括編集（親への 完了/100% 指定は無視され、子1の完了が親へ進行中/50%として反映される）
    Map<String, Object> bulkEditReq = new LinkedHashMap<>();
    bulkEditReq.put("issueIds", List.of(parentId, child1));
    bulkEditReq.put("statusId", statusCompletedId);
    bulkEditReq.put("doneRatio", 100);
    bulkEditReq.put("notes", "一括編集テスト");
    MvcResult bulkRes =
        mockMvc
            .perform(
                post("/api/issues/bulk-edit")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(bulkEditReq)))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode bulkJson = objectMapper.readTree(bulkRes.getResponse().getContentAsString());
    JsonNode parentInResp = bulkJson.get("issues").get(0);
    assertThat(parentInResp.get("id").asLong()).isEqualTo(parentId);
    assertThat(parentInResp.get("statusName").asText()).isEqualTo("進行中");
    assertThat(parentInResp.get("doneRatio").asInt()).isEqualTo(50);

    // CSV インポート（UPSERT）で親の3項目変更は無視され、子2の完了が親へ完了/100%として反映される
    Map<String, Object> parentRow = new LinkedHashMap<>();
    parentRow.put("rowNumber", 2);
    parentRow.put("id", String.valueOf(parentId));
    parentRow.put("projectIdentifier", projectIdentifier);
    parentRow.put("trackerName", "Feature");
    parentRow.put("statusName", "新規");
    parentRow.put("priorityName", "通常");
    parentRow.put("subject", "一括親CSV題名");
    parentRow.put("estimatedHours", "99.00");
    parentRow.put("doneRatio", "0");

    Map<String, Object> child2Row = new LinkedHashMap<>();
    child2Row.put("rowNumber", 3);
    child2Row.put("id", String.valueOf(child2));
    child2Row.put("projectIdentifier", projectIdentifier);
    child2Row.put("trackerName", "Feature");
    child2Row.put("statusName", "完了");
    child2Row.put("priorityName", "通常");
    child2Row.put("subject", "一括子2");
    child2Row.put("parentId", String.valueOf(parentId));
    child2Row.put("estimatedHours", "2.00");
    child2Row.put("doneRatio", "100");

    Map<String, Object> csvReq = new LinkedHashMap<>();
    csvReq.put("mode", "UPSERT");
    csvReq.put("defaultProjectId", projectId);
    csvReq.put(
        "presentColumns",
        List.of(
            "id",
            "project",
            "tracker",
            "status",
            "priority",
            "subject",
            "parentId",
            "estimatedHours",
            "doneRatio"));
    csvReq.put("rows", List.of(parentRow, child2Row));
    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(csvReq)))
        .andExpect(status().isOk());

    JsonNode parentAfterCsv = getIssue(auth.token(), parentId);
    assertThat(parentAfterCsv.get("subject").asText()).isEqualTo("一括親CSV題名");
    assertThat(parentAfterCsv.get("statusName").asText()).isEqualTo("完了");
    assertThat(new BigDecimal(parentAfterCsv.get("estimatedHours").asText()))
        .isEqualByComparingTo("4.00");
    assertThat(parentAfterCsv.get("doneRatio").asInt()).isEqualTo(100);

    // テンプレート一括起票（親子セット化）でも親の予定工数が子の合計に自動反映される
    Map<String, Object> tplReq = new LinkedHashMap<>();
    tplReq.put("projectId", projectId);
    tplReq.put("name", "ロールアップ用テンプレート");
    tplReq.put("active", true);
    tplReq.put(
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
                "テンプレ親",
                "estimatedHours",
                10.0),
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
                "テンプレ子1",
                "estimatedHours",
                1.5),
            Map.of(
                "displayOrder",
                3,
                "trackerId",
                trackerId,
                "statusId",
                statusNewId,
                "priorityId",
                priorityId,
                "subject",
                "テンプレ子2",
                "estimatedHours",
                2.5)));
    MvcResult tplRes =
        mockMvc
            .perform(
                post("/api/issue-templates")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(tplReq)))
            .andExpect(status().isCreated())
            .andReturn();
    Long templateId =
        objectMapper.readTree(tplRes.getResponse().getContentAsString()).get("id").asLong();

    Map<String, Object> bulkCreateReq = new LinkedHashMap<>();
    bulkCreateReq.put("projectId", projectId);
    bulkCreateReq.put("createParentChildSet", true);
    MvcResult bulkCreateRes =
        mockMvc
            .perform(
                post("/api/issue-templates/" + templateId + "/bulk-create")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(bulkCreateReq)))
            .andExpect(status().isCreated())
            .andReturn();
    Long tplParentId =
        objectMapper
            .readTree(bulkCreateRes.getResponse().getContentAsString())
            .get("issues")
            .get(0)
            .get("id")
            .asLong();
    JsonNode tplParent = getIssue(auth.token(), tplParentId);
    assertThat(new BigDecimal(tplParent.get("estimatedHours").asText()))
        .isEqualByComparingTo("4.00");
    assertThat(tplParent.get("statusName").asText()).isEqualTo("新規");
    assertThat(tplParent.get("hasChildren").asBoolean()).isTrue();
    List<IssueJournal> tplParentJournals =
        issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(tplParentId);
    assertThat(tplParentJournals).isNotEmpty();
  }

  private JsonNode getIssue(String token, Long id) throws Exception {
    MvcResult res =
        mockMvc
            .perform(get("/api/issues/" + id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private Long createIssue(
      String token,
      Long projectId,
      Long statusId,
      Long parentId,
      String subject,
      BigDecimal estimatedHours,
      int doneRatio)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("projectId", projectId);
    body.put("trackerId", trackerId);
    body.put("statusId", statusId);
    body.put("priorityId", priorityId);
    body.put("parentId", parentId);
    body.put("subject", subject);
    body.put("description", "desc");
    body.put("estimatedHours", estimatedHours);
    body.put("doneRatio", doneRatio);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private JsonNode updateIssue(
      String token,
      Long id,
      Long projectId,
      Long statusId,
      Long parentId,
      String subject,
      BigDecimal estimatedHours,
      int doneRatio)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("projectId", projectId);
    body.put("trackerId", trackerId);
    body.put("statusId", statusId);
    body.put("priorityId", priorityId);
    body.put("parentId", parentId);
    body.put("subject", subject);
    body.put("description", "desc");
    body.put("estimatedHours", estimatedHours);
    body.put("doneRatio", doneRatio);
    MvcResult res =
        mockMvc
            .perform(
                put("/api/issues/" + id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private AuthInfo register(String username) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("username", username);
    body.put("email", username + "@example.com");
    body.put("password", "Password123!");
    body.put("displayName", username);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(json.get("accessToken").asText(), json.get("user").get("id").asLong());
  }

  private Long createProject(String token, String identifier) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("identifier", identifier);
    body.put("name", "PJ " + identifier);
    body.put("description", "rollup test project");
    body.put("publicProject", true);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private record AuthInfo(String token, Long userId) {}
}
