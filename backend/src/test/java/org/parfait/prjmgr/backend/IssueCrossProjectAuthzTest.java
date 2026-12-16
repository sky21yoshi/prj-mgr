package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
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
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** 親チケット・対象バージョン・関連チケット指定におけるプロジェクト横断認可（Cross-Project IDOR 対策）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueCrossProjectAuthzTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private RoleRepository roleRepository;
  @Autowired private IssueRepository issueRepository;
  @Autowired private IssueJournalRepository issueJournalRepository;

  private Long trackerId;
  private Long statusNewId;
  private Long statusCompletedId;
  private Long priorityId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    statusNewId = ensureStatus("新規", false, 1);
    statusCompletedId = ensureStatus("完了", true, 4);
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      p.setDefaultPriority(true);
      p.setDisplayOrder(1);
      priorityRepository.save(p);
    }
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
  }

  @Test
  void blocksCrossProjectParentIdorAcrossAllFourPathsAndAllowsAuthorizedAndExistingParent()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo victim = register("victim_" + suffix);
    AuthInfo attacker = register("attacker_" + suffix);

    Long victimPrivatePj = createProject(victim.token(), "victim-prv-" + suffix, false);
    String attackerPjIdent = "attacker-pj-" + suffix;
    Long attackerPj = createProject(attacker.token(), attackerPjIdent, true);

    Long secretParentId =
        createIssue(victim.token(), victimPrivatePj, null, "極秘親チケット題名", new BigDecimal("5.00"), 0);
    Long attackerIssueId =
        createIssue(attacker.token(), attackerPj, null, "攻撃者チケット", new BigDecimal("2.00"), 0);
    Long attackerTplId = createTemplate(attacker.token(), attackerPj, "攻撃者テンプレート");

    long issueCountBefore = issueRepository.count();

    // 1. 単体作成で権限のない非公開親チケットを指定 → 403、非公開題名非露出、親は無傷
    Map<String, Object> createAttack = new LinkedHashMap<>();
    createAttack.put("projectId", attackerPj);
    createAttack.put("trackerId", trackerId);
    createAttack.put("statusId", statusCompletedId);
    createAttack.put("priorityId", priorityId);
    createAttack.put("parentId", secretParentId);
    createAttack.put("subject", "不正子作成");
    createAttack.put("estimatedHours", new BigDecimal("99.00"));
    createAttack.put("doneRatio", 100);
    MvcResult createRes =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + attacker.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(createAttack)))
            .andExpect(status().isForbidden())
            .andReturn();
    assertThat(createRes.getResponse().getContentAsString()).doesNotContain("極秘親チケット題名");

    // 2. 単体更新で権限のない非公開親チケットへ付け替え → 403
    Map<String, Object> updateAttack = new LinkedHashMap<>();
    updateAttack.put("projectId", attackerPj);
    updateAttack.put("trackerId", trackerId);
    updateAttack.put("statusId", statusCompletedId);
    updateAttack.put("priorityId", priorityId);
    updateAttack.put("parentId", secretParentId);
    updateAttack.put("subject", "不正親付け替え");
    updateAttack.put("estimatedHours", new BigDecimal("99.00"));
    updateAttack.put("doneRatio", 100);
    mockMvc
        .perform(
            put("/api/issues/" + attackerIssueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + attacker.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(updateAttack)))
        .andExpect(status().isForbidden());

    // 3. テンプレート一括起票で権限のない非公開親チケットを指定 → 403、0 件登録
    Map<String, Object> bulkAttack = new LinkedHashMap<>();
    bulkAttack.put("projectId", attackerPj);
    bulkAttack.put("parentId", secretParentId);
    mockMvc
        .perform(
            post("/api/issue-templates/" + attackerTplId + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + attacker.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(bulkAttack)))
        .andExpect(status().isForbidden());

    // 4. CSV インポート（新規作成および UPSERT 更新）で権限のない非公開親チケットを指定 → 403、全件ロールバック
    Map<String, Object> csvCreateRow = new LinkedHashMap<>();
    csvCreateRow.put("rowNumber", 2);
    csvCreateRow.put("projectIdentifier", attackerPjIdent);
    csvCreateRow.put("trackerName", "Feature");
    csvCreateRow.put("statusName", "完了");
    csvCreateRow.put("priorityName", "通常");
    csvCreateRow.put("subject", "CSV不正子");
    csvCreateRow.put("parentId", String.valueOf(secretParentId));
    csvCreateRow.put("estimatedHours", "50.00");
    csvCreateRow.put("doneRatio", "100");
    Map<String, Object> csvCreateReq = new LinkedHashMap<>();
    csvCreateReq.put("mode", "CREATE_ONLY");
    csvCreateReq.put("defaultProjectId", attackerPj);
    csvCreateReq.put(
        "presentColumns",
        List.of(
            "project",
            "tracker",
            "status",
            "priority",
            "subject",
            "parentId",
            "estimatedHours",
            "doneRatio"));
    csvCreateReq.put("rows", List.of(csvCreateRow));
    mockMvc
        .perform(
            post("/api/issues/import")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + attacker.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(csvCreateReq)))
        .andExpect(status().isForbidden());

    // 非公開親チケットが一切改ざんされていないこと、余分なチケットが増えていないことを確認
    assertThat(issueRepository.count()).isEqualTo(issueCountBefore);
    Issue secretParentAfter = issueRepository.findById(secretParentId).orElseThrow();
    assertThat(secretParentAfter.getStatus().getId()).isEqualTo(statusNewId);
    assertThat(secretParentAfter.getEstimatedHours()).isEqualByComparingTo("5.00");
    assertThat(secretParentAfter.getDoneRatio()).isEqualTo((short) 0);
    assertThat(issueJournalRepository.findByIssueIdOrderByCreatedAtAsc(secretParentId)).isEmpty();

    // 5. 既存の親参照を維持したままの子チケット更新は子プロジェクトの権限で許可される
    Long devRoleId =
        roleRepository.findAll().stream()
            .filter(r -> r.getPermissions().contains("ISSUE_EDIT"))
            .findFirst()
            .map(Role::getId)
            .orElseThrow();
    addProjectMember(attacker.token(), attackerPj, victim.userId(), devRoleId);
    // 両プロジェクトの権限を持つ victim が正規にプロジェクト横断の子チケットを作成
    Long legitCrossChildId =
        createIssue(victim.token(), attackerPj, secretParentId, "正規横断子", new BigDecimal("3.00"), 0);
    // 子プロジェクトのみの権限を持つ attacker が parentId を維持したまま進捗率を更新 → 200 OK
    Map<String, Object> keepParentUpdate = new LinkedHashMap<>();
    keepParentUpdate.put("projectId", attackerPj);
    keepParentUpdate.put("trackerId", trackerId);
    keepParentUpdate.put("statusId", statusCompletedId);
    keepParentUpdate.put("priorityId", priorityId);
    keepParentUpdate.put("parentId", secretParentId);
    keepParentUpdate.put("subject", "正規横断子・完了");
    keepParentUpdate.put("estimatedHours", new BigDecimal("3.00"));
    keepParentUpdate.put("doneRatio", 100);
    mockMvc
        .perform(
            put("/api/issues/" + legitCrossChildId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + attacker.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(keepParentUpdate)))
        .andExpect(status().isOk());
  }

  @Test
  void enforcesVersionProjectMatchAndRelationTargetViewPermission() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("authz_owner_" + suffix);
    AuthInfo other = register("authz_other_" + suffix);

    Long pj1 = createProject(owner.token(), "authz-pj1-" + suffix, true);
    Long pj2Private = createProject(owner.token(), "authz-pj2-" + suffix, false);
    Long otherPj = createProject(other.token(), "authz-other-" + suffix, true);

    Long pj2VersionId = createVersion(owner.token(), pj2Private, "v2.0");
    Long pj1IssueId = createIssue(owner.token(), pj1, null, "PJ1チケット", null, 0);
    Long pj2SecretIssueId = createIssue(owner.token(), pj2Private, null, "PJ2非公開チケット", null, 0);
    Long otherIssueId = createIssue(other.token(), otherPj, null, "他者PJチケット", null, 0);

    // 1. 単体作成で別プロジェクトの versionId を指定 → 400 Bad Request
    Map<String, Object> badVerCreate = new LinkedHashMap<>();
    badVerCreate.put("projectId", pj1);
    badVerCreate.put("trackerId", trackerId);
    badVerCreate.put("statusId", statusNewId);
    badVerCreate.put("priorityId", priorityId);
    badVerCreate.put("versionId", pj2VersionId);
    badVerCreate.put("subject", "別PJバージョン作成");
    badVerCreate.put("doneRatio", 0);
    mockMvc
        .perform(
            post("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(badVerCreate)))
        .andExpect(status().isBadRequest());

    // 2. 単体更新で別プロジェクトの versionId を指定 → 400 Bad Request
    Map<String, Object> badVerUpdate = new LinkedHashMap<>(badVerCreate);
    badVerUpdate.put("subject", "別PJバージョン更新");
    mockMvc
        .perform(
            put("/api/issues/" + pj1IssueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(badVerUpdate)))
        .andExpect(status().isBadRequest());

    // 3. addRelation で閲覧権限のない非公開プロジェクトのチケットを指定 → 403 Forbidden
    Map<String, Object> secretRelReq =
        Map.of("issueToId", pj2SecretIssueId, "relationType", "relates");
    mockMvc
        .perform(
            post("/api/issues/" + otherIssueId + "/relations")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + other.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(secretRelReq)))
        .andExpect(status().isForbidden());

    // 4. addRelation で閲覧権限のある公開プロジェクトのチケットを指定 → 201 Created
    Map<String, Object> publicRelReq = Map.of("issueToId", pj1IssueId, "relationType", "relates");
    mockMvc
        .perform(
            post("/api/issues/" + otherIssueId + "/relations")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + other.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(publicRelReq)))
        .andExpect(status().isCreated());

    // 念のため関連一覧に 1 件だけ登録されていることを確認
    MvcResult relListRes =
        mockMvc
            .perform(
                get("/api/issues/" + otherIssueId + "/relations")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + other.token()))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(relListRes.getResponse().getContentAsString()).size())
        .isEqualTo(1);
  }

  private Long ensureStatus(String name, boolean closed, int order) {
    return issueStatusRepository
        .findByName(name)
        .orElseGet(
            () -> {
              IssueStatus s = new IssueStatus();
              s.setName(name);
              s.setClosed(closed);
              s.setDisplayOrder(order);
              return issueStatusRepository.save(s);
            })
        .getId();
  }

  private AuthInfo register(String username) throws Exception {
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
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(json.get("accessToken").asText(), json.get("user").get("id").asLong());
  }

  private Long createProject(String token, String identifier, boolean publicProject)
      throws Exception {
    Map<String, Object> req =
        Map.of("identifier", identifier, "name", identifier, "publicProject", publicProject);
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

  private void addProjectMember(String token, Long projectId, Long userId, Long roleId)
      throws Exception {
    Map<String, Object> req = Map.of("userId", userId, "roleIds", List.of(roleId));
    mockMvc
        .perform(
            put("/api/projects/" + projectId + "/members")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(status().isOk());
  }

  private Long createVersion(String token, Long projectId, String name) throws Exception {
    Map<String, Object> req = Map.of("name", name, "status", "OPEN");
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects/" + projectId + "/versions")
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
      Long parentId,
      String subject,
      BigDecimal estimatedHours,
      int doneRatio)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerId);
    req.put("statusId", statusNewId);
    req.put("priorityId", priorityId);
    if (parentId != null) {
      req.put("parentId", parentId);
    }
    req.put("subject", subject);
    if (estimatedHours != null) {
      req.put("estimatedHours", estimatedHours);
    }
    req.put("doneRatio", doneRatio);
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

  private Long createTemplate(String token, Long projectId, String name) throws Exception {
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
                "テンプレ明細")));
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

  private record AuthInfo(String token, Long userId) {}
}
