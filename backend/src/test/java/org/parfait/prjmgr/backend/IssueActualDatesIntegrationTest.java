package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.parfait.prjmgr.backend.entity.Issue;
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

/** チケット日付項目（開始予定日・開始日・完了日）の自動入力・未来日正規化・一括編集・CSV・親自動反映の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueActualDatesIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private IssueRepository issueRepository;

  private Long trackerFeatureId;
  private Long statusNewId;
  private Long statusInProgressId;
  private Long statusCompletedId;
  private Long statusRejectedId;
  private Long priorityNormalId;

  @BeforeEach
  void setUpMasters() {
    trackerFeatureId = ensureTracker("Feature", 1);
    statusNewId = ensureStatus("新規", false, 1);
    statusInProgressId = ensureStatus("進行中", false, 2);
    statusCompletedId = ensureStatus("完了", true, 4);
    statusRejectedId = ensureStatus("却下", true, 5);
    priorityNormalId = ensurePriority("通常", true, 2);
  }

  @Test
  void singleCreateUpdateAutoFillReCompletionRejectedFutureAndValidation() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndLogin("ad_user_" + suffix);
    Long projectId = createProject(token, "ad-pj-" + suffix);
    LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
    LocalDate pastStart = today.minusDays(5);
    LocalDate pastEnd = today.minusDays(3);

    // 1. 新規で作成 → actualStartDate / actualEndDate は null
    JsonNode created = createIssue(token, projectId, statusNewId, "新規チケット", null, null, null);
    Long issueId = created.get("id").asLong();
    assertThat(created.get("actualStartDate").isNull()).isTrue();
    assertThat(created.get("actualEndDate").isNull()).isTrue();

    // 2. 新規 → 進行中（空欄送信）→ 開始日に当日が自動補完される
    JsonNode inProgress =
        updateIssue(token, issueId, projectId, statusInProgressId, "新規チケット", null, null);
    assertThat(inProgress.get("actualStartDate").asText()).isEqualTo(today.toString());
    assertThat(inProgress.get("actualEndDate").isNull()).isTrue();

    // 2b. ステータス変更なし（進行中→進行中）で開始日を空欄送信 → 未設定へクリアできる
    JsonNode clearedStart =
        updateIssue(token, issueId, projectId, statusInProgressId, "新規チケット", null, null);
    assertThat(clearedStart.get("actualStartDate").isNull()).isTrue();

    // 3. 進行中（過去日に手動修正）→ 完了（過去完了日を手動指定）→ 手動指定優先
    JsonNode completedManual =
        updateIssue(token, issueId, projectId, statusCompletedId, "新規チケット", pastStart, pastEnd);
    assertThat(completedManual.get("actualStartDate").asText()).isEqualTo(pastStart.toString());
    assertThat(completedManual.get("actualEndDate").asText()).isEqualTo(pastEnd.toString());

    // 4. 完了 → 進行中へ差し戻し（自動クリアしない）→ 再度完了（前回値のまま送信）→ 完了日が当日上書きされる
    JsonNode reopened =
        updateIssue(token, issueId, projectId, statusInProgressId, "新規チケット", pastStart, pastEnd);
    assertThat(reopened.get("actualEndDate").asText()).isEqualTo(pastEnd.toString());

    JsonNode reCompleted =
        updateIssue(token, issueId, projectId, statusCompletedId, "新規チケット", pastStart, pastEnd);
    assertThat(reCompleted.get("actualStartDate").asText()).isEqualTo(pastStart.toString());
    assertThat(reCompleted.get("actualEndDate").asText()).isEqualTo(today.toString());

    // 5. 新規 → 却下 → 開始日は自動入力されない
    JsonNode rejectedTarget = createIssue(token, projectId, statusNewId, "却下テスト", null, null, null);
    JsonNode rejected =
        updateIssue(
            token,
            rejectedTarget.get("id").asLong(),
            projectId,
            statusRejectedId,
            "却下テスト",
            null,
            null);
    assertThat(rejected.get("actualStartDate").isNull()).isTrue();
    assertThat(rejected.get("actualEndDate").isNull()).isTrue();

    // 6. 未来日を指定して進行中へ作成 → 未入力扱いとなり当日が自動入力される
    JsonNode futureCreated =
        createIssue(token, projectId, statusInProgressId, "未来日テスト", null, today.plusDays(10), null);
    assertThat(futureCreated.get("actualStartDate").asText()).isEqualTo(today.toString());

    // 7. 実績日付の前後逆転（開始日 > 完了日）→ 400 エラー
    Map<String, Object> reversedReq = new LinkedHashMap<>();
    reversedReq.put("projectId", projectId);
    reversedReq.put("trackerId", trackerFeatureId);
    reversedReq.put("statusId", statusCompletedId);
    reversedReq.put("priorityId", priorityNormalId);
    reversedReq.put("subject", "逆転テスト");
    reversedReq.put("actualStartDate", today.minusDays(1).toString());
    reversedReq.put("actualEndDate", today.minusDays(5).toString());
    reversedReq.put("doneRatio", 100);
    mockMvc
        .perform(
            post("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(reversedReq)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void bulkEditCsvAndParentRollupAutoFillActualDates() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndLogin("ad_bulk_" + suffix);
    String projectIdentifier = "ad-bulk-" + suffix;
    Long projectId = createProject(token, projectIdentifier);
    LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));

    // 1. 一括編集: 新規 → 完了で開始日・完了日が自動入力される
    JsonNode bulkTarget = createIssue(token, projectId, statusNewId, "一括対象", null, null, null);
    Map<String, Object> bulkReq = new LinkedHashMap<>();
    bulkReq.put("issueIds", List.of(bulkTarget.get("id").asLong()));
    bulkReq.put("statusId", statusCompletedId);
    MvcResult bulkRes =
        mockMvc
            .perform(
                post("/api/issues/bulk-edit")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(bulkReq)))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode bulkUpdated = objectMapper.readTree(bulkRes.getResponse().getContentAsString());
    assertThat(bulkUpdated.get("issues").get(0).get("actualStartDate").asText())
        .isEqualTo(today.toString());
    assertThat(bulkUpdated.get("issues").get(0).get("actualEndDate").asText())
        .isEqualTo(today.toString());

    // 2. CSV エクスポートに actualStartDate / actualEndDate が含まれる
    MvcResult exportRes =
        mockMvc
            .perform(
                post("/api/issues/export")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("issueIds", List.of(bulkTarget.get("id").asLong())))))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode exportRows = objectMapper.readTree(exportRes.getResponse().getContentAsString());
    assertThat(exportRows.get(0).get("actualStartDate").asText()).isEqualTo(today.toString());
    assertThat(exportRows.get(0).get("actualEndDate").asText()).isEqualTo(today.toString());

    // 3. CSV インポート: ステータス「進行中」・開始日空欄で自動入力される
    Map<String, Object> csvRow = new LinkedHashMap<>();
    csvRow.put("rowNumber", 2);
    csvRow.put("id", "");
    csvRow.put("projectIdentifier", projectIdentifier);
    csvRow.put("trackerName", "Feature");
    csvRow.put("statusName", "進行中");
    csvRow.put("priorityName", "通常");
    csvRow.put("subject", "CSV起票チケット");
    csvRow.put("description", "");
    csvRow.put("assigneeUsername", "");
    csvRow.put("assigneeGroupName", "");
    csvRow.put("versionName", "");
    csvRow.put("parentId", "");
    csvRow.put("startDate", "2026-12-01");
    csvRow.put("dueDate", "2026-12-20");
    csvRow.put("actualStartDate", "");
    csvRow.put("actualEndDate", "");
    csvRow.put("estimatedHours", "");
    csvRow.put("doneRatio", "10");

    Map<String, Object> importReq = new LinkedHashMap<>();
    importReq.put("mode", "CREATE_ONLY");
    importReq.put("defaultProjectId", projectId);
    importReq.put(
        "presentColumns",
        List.of(
            "project",
            "tracker",
            "status",
            "priority",
            "subject",
            "startDate",
            "dueDate",
            "actualStartDate",
            "actualEndDate",
            "doneRatio"));
    importReq.put("rows", List.of(csvRow));
    MvcResult importRes =
        mockMvc
            .perform(
                post("/api/issues/import")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(importReq)))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode imported = objectMapper.readTree(importRes.getResponse().getContentAsString());
    assertThat(imported.get("issues").get(0).get("startDate").asText()).isEqualTo("2026-12-01");
    assertThat(imported.get("issues").get(0).get("actualStartDate").asText())
        .isEqualTo(today.toString());

    // 4. 親チケット自動反映: 親に未来日の開始日が DB 上残っていても子チケット完了時に安全に当日補完される
    JsonNode parent = createIssue(token, projectId, statusNewId, "親チケット", null, null, null);
    Long parentId = parent.get("id").asLong();
    Issue parentEntity = issueRepository.findById(parentId).orElseThrow();
    parentEntity.setActualStartDate(today.plusDays(7));
    issueRepository.saveAndFlush(parentEntity);

    createIssue(token, projectId, statusCompletedId, "子チケット", parentId, null, null);

    MvcResult parentGet =
        mockMvc
            .perform(
                get("/api/issues/" + parentId).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode updatedParent = objectMapper.readTree(parentGet.getResponse().getContentAsString());
    assertThat(updatedParent.get("statusName").asText()).isEqualTo("完了");
    assertThat(updatedParent.get("actualStartDate").asText()).isEqualTo(today.toString());
    assertThat(updatedParent.get("actualEndDate").asText()).isEqualTo(today.toString());
  }

  private JsonNode createIssue(
      String token,
      Long projectId,
      Long statusId,
      String subject,
      Long parentId,
      LocalDate actualStartDate,
      LocalDate actualEndDate)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerFeatureId);
    req.put("statusId", statusId);
    req.put("priorityId", priorityNormalId);
    if (parentId != null) {
      req.put("parentId", parentId);
    }
    req.put("subject", subject);
    if (actualStartDate != null) {
      req.put("actualStartDate", actualStartDate.toString());
    }
    if (actualEndDate != null) {
      req.put("actualEndDate", actualEndDate.toString());
    }
    req.put("doneRatio", 0);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private JsonNode updateIssue(
      String token,
      Long issueId,
      Long projectId,
      Long statusId,
      String subject,
      LocalDate actualStartDate,
      LocalDate actualEndDate)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerFeatureId);
    req.put("statusId", statusId);
    req.put("priorityId", priorityNormalId);
    req.put("subject", subject);
    if (actualStartDate != null) {
      req.put("actualStartDate", actualStartDate.toString());
    }
    if (actualEndDate != null) {
      req.put("actualEndDate", actualEndDate.toString());
    }
    req.put("doneRatio", 0);
    MvcResult res =
        mockMvc
            .perform(
                put("/api/issues/" + issueId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private String registerAndLogin(String username) throws Exception {
    Map<String, Object> reg = new LinkedHashMap<>();
    reg.put("username", username);
    reg.put("email", username + "@example.com");
    reg.put("password", "Password123!");
    reg.put("displayName", username);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(reg)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper
        .readTree(res.getResponse().getContentAsString())
        .get("accessToken")
        .asText();
  }

  private Long createProject(String token, String identifier) throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("name", "PJ " + identifier);
    req.put("identifier", identifier);
    req.put("description", "test");
    req.put("publicProject", true);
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

  private Long ensureTracker(String name, int order) {
    return trackerRepository.findAllByOrderByDisplayOrderAsc().stream()
        .filter(t -> name.equals(t.getName()))
        .findFirst()
        .map(Tracker::getId)
        .orElseGet(
            () -> {
              Tracker t = new Tracker();
              t.setName(name);
              t.setDisplayOrder(order);
              return trackerRepository.save(t).getId();
            });
  }

  private Long ensureStatus(String name, boolean closed, int order) {
    return issueStatusRepository
        .findByName(name)
        .map(IssueStatus::getId)
        .orElseGet(
            () -> {
              IssueStatus s = new IssueStatus();
              s.setName(name);
              s.setClosed(closed);
              s.setDisplayOrder(order);
              return issueStatusRepository.save(s).getId();
            });
  }

  private Long ensurePriority(String name, boolean isDefault, int order) {
    return priorityRepository.findAllByOrderByDisplayOrderAsc().stream()
        .filter(p -> name.equals(p.getName()))
        .findFirst()
        .map(Priority::getId)
        .orElseGet(
            () -> {
              Priority p = new Priority();
              p.setName(name);
              p.setDefaultPriority(isDefault);
              p.setDisplayOrder(order);
              return priorityRepository.save(p).getId();
            });
  }
}
