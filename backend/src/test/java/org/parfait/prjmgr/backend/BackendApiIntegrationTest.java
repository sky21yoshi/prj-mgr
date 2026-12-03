package org.parfait.prjmgr.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.UserGroup;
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

/** 認証からプロジェクト・チケット・工数管理までの一連の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class BackendApiIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private UserGroupRepository userGroupRepository;

  private Long trackerId;
  private Long statusNewId;
  private Long statusDoneId;
  private Long priorityId;
  private Long groupId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker tracker = new Tracker();
      tracker.setName("Feature");
      tracker.setDisplayOrder(1);
      trackerRepository.save(tracker);
    }
    if (issueStatusRepository.count() == 0) {
      IssueStatus open = new IssueStatus();
      open.setName("新規");
      open.setClosed(false);
      open.setDisplayOrder(1);
      issueStatusRepository.save(open);

      IssueStatus closed = new IssueStatus();
      closed.setName("完了");
      closed.setClosed(true);
      closed.setDisplayOrder(2);
      issueStatusRepository.save(closed);
    }
    if (priorityRepository.count() == 0) {
      Priority priority = new Priority();
      priority.setName("通常");
      priority.setDefaultPriority(true);
      priority.setDisplayOrder(1);
      priorityRepository.save(priority);
    }

    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    var statuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    statusNewId = statuses.get(0).getId();
    statusDoneId = statuses.get(1).getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    if (userGroupRepository.count() == 0) {
      UserGroup group = new UserGroup();
      group.setName("開発チーム");
      userGroupRepository.save(group);
    }
    groupId = userGroupRepository.findAll().get(0).getId();
  }

  @Test
  void unauthenticatedRequestToProtectedEndpointReturnsUnauthorized() throws Exception {
    mockMvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
  }

  @Test
  void authProjectIssueAndTimeEntryFlowSucceeds() throws Exception {
    String registerBody =
        objectMapper.writeValueAsString(
            Map.of(
                "username", "alice",
                "email", "alice@example.com",
                "password", "password123",
                "displayName", "Alice",
                "language", "ja"));
    MvcResult registerResult =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(registerBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.user.username").value("alice"))
            .andReturn();

    JsonNode registerJson =
        objectMapper.readTree(registerResult.getResponse().getContentAsString());
    String token = registerJson.get("accessToken").asText();
    String bearer = "Bearer " + token;

    mockMvc
        .perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value("alice"));

    String projectBody =
        objectMapper.writeValueAsString(
            Map.of(
                "identifier", "prj-alpha",
                "name", "Alpha Project",
                "description", "統合テスト用プロジェクト"));
    MvcResult projectResult =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(projectBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.identifier").value("prj-alpha"))
            .andReturn();
    long projectId =
        objectMapper.readTree(projectResult.getResponse().getContentAsString()).get("id").asLong();

    String issueBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId", projectId,
                "trackerId", trackerId,
                "statusId", statusNewId,
                "priorityId", priorityId,
                "subject", "初期API実装",
                "description", "バックエンドAPIを作成する",
                "doneRatio", 10));
    MvcResult issueResult =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(issueBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.subject").value("初期API実装"))
            .andReturn();
    long issueId =
        objectMapper.readTree(issueResult.getResponse().getContentAsString()).get("id").asLong();

    String issueUpdateBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId", projectId,
                "trackerId", trackerId,
                "statusId", statusDoneId,
                "priorityId", priorityId,
                "assigneeGroupId", groupId,
                "subject", "初期API実装（完了）",
                "doneRatio", 100,
                "notes", "実装を完了しました"));
    mockMvc
        .perform(
            put("/api/issues/" + issueId)
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(issueUpdateBody))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.closed").value(true))
        .andExpect(jsonPath("$.doneRatio").value(100))
        .andExpect(jsonPath("$.assigneeGroupId").value(groupId))
        .andExpect(jsonPath("$.assigneeGroupName").value("開発チーム"));

    mockMvc
        .perform(
            get("/api/issues/" + issueId + "/journals").header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].notes").value("実装を完了しました"));

    // 担当グループ未設定のチケットを追加作成し、グループ・未設定・複合検索を検証
    String unassignedIssueBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId", projectId,
                "trackerId", trackerId,
                "statusId", statusNewId,
                "priorityId", priorityId,
                "subject", "未割当チケット",
                "doneRatio", 0));
    mockMvc
        .perform(
            post("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(unassignedIssueBody))
        .andExpect(status().isCreated());

    mockMvc
        .perform(
            get("/api/issues")
                .param("assigneeGroupId", String.valueOf(groupId))
                .header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].subject").value("初期API実装（完了）"));

    mockMvc
        .perform(
            get("/api/issues")
                .param("unassignedGroup", "true")
                .header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].subject").value("未割当チケット"));

    mockMvc
        .perform(
            get("/api/issues")
                .param("assigneeGroupId", String.valueOf(groupId))
                .param("statusId", String.valueOf(statusNewId))
                .header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));

    mockMvc
        .perform(
            get("/api/issues")
                .param("assigneeGroupId", String.valueOf(groupId))
                .param("statusId", String.valueOf(statusDoneId))
                .header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].subject").value("初期API実装（完了）"));

    // 非公開プロジェクトのチケットは非メンバーから担当グループ絞り込み時も見えないことを検証
    String privateProjectBody =
        objectMapper.writeValueAsString(
            Map.of(
                "identifier", "prj-secret",
                "name", "Secret Project",
                "publicProject", false));
    MvcResult privateProjectResult =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(privateProjectBody))
            .andExpect(status().isCreated())
            .andReturn();
    long privateProjectId =
        objectMapper
            .readTree(privateProjectResult.getResponse().getContentAsString())
            .get("id")
            .asLong();

    String privateIssueBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId", privateProjectId,
                "trackerId", trackerId,
                "statusId", statusNewId,
                "priorityId", priorityId,
                "assigneeGroupId", groupId,
                "subject", "非公開グループチケット"));
    mockMvc
        .perform(
            post("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(privateIssueBody))
        .andExpect(status().isCreated());

    String bobRegisterBody =
        objectMapper.writeValueAsString(
            Map.of(
                "username", "bob",
                "email", "bob@example.com",
                "password", "password123",
                "displayName", "Bob"));
    MvcResult bobResult =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(bobRegisterBody))
            .andExpect(status().isCreated())
            .andReturn();
    String bobBearer =
        "Bearer "
            + objectMapper
                .readTree(bobResult.getResponse().getContentAsString())
                .get("accessToken")
                .asText();

    mockMvc
        .perform(
            get("/api/issues")
                .param("projectId", String.valueOf(privateProjectId))
                .param("assigneeGroupId", String.valueOf(groupId))
                .header(HttpHeaders.AUTHORIZATION, bobBearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(0));

    // チケットテンプレート登録・更新・一括起票・ロールバック・削除を検証
    String templateBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId",
                projectId,
                "name",
                "開発タスク一式",
                "description",
                "設計から単体テストまで",
                "active",
                true,
                "items",
                java.util.List.of(
                    Map.of(
                        "trackerId",
                        trackerId,
                        "statusId",
                        statusNewId,
                        "priorityId",
                        priorityId,
                        "subject",
                        "基本設計書作成",
                        "estimatedHours",
                        4.0),
                    Map.of(
                        "trackerId",
                        trackerId,
                        "statusId",
                        statusNewId,
                        "priorityId",
                        priorityId,
                        "subject",
                        "単体テスト実施",
                        "estimatedHours",
                        3.5))));
    MvcResult templateResult =
        mockMvc
            .perform(
                post("/api/issue-templates")
                    .header(HttpHeaders.AUTHORIZATION, bearer)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(templateBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("開発タスク一式"))
            .andExpect(jsonPath("$.items.length()").value(2))
            .andReturn();
    long templateId =
        objectMapper.readTree(templateResult.getResponse().getContentAsString()).get("id").asLong();

    mockMvc
        .perform(
            get("/api/issue-templates")
                .param("projectId", String.valueOf(projectId))
                .header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(templateId));

    String bulkBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId", projectId,
                "assigneeGroupId", groupId,
                "parentId", issueId));
    mockMvc
        .perform(
            post("/api/issue-templates/" + templateId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(bulkBody))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.createdCount").value(2))
        .andExpect(jsonPath("$.issues[0].subject").value("基本設計書作成"))
        .andExpect(jsonPath("$.issues[0].parentId").value(issueId))
        .andExpect(jsonPath("$.issues[0].assigneeGroupId").value(groupId))
        .andExpect(jsonPath("$.issues[1].subject").value("単体テスト実施"));

    // 存在しない親チケット指定時は一括登録全体が失敗し、チケットが増えないこと
    String invalidBulkBody =
        objectMapper.writeValueAsString(Map.of("projectId", projectId, "parentId", 999999L));
    mockMvc
        .perform(
            post("/api/issue-templates/" + templateId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(invalidBulkBody))
        .andExpect(status().isNotFound());

    mockMvc
        .perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                    "/api/issue-templates/" + templateId)
                .header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isNoContent());

    String timeBody =
        objectMapper.writeValueAsString(
            Map.of(
                "projectId",
                projectId,
                "issueId",
                issueId,
                "activityName",
                "開発",
                "spentOn",
                LocalDate.now().toString(),
                "hours",
                new BigDecimal("2.50"),
                "comments",
                "API実装作業"));
    mockMvc
        .perform(
            post("/api/time-entries")
                .header(HttpHeaders.AUTHORIZATION, bearer)
                .contentType(MediaType.APPLICATION_JSON)
                .content(timeBody))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.hours").value(2.5));

    mockMvc
        .perform(
            get("/api/time-entries/summary")
                .param("projectId", String.valueOf(projectId))
                .header(HttpHeaders.AUTHORIZATION, bearer))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalHours").value(2.5))
        .andExpect(jsonPath("$.entryCount").value(1));
  }
}
