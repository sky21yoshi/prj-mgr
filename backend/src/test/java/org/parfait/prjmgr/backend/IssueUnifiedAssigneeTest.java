package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserGroupRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** チケットおよびテンプレート一括起票・一括編集・CSV・検索における担当者／担当グループ統合（完全排他）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueUnifiedAssigneeTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private UserGroupRepository userGroupRepository;
  @Autowired private IssueRepository issueRepository;
  @Autowired private IssueJournalRepository issueJournalRepository;

  private Long trackerId;
  private Long statusId;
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
    statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
  }

  @Test
  void singleIssueRejectsBothAssigneesAndRecordsDiffWhenSwitchingUserToGroup() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("u_single_" + suffix);
    Long projectId = createProject(auth.token(), "u-single-" + suffix);
    UserGroup group = createGroup("grp-single-" + suffix);

    // 同時指定は 400 Bad Request
    Map<String, Object> invalidReq =
        issuePayload(projectId, "同時指定NG", auth.userId(), group.getId());
    mockMvc
        .perform(
            post("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidReq)))
        .andExpect(status().isBadRequest());

    // 個人ユーザーで作成
    Long issueId = createIssue(auth.token(), projectId, "切替テスト", auth.userId(), null);

    // 個人ユーザー -> グループへ更新（同時指定でない排他切替）
    Map<String, Object> switchToGroup = issuePayload(projectId, "切替テスト", null, group.getId());
    mockMvc
        .perform(
            put("/api/issues/" + issueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(switchToGroup)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.assigneeId").doesNotExist())
        .andExpect(jsonPath("$.assigneeGroupId").value(group.getId()));

    List<IssueJournal> journals = issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(issueId);
    assertThat(journals).hasSize(1);
    assertThat(journals.get(0).getDetails())
        .extracting(d -> d.get("field"))
        .contains("assigneeId", "assigneeGroupId");
  }

  @Test
  void templateBulkCreateResolvesExclusiveCommonAndItemAssignees() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("u_tpl_" + suffix);
    Long projectId = createProject(auth.token(), "u-tpl-" + suffix);
    UserGroup group = createGroup("grp-tpl-" + suffix);

    // 3 明細テンプレート作成
    Map<String, Object> tplReq =
        Map.of(
            "projectId",
            projectId,
            "name",
            "排他テストテンプレート-" + suffix,
            "active",
            true,
            "items",
            List.of(
                Map.of(
                    "trackerId",
                    trackerId,
                    "statusId",
                    statusId,
                    "priorityId",
                    priorityId,
                    "subject",
                    "明細1"),
                Map.of(
                    "trackerId",
                    trackerId,
                    "statusId",
                    statusId,
                    "priorityId",
                    priorityId,
                    "subject",
                    "明細2"),
                Map.of(
                    "trackerId",
                    trackerId,
                    "statusId",
                    statusId,
                    "priorityId",
                    priorityId,
                    "subject",
                    "明細3")));
    MvcResult tplRes =
        mockMvc
            .perform(
                post("/api/issue-templates")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(tplReq)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode tplJson = objectMapper.readTree(tplRes.getResponse().getContentAsString());
    Long templateId = tplJson.get("id").asLong();
    Long item1Id = tplJson.get("items").get(0).get("id").asLong();
    Long item2Id = tplJson.get("items").get(1).get("id").asLong();
    Long item3Id = tplJson.get("items").get(2).get("id").asLong();

    // 共通で両方指定は 400
    Map<String, Object> invalidCommon =
        Map.of(
            "projectId", projectId, "assigneeId", auth.userId(), "assigneeGroupId", group.getId());
    mockMvc
        .perform(
            post("/api/issue-templates/" + templateId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidCommon)))
        .andExpect(status().isBadRequest());

    // 共通: group、明細1: 共通引継、明細2: 個人上書き、明細3: 未割り当てクリア
    Map<String, Object> bulkReq =
        Map.of(
            "projectId",
            projectId,
            "assigneeGroupId",
            group.getId(),
            "items",
            List.of(
                Map.of("templateItemId", item1Id, "included", true),
                Map.of("templateItemId", item2Id, "included", true, "assigneeId", auth.userId()),
                Map.of("templateItemId", item3Id, "included", true, "clearAssignee", true)));

    mockMvc
        .perform(
            post("/api/issue-templates/" + templateId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bulkReq)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.createdCount").value(3))
        .andExpect(jsonPath("$.issues[0].assigneeId").doesNotExist())
        .andExpect(jsonPath("$.issues[0].assigneeGroupId").value(group.getId()))
        .andExpect(jsonPath("$.issues[1].assigneeId").value(auth.userId()))
        .andExpect(jsonPath("$.issues[1].assigneeGroupId").doesNotExist())
        .andExpect(jsonPath("$.issues[2].assigneeId").doesNotExist())
        .andExpect(jsonPath("$.issues[2].assigneeGroupId").doesNotExist());
  }

  @Test
  void unassignedFilterBulkEditAutoSwitchAndCsvExclusiveRulesWork() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("u_all_" + suffix);
    String projectIdent = "u-all-" + suffix;
    Long projectId = createProject(auth.token(), projectIdent);
    UserGroup group = createGroup("grp-all-" + suffix);

    Long userIssueId = createIssue(auth.token(), projectId, "個人担当", auth.userId(), null);
    Long groupIssueId = createIssue(auth.token(), projectId, "グループ担当", null, group.getId());
    Long unassignedIssueId = createIssue(auth.token(), projectId, "未割り当て", null, null);

    // 1. GET /api/issues?unassigned=true は両方未設定のみ抽出
    mockMvc
        .perform(
            get("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .param("projectId", String.valueOf(projectId))
                .param("unassigned", "true"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].id").value(unassignedIssueId));

    // 2. 一括編集で個人担当チケットにグループを指定 -> 個人担当が自動クリアされて排他切替
    Map<String, Object> bulkEditReq =
        Map.of("issueIds", List.of(userIssueId), "assigneeGroupId", group.getId());
    mockMvc
        .perform(
            post("/api/issues/bulk-edit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bulkEditReq)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.issues[0].assigneeId").doesNotExist())
        .andExpect(jsonPath("$.issues[0].assigneeGroupId").value(group.getId()));

    // 一括編集の同時指定は 400
    Map<String, Object> bulkBothReq =
        Map.of(
            "issueIds",
            List.of(userIssueId),
            "assigneeId",
            auth.userId(),
            "assigneeGroupId",
            group.getId());
    mockMvc
        .perform(
            post("/api/issues/bulk-edit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bulkBothReq)))
        .andExpect(status().isBadRequest());

    // 3. CSV インポート同時指定は 400 ロールバック
    Map<String, Object> csvBothReq =
        Map.of(
            "mode",
            "CREATE_ONLY",
            "defaultProjectId",
            projectId,
            "presentColumns",
            Set.of("project", "tracker", "subject", "assignee", "assigneeGroup"),
            "rows",
            List.of(
                csvRow(
                    2, "", projectIdent, "Feature", "同時指定CSV", auth.username(), group.getName())));
    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(csvBothReq)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.details", hasSize(1)));

    // 4. CSV UPSERT 部分更新（assignee 列のみ含み、既存グループ担当チケットへ個人ユーザーを指定）-> グループ自動クリア＋履歴記録
    Map<String, Object> csvPartialUpsert =
        Map.of(
            "mode",
            "UPSERT",
            "defaultProjectId",
            projectId,
            "presentColumns",
            Set.of("id", "project", "assignee"),
            "rows",
            List.of(
                csvRow(
                    2, String.valueOf(groupIssueId), projectIdent, "", "", auth.username(), "")));
    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(csvPartialUpsert)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.updatedCount").value(1))
        .andExpect(jsonPath("$.issues[0].assigneeId").value(auth.userId()))
        .andExpect(jsonPath("$.issues[0].assigneeGroupId").doesNotExist());

    Issue reloaded = issueRepository.findById(groupIssueId).orElseThrow();
    assertThat(reloaded.getAssignee()).isNotNull();
    assertThat(reloaded.getAssigneeGroup()).isNull();
    List<IssueJournal> csvJournals =
        issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(groupIssueId);
    assertThat(csvJournals).hasSize(1);
    assertThat(csvJournals.get(0).getDetails())
        .extracting(d -> d.get("field"))
        .contains("assigneeId", "assigneeGroupId");

    // グループ直接一致検索の確認（userIssueId のみ）
    mockMvc
        .perform(
            get("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + auth.token())
                .param("projectId", String.valueOf(projectId))
                .param("assigneeGroupId", String.valueOf(group.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(userIssueId.intValue())));
  }

  private record AuthInfo(String token, Long userId, String username) {}

  private AuthInfo register(String username) throws Exception {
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
                                "User " + username,
                                "password",
                                "password123"))))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(
        json.get("accessToken").asText(), json.get("user").get("id").asLong(), username);
  }

  private Long createProject(String token, String identifier) throws Exception {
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
                                "description",
                                "",
                                "publicProject",
                                true))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private UserGroup createGroup(String name) {
    UserGroup g = new UserGroup();
    g.setName(name);
    g.setDescription("test group");
    return userGroupRepository.save(g);
  }

  private Map<String, Object> issuePayload(
      Long projectId, String subject, Long assigneeId, Long assigneeGroupId) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("projectId", projectId);
    map.put("trackerId", trackerId);
    map.put("statusId", statusId);
    map.put("priorityId", priorityId);
    map.put("subject", subject);
    map.put("description", "desc");
    map.put("assigneeId", assigneeId);
    map.put("assigneeGroupId", assigneeGroupId);
    map.put("doneRatio", 0);
    return map;
  }

  private Long createIssue(
      String token, Long projectId, String subject, Long assigneeId, Long assigneeGroupId)
      throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            issuePayload(projectId, subject, assigneeId, assigneeGroupId))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private Map<String, Object> csvRow(
      int rowNumber,
      String id,
      String project,
      String tracker,
      String subject,
      String assignee,
      String assigneeGroup) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("rowNumber", rowNumber);
    map.put("id", id);
    map.put("projectIdentifier", project);
    map.put("trackerName", tracker);
    map.put("statusName", "");
    map.put("priorityName", "");
    map.put("subject", subject);
    map.put("description", "");
    map.put("assigneeUsername", assignee);
    map.put("assigneeGroupName", assigneeGroup);
    map.put("versionName", "");
    map.put("parentId", "");
    map.put("startDate", "");
    map.put("dueDate", "");
    map.put("estimatedHours", "");
    map.put("doneRatio", "");
    return map;
  }
}
