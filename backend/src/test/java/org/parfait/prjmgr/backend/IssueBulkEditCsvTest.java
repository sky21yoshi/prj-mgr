package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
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

/** チケット一括編集・CSV エクスポート・CSV 一括インポート API の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueBulkEditCsvTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private IssueRepository issueRepository;
  @Autowired private IssueJournalRepository issueJournalRepository;

  private Long trackerId;
  private Long priorityNormalId;
  private Long priorityHighId;
  private Long statusNewId;
  private Long statusInProgressId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    priorityNormalId = ensurePriority("通常", true, 1).getId();
    priorityHighId = ensurePriority("高", false, 2).getId();
    statusNewId = ensureStatus("新規", false, 1).getId();
    statusInProgressId = ensureStatus("進行中", false, 2).getId();
  }

  @Test
  void bulkEditUpdatesSelectedFieldsClearsOptionalFieldsAndRecordsJournals() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndGetToken("bulkedit_" + suffix);
    Long projectId = createProject(token, "bulk-edit-" + suffix, true);

    Long issue1Id = createIssue(token, projectId, "題名1-" + suffix, "2026-12-01", "2026-12-10");
    Long issue2Id = createIssue(token, projectId, "題名2-" + suffix, "2026-12-02", "2026-12-12");

    Map<String, Object> bulkRequest = new LinkedHashMap<>();
    bulkRequest.put("issueIds", List.of(issue1Id, issue2Id));
    bulkRequest.put("statusId", statusInProgressId);
    bulkRequest.put("priorityId", priorityHighId);
    bulkRequest.put("clearDueDate", true);
    bulkRequest.put("doneRatio", 60);
    bulkRequest.put("notes", "一括更新テスト");

    mockMvc
        .perform(
            post("/api/issues/bulk-edit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bulkRequest)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.updatedCount").value(2))
        .andExpect(jsonPath("$.issues", hasSize(2)));

    Issue updated1 = issueRepository.findById(issue1Id).orElseThrow();
    assertThat(updated1.getStatus().getId()).isEqualTo(statusInProgressId);
    assertThat(updated1.getPriority().getId()).isEqualTo(priorityHighId);
    assertThat(updated1.getDueDate()).isNull();
    assertThat(updated1.getStartDate()).isEqualTo(LocalDate.of(2026, 12, 1));
    assertThat(updated1.getDoneRatio()).isEqualTo((short) 60);

    List<IssueJournal> journals = issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(issue1Id);
    assertThat(journals).hasSize(1);
    assertThat(journals.get(0).getNotes()).isEqualTo("一括更新テスト");
    assertThat(journals.get(0).getDetails()).isNotEmpty();
  }

  @Test
  void bulkEditRollsBackAllIssuesWhenDateValidationFailsOrForbidden() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String ownerToken = registerAndGetToken("owner_" + suffix);
    String otherToken = registerAndGetToken("other_" + suffix);
    Long projectId = createProject(ownerToken, "bulk-rb-" + suffix, false);

    Long issue1Id = createIssue(ownerToken, projectId, "正常チケット", "2026-12-01", "2026-12-20");
    Long issue2Id = createIssue(ownerToken, projectId, "開始日が遅いチケット", "2026-12-15", "2026-12-25");

    // issue2 の開始日 (12/15) より前の期日 (12/10) を一括指定 -> 全件ロールバック
    Map<String, Object> invalidDateReq = new LinkedHashMap<>();
    invalidDateReq.put("issueIds", List.of(issue1Id, issue2Id));
    invalidDateReq.put("statusId", statusInProgressId);
    invalidDateReq.put("dueDate", "2026-12-10");

    mockMvc
        .perform(
            post("/api/issues/bulk-edit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidDateReq)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details", hasSize(1)));

    // issue1 もロールバックされて元のステータスのまま
    assertThat(issueRepository.findById(issue1Id).orElseThrow().getStatus().getId())
        .isEqualTo(statusNewId);

    // 権限のない別ユーザーからは 403 Forbidden
    Map<String, Object> forbiddenReq = Map.of("issueIds", List.of(issue1Id), "doneRatio", 50);
    mockMvc
        .perform(
            post("/api/issues/bulk-edit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(forbiddenReq)))
        .andExpect(status().isForbidden());
  }

  @Test
  void exportIssuesReturnsSelectedRowsAndEnforcesViewPermission() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String ownerToken = registerAndGetToken("exp_owner_" + suffix);
    String otherToken = registerAndGetToken("exp_other_" + suffix);
    String projectIdentifier = "exp-pj-" + suffix;
    Long projectId = createProject(ownerToken, projectIdentifier, false);

    Long issueId = createIssue(ownerToken, projectId, "エクスポート対象", "2026-12-01", "2026-12-10");

    mockMvc
        .perform(
            post("/api/issues/export")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("issueIds", List.of(issueId)))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].id").value(issueId))
        .andExpect(jsonPath("$[0].projectIdentifier").value(projectIdentifier))
        .andExpect(jsonPath("$[0].authorUsername").value("exp_owner_" + suffix));

    // 非公開プロジェクトのチケットを部外者がエクスポートしようとすると 403
    mockMvc
        .perform(
            post("/api/issues/export")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("issueIds", List.of(issueId)))))
        .andExpect(status().isForbidden());

    // 存在しないチケット ID は 404
    mockMvc
        .perform(
            post("/api/issues/export")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("issueIds", List.of(9999999L)))))
        .andExpect(status().isNotFound());
  }

  @Test
  void importIssuesSupportsCreateOnlyUpsertPartialColumnsAndAllOrNothingRollback()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String username = "imp_user_" + suffix;
    String token = registerAndGetToken(username);
    String pj1IdStr = "imp-pj1-" + suffix;
    String pj2IdStr = "imp-pj2-" + suffix;
    Long pj1Id = createProject(token, pj1IdStr, true);
    createProject(token, pj2IdStr, true);

    // 1. CREATE_ONLY モード（ID 列があっても無視して新規作成、ステータス・優先度省略時は既定適用）
    Map<String, Object> createOnlyReq =
        Map.of(
            "mode",
            "CREATE_ONLY",
            "defaultProjectId",
            pj1Id,
            "presentColumns",
            Set.of("id", "tracker", "subject", "description"),
            "rows",
            List.of(
                row(
                    2,
                    "9999",
                    "",
                    "Feature",
                    "",
                    "",
                    "新規作成タスク1",
                    "初期説明",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "")));

    MvcResult createdRes =
        mockMvc
            .perform(
                post("/api/issues/import")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(createOnlyReq)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalCount").value(1))
            .andExpect(jsonPath("$.createdCount").value(1))
            .andExpect(jsonPath("$.updatedCount").value(0))
            .andReturn();

    Long createdIssueId =
        objectMapper
            .readTree(createdRes.getResponse().getContentAsString())
            .path("issues")
            .get(0)
            .path("id")
            .asLong();

    // 2. UPSERT モード: 既存チケットの description を列あり空欄でクリア、tracker は列なしのため維持、＋新規行を同時取り込み
    Map<String, Object> upsertReq =
        Map.of(
            "mode",
            "UPSERT",
            "defaultProjectId",
            pj1Id,
            "presentColumns",
            Set.of("id", "project", "status", "subject", "description", "doneRatio"),
            "rows",
            List.of(
                row(
                    2,
                    String.valueOf(createdIssueId),
                    pj1IdStr,
                    "",
                    "進行中",
                    "",
                    "更新後タイトル",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "80")));

    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(upsertReq)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalCount").value(1))
        .andExpect(jsonPath("$.createdCount").value(0))
        .andExpect(jsonPath("$.updatedCount").value(1));

    Issue updated = issueRepository.findById(createdIssueId).orElseThrow();
    assertThat(updated.getSubject()).isEqualTo("更新後タイトル");
    assertThat(updated.getDescription()).isNull();
    assertThat(updated.getStatus().getId()).isEqualTo(statusInProgressId);
    assertThat(updated.getDoneRatio()).isEqualTo((short) 80);
    assertThat(issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(createdIssueId)).hasSize(1);

    // 3. All-or-Nothing ロールバック: プロジェクト移動不一致 + 不正進捗率 + 正常行 -> すべてロールバック
    long countBefore = issueRepository.count();
    Map<String, Object> invalidUpsertReq =
        Map.of(
            "mode",
            "UPSERT",
            "defaultProjectId",
            pj1Id,
            "presentColumns",
            Set.of("id", "project", "tracker", "subject", "doneRatio"),
            "rows",
            List.of(
                row(
                    2,
                    "",
                    pj1IdStr,
                    "Feature",
                    "",
                    "",
                    "ロールバックされる新規行",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "10"),
                row(
                    3,
                    String.valueOf(createdIssueId),
                    pj2IdStr,
                    "Feature",
                    "",
                    "",
                    "別PJ移動エラー行",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "150")));

    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidUpsertReq)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details", hasSize(2)));

    // 正常行も含めて 1 件も増えていないこと
    assertThat(issueRepository.count()).isEqualTo(countBefore);
  }

  @Test
  void bulkEditRejectsCrossProjectVersionAndUpsertRejectsDuplicateIds() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndGetToken("edge_" + suffix);
    String pj1Ident = "edge-pj1-" + suffix;
    String pj2Ident = "edge-pj2-" + suffix;
    Long pj1Id = createProject(token, pj1Ident, true);
    Long pj2Id = createProject(token, pj2Ident, true);

    // pj1 専用のバージョンを作成
    MvcResult verRes =
        mockMvc
            .perform(
                post("/api/projects/" + pj1Id + "/versions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("name", "v1.0-" + suffix, "status", "OPEN"))))
            .andExpect(status().isCreated())
            .andReturn();
    Long pj1VersionId =
        objectMapper.readTree(verRes.getResponse().getContentAsString()).get("id").asLong();

    Long issuePj1 = createIssue(token, pj1Id, "PJ1チケット", "2026-12-01", "2026-12-10");
    Long issuePj2 = createIssue(token, pj2Id, "PJ2チケット", "2026-12-01", "2026-12-10");

    // プロジェクト跨ぎで pj1 のバージョンを指定 -> 400 ロールバック
    Map<String, Object> crossVersionReq = new LinkedHashMap<>();
    crossVersionReq.put("issueIds", List.of(issuePj1, issuePj2));
    crossVersionReq.put("versionId", pj1VersionId);
    crossVersionReq.put("doneRatio", 40);

    mockMvc
        .perform(
            post("/api/issues/bulk-edit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(crossVersionReq)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details", hasSize(1)));

    // pj1 のチケットもロールバックされ、進捗率 0 のまま
    assertThat(issueRepository.findById(issuePj1).orElseThrow().getDoneRatio()).isZero();

    // CSV UPSERT で同一チケット ID を重複指定 -> 400 ロールバック
    Map<String, Object> duplicateIdReq =
        Map.of(
            "mode",
            "UPSERT",
            "defaultProjectId",
            pj1Id,
            "presentColumns",
            Set.of("id", "project", "subject"),
            "rows",
            List.of(
                row(
                    2,
                    String.valueOf(issuePj1),
                    pj1Ident,
                    "",
                    "",
                    "",
                    "更新案1",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    ""),
                row(
                    3,
                    String.valueOf(issuePj1),
                    pj1Ident,
                    "",
                    "",
                    "",
                    "更新案2",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "")));

    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(duplicateIdReq)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details", hasSize(1)));

    // 元の題名が維持されていること
    assertThat(issueRepository.findById(issuePj1).orElseThrow().getSubject()).isEqualTo("PJ1チケット");
  }

  private Map<String, Object> row(
      int rowNumber,
      String id,
      String project,
      String tracker,
      String status,
      String priority,
      String subject,
      String description,
      String assignee,
      String group,
      String version,
      String parentId,
      String startDate,
      String dueDate,
      String estimatedHours,
      String doneRatio) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("rowNumber", rowNumber);
    map.put("id", id);
    map.put("projectIdentifier", project);
    map.put("trackerName", tracker);
    map.put("statusName", status);
    map.put("priorityName", priority);
    map.put("subject", subject);
    map.put("description", description);
    map.put("assigneeUsername", assignee);
    map.put("assigneeGroupName", group);
    map.put("versionName", version);
    map.put("parentId", parentId);
    map.put("startDate", startDate);
    map.put("dueDate", dueDate);
    map.put("estimatedHours", estimatedHours);
    map.put("doneRatio", doneRatio);
    return map;
  }

  private IssueStatus ensureStatus(String name, boolean closed, int order) {
    return issueStatusRepository.findAllByOrderByDisplayOrderAsc().stream()
        .filter(s -> name.equals(s.getName()))
        .findFirst()
        .orElseGet(
            () -> {
              IssueStatus status = new IssueStatus();
              status.setName(name);
              status.setClosed(closed);
              status.setDisplayOrder(order);
              return issueStatusRepository.save(status);
            });
  }

  private Priority ensurePriority(String name, boolean isDefault, int order) {
    return priorityRepository.findAllByOrderByDisplayOrderAsc().stream()
        .filter(p -> name.equals(p.getName()))
        .findFirst()
        .orElseGet(
            () -> {
              Priority priority = new Priority();
              priority.setName(name);
              priority.setDefaultPriority(isDefault);
              priority.setDisplayOrder(order);
              return priorityRepository.save(priority);
            });
  }

  private String registerAndGetToken(String username) throws Exception {
    MvcResult result =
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
                                "User " + username,
                                "password",
                                "password123"))))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
    return json.get("accessToken").asText();
  }

  private Long createProject(String token, String identifier, boolean isPublic) throws Exception {
    MvcResult result =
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
                                "Project " + identifier,
                                "description",
                                "desc",
                                "publicProject",
                                isPublic))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
  }

  private Long createIssue(
      String token, Long projectId, String subject, String startDate, String dueDate)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("projectId", projectId);
    body.put("trackerId", trackerId);
    body.put("statusId", statusNewId);
    body.put("priorityId", priorityNormalId);
    body.put("subject", subject);
    body.put("description", "desc");
    body.put("startDate", startDate);
    body.put("dueDate", dueDate);
    body.put("doneRatio", 0);
    MvcResult result =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
  }
}
