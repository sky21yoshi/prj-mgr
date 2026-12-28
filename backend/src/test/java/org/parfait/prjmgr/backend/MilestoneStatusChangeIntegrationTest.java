package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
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

/** マイルストーンのステータス変更・権限制御・ロック／完了割当禁止（035-milestone-status-change）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class MilestoneStatusChangeIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  @Test
  void patchesStatusPreservingOtherFieldsEnforcesPermissionsAndRejectsInvalidStatus()
      throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String managerToken = register("ms_mgr_" + suffix);
    String viewerToken = register("ms_vwr_" + suffix);

    long projectId = createProject(managerToken, "ms-pj-" + suffix, true);
    long otherProjectId = createProject(managerToken, "ms-oth-" + suffix, true);

    // プロジェクト詳細・ロードマップで管理者は canManage=true、閲覧者は false となること
    mockMvc
        .perform(
            get("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canManage").value(true));
    mockMvc
        .perform(
            get("/api/projects/" + projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canManage").value(false));
    mockMvc
        .perform(
            get("/api/projects/" + projectId + "/roadmap")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canManageVersions").value(true));
    mockMvc
        .perform(
            get("/api/projects/" + projectId + "/roadmap")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerToken))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.canManageVersions").value(false));

    // バージョン作成（期日・説明付き）
    long versionId =
        createVersion(managerToken, projectId, "v1.0", "初回リリース説明", LocalDate.of(2026, 12, 31));

    // PATCH で OPEN -> LOCKED -> CLOSED -> OPEN へ双方向変更し、名称・説明・期日が不変であること
    mockMvc
        .perform(
            patch("/api/projects/" + projectId + "/versions/" + versionId + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "LOCKED"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("LOCKED"))
        .andExpect(jsonPath("$.name").value("v1.0"))
        .andExpect(jsonPath("$.description").value("初回リリース説明"))
        .andExpect(jsonPath("$.dueDate").value("2026-12-31"));

    mockMvc
        .perform(
            patch("/api/projects/" + projectId + "/versions/" + versionId + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "CLOSED"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CLOSED"))
        .andExpect(jsonPath("$.name").value("v1.0"));

    // 同一ステータス（CLOSED -> CLOSED）も冪等に成功すること
    mockMvc
        .perform(
            patch("/api/projects/" + projectId + "/versions/" + versionId + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "CLOSED"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("CLOSED"));

    mockMvc
        .perform(
            patch("/api/projects/" + projectId + "/versions/" + versionId + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "OPEN"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("OPEN"));

    // 不正ステータス値は 400 Bad Request
    mockMvc
        .perform(
            patch("/api/projects/" + projectId + "/versions/" + versionId + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "INVALID"))))
        .andExpect(status().isBadRequest());

    // 非権限ユーザーによるステータス変更は 403 Forbidden
    mockMvc
        .perform(
            patch("/api/projects/" + projectId + "/versions/" + versionId + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "CLOSED"))))
        .andExpect(status().isForbidden());

    // 別プロジェクト ID 指定は 404 Not Found
    mockMvc
        .perform(
            patch("/api/projects/" + otherProjectId + "/versions/" + versionId + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + managerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "CLOSED"))))
        .andExpect(status().isNotFound());
  }

  @Test
  void blocksAssigningLockedOrClosedVersionWhileAllowingExistingRetentionAndUnassignment()
      throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = register("ms_asg_" + suffix);
    long projectId = createProject(token, "ms-asg-" + suffix, true);
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    long vOpen = createVersion(token, projectId, "v-open", null, null);
    long vClosed = createVersion(token, projectId, "v-closed", null, null);
    long vLocked = createVersion(token, projectId, "v-locked", null, null);

    // OPEN 中にチケットを作成して紐づけ
    long boundIssueId =
        createIssue(token, projectId, trackerId, statusId, priorityId, "既存紐づけチケット", vClosed);
    long otherIssueId =
        createIssue(token, projectId, trackerId, statusId, priorityId, "別チケット", vOpen);

    // v-closed を CLOSED、v-locked を LOCKED へ変更
    mockMvc
        .perform(
            patch("/api/projects/" + projectId + "/versions/" + vClosed + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "CLOSED"))))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            patch("/api/projects/" + projectId + "/versions/" + vLocked + "/status")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("status", "LOCKED"))))
        .andExpect(status().isOk());

    // FR-008: CLOSED / LOCKED バージョンへの新規チケット作成は 400
    mockMvc
        .perform(
            post("/api/issues")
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
                            "完了版へ新規作成",
                            "versionId",
                            vClosed))))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            post("/api/issues")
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
                            "ロック版へ新規作成",
                            "versionId",
                            vLocked))))
        .andExpect(status().isBadRequest());

    // FR-008: 別チケットのバージョンを CLOSED へ付け替える更新は 400
    mockMvc
        .perform(
            put("/api/issues/" + otherIssueId)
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
                            "付け替えNG",
                            "versionId",
                            vClosed))))
        .andExpect(status().isBadRequest());

    // FR-008: 既に vClosed に紐づいているチケットの他項目更新（同一バージョン維持）は 200 OK
    mockMvc
        .perform(
            put("/api/issues/" + boundIssueId)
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
                            "既存維持で題名更新",
                            "versionId",
                            vClosed))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.versionId").value(vClosed));

    // FR-008: 既存割当の解除（versionId=null）は 200 OK
    Map<String, Object> unassignBody = new LinkedHashMap<>();
    unassignBody.put("projectId", projectId);
    unassignBody.put("trackerId", trackerId);
    unassignBody.put("statusId", statusId);
    unassignBody.put("priorityId", priorityId);
    unassignBody.put("subject", "割当解除OK");
    unassignBody.put("versionId", null);
    MvcResult unassigned =
        mockMvc
            .perform(
                put("/api/issues/" + boundIssueId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(unassignBody)))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(unassigned.getResponse().getContentAsString())
                .get("versionId")
                .isNull())
        .isTrue();

    // FR-008: 一括編集で CLOSED バージョンを指定すると 400
    mockMvc
        .perform(
            post("/api/issues/bulk-edit")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("issueIds", List.of(otherIssueId), "versionId", vClosed))))
        .andExpect(status().isBadRequest());

    // FR-008: CSV インポートで CLOSED バージョンを指定すると 400
    Map<String, Object> csvRow = new LinkedHashMap<>();
    csvRow.put("rowNumber", 2);
    csvRow.put("subject", "CSV完了版割当NG");
    csvRow.put("versionName", "v-closed");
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
                            List.of("subject", "version"),
                            "rows",
                            List.of(csvRow)))))
        .andExpect(status().isBadRequest());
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

  private long createProject(String token, String identifier, boolean publicProject)
      throws Exception {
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
                                publicProject))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private long createVersion(
      String token, long projectId, String name, String description, LocalDate dueDate)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", name);
    body.put("status", "OPEN");
    if (description != null) {
      body.put("description", description);
    }
    if (dueDate != null) {
      body.put("dueDate", dueDate.toString());
    }
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects/" + projectId + "/versions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private long createIssue(
      String token,
      long projectId,
      long trackerId,
      long statusId,
      long priorityId,
      String subject,
      Long versionId)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("projectId", projectId);
    body.put("trackerId", trackerId);
    body.put("statusId", statusId);
    body.put("priorityId", priorityId);
    body.put("subject", subject);
    if (versionId != null) {
      body.put("versionId", versionId);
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
    JsonNode node = objectMapper.readTree(res.getResponse().getContentAsString());
    return node.get("id").asLong();
  }
}
