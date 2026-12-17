package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserGroupRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** チケット更新履歴の日本語ラベル表示・担当者 1 行統合・非公開親権限・単体編集全 13 項目記録の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueJournalJapaneseLabelsTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private IssueRepository issueRepository;
  @Autowired private IssueJournalRepository issueJournalRepository;
  @Autowired private UserRepository userRepository;
  @Autowired private UserGroupRepository userGroupRepository;

  private Long trackerFeatureId;
  private Long trackerIssueId;
  private Long statusNewId;
  private Long statusInProgressId;
  private Long statusCompletedId;
  private Long priorityNormalId;
  private Long priorityHighId;

  @BeforeEach
  void setUpMasters() {
    trackerFeatureId = ensureTracker("Feature", 1);
    trackerIssueId = ensureTracker("Issue", 2);
    statusNewId = ensureStatus("新規", false, 1);
    statusInProgressId = ensureStatus("進行中", false, 2);
    statusCompletedId = ensureStatus("完了", true, 4);
    priorityNormalId = ensurePriority("通常", true, 2);
    priorityHighId = ensurePriority("高", false, 3);
  }

  @Test
  void recordsAll13FieldsOnSingleUpdateAndFormatsJapaneseLabelsAndUnifiesAssignee()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("j_owner_" + suffix, "山田太郎");
    Long projectId = createProject(owner.token(), "j-pj-" + suffix, true);
    Long versionId = createVersion(owner.token(), projectId, "v1.0");
    Long groupId = createGroup(owner.token(), "開発チーム_" + suffix);
    Long parentId = createIssue(owner.token(), projectId, "親チケット題名", null);
    Long issueId = createIssue(owner.token(), projectId, "初期題名", null);

    // 1. 単体編集で全項目を更新（担当者にはグループを設定）
    Map<String, Object> update1 = new LinkedHashMap<>();
    update1.put("projectId", projectId);
    update1.put("trackerId", trackerIssueId);
    update1.put("statusId", statusInProgressId);
    update1.put("priorityId", priorityHighId);
    update1.put("parentId", parentId);
    update1.put("versionId", versionId);
    update1.put("subject", "更新後題名");
    update1.put("description", "詳細な説明文を追記しました");
    update1.put("assigneeGroupId", groupId);
    update1.put("startDate", "2026-12-20");
    update1.put("dueDate", "2026-12-30");
    update1.put("estimatedHours", new BigDecimal("4.00"));
    update1.put("doneRatio", 50);
    update1.put("notes", "全項目更新テスト");
    updateIssue(owner.token(), issueId, update1);

    // 2. 変更なし・コメント空で保存 → 履歴が増えないこと（update1 で自動入力された actualStartDate を保持）
    String todayIso = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Tokyo")).toString();
    Map<String, Object> noopUpdate = new LinkedHashMap<>(update1);
    noopUpdate.put("actualStartDate", todayIso);
    noopUpdate.put("notes", "");
    updateIssue(owner.token(), issueId, noopUpdate);

    // 3. 担当グループ → 個人ユーザーへ切替 → 「担当者」1 行に統合表示されること
    Map<String, Object> update2 = new LinkedHashMap<>(update1);
    update2.put("actualStartDate", todayIso);
    update2.remove("assigneeGroupId");
    update2.put("assigneeId", owner.userId());
    update2.put("notes", "");
    updateIssue(owner.token(), issueId, update2);

    JsonNode journals = getJournals(owner.token(), issueId);
    assertThat(journals.size()).isEqualTo(2);

    List<String> firstDisplay = toStringList(journals.get(0).get("displayDetails"));
    String todayStr = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Tokyo")).toString();
    assertThat(firstDisplay)
        .containsExactly(
            "トラッカー: Feature → Issue",
            "ステータス: 新規 → 進行中",
            "優先度: 通常 → 高",
            "題名: 初期題名 → 更新後題名",
            "説明を更新しました",
            "担当者: 未設定 → 開発チーム_" + suffix + "（グループ）",
            "対象バージョン: 未設定 → v1.0",
            "親チケット: 未設定 → #" + parentId + " 親チケット題名",
            "開始予定日: 未設定 → 2026-12-20",
            "期日: 未設定 → 2026-12-30",
            "開始日: 未設定 → " + todayStr,
            "予定工数: 未設定 → 4.00時間",
            "進捗率: 0% → 50%");

    List<String> secondDisplay = toStringList(journals.get(1).get("displayDetails"));
    assertThat(secondDisplay).containsExactly("担当者: 開発チーム_" + suffix + "（グループ） → 山田太郎");
  }

  @Test
  void enforcesPrivateParentVisibilityAndFallbacksForDeletedOrUnknownAndRollup() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("j_sec_owner_" + suffix, "所有者");
    AuthInfo viewer = register("j_sec_view_" + suffix, "閲覧者");

    Long publicProjectId = createProject(owner.token(), "j-pub-" + suffix, true);
    Long privateProjectId = createProject(owner.token(), "j-prv-" + suffix, false);

    Long privateParentId = createIssue(owner.token(), privateProjectId, "極秘親チケット題名", null);
    Long publicIssueId = createIssue(owner.token(), publicProjectId, "公開チケット", null);

    // 公開チケットの親に非公開プロジェクトのチケットを設定
    Map<String, Object> linkParent = new LinkedHashMap<>();
    linkParent.put("projectId", publicProjectId);
    linkParent.put("trackerId", trackerFeatureId);
    linkParent.put("statusId", statusNewId);
    linkParent.put("priorityId", priorityNormalId);
    linkParent.put("parentId", privateParentId);
    linkParent.put("subject", "公開チケット");
    linkParent.put("doneRatio", 0);
    updateIssue(owner.token(), publicIssueId, linkParent);

    // 過去履歴（削除済み参照・未知キー）を直接 DB へ投入してフォールバックを確認
    Issue publicIssueEntity = issueRepository.findById(publicIssueId).orElseThrow();
    User ownerEntity = userRepository.findById(owner.userId()).orElseThrow();
    IssueJournal legacyJournal = new IssueJournal();
    legacyJournal.setIssue(publicIssueEntity);
    legacyJournal.setUser(ownerEntity);
    legacyJournal.setNotes("過去データ");
    List<Map<String, Object>> legacyDetails = new ArrayList<>();
    legacyDetails.add(diff("statusId", 999999L, statusInProgressId));
    legacyDetails.add(diff("parentId", null, 888888L));
    legacyDetails.add(diff("customLegacyKey", null, "abc"));
    legacyJournal.setDetails(legacyDetails);
    issueJournalRepository.saveAndFlush(legacyJournal);

    // 所有者（非公開プロジェクト閲覧権限あり）には非公開親チケットの題名が表示される
    JsonNode ownerJournals = getJournals(owner.token(), publicIssueId);
    assertThat(toStringList(ownerJournals.get(0).get("displayDetails")))
        .containsExactly("親チケット: 未設定 → #" + privateParentId + " 極秘親チケット題名");

    // 閲覧者（非公開プロジェクト閲覧権限なし）には #ID のみ表示され、極秘題名は露出しない
    JsonNode viewerJournals = getJournals(viewer.token(), publicIssueId);
    List<String> viewerParentDisplay = toStringList(viewerJournals.get(0).get("displayDetails"));
    assertThat(viewerParentDisplay).containsExactly("親チケット: 未設定 → #" + privateParentId);
    assertThat(viewerParentDisplay.get(0)).doesNotContain("極秘親チケット題名");

    // 削除済み参照・未知キーのフォールバック
    List<String> legacyDisplay = toStringList(viewerJournals.get(1).get("displayDetails"));
    assertThat(legacyDisplay)
        .containsExactly(
            "ステータス: ID: 999999 → 進行中", "親チケット: 未設定 → #888888", "customLegacyKey: 未設定 → abc");

    // 親チケット自動反映（IssueRollupService）で記録された履歴も日本語ラベル表示される
    Long rollupParentId = createIssue(owner.token(), publicProjectId, "自動集計親", null);
    Map<String, Object> childReq = new LinkedHashMap<>();
    childReq.put("projectId", publicProjectId);
    childReq.put("trackerId", trackerFeatureId);
    childReq.put("statusId", statusCompletedId);
    childReq.put("priorityId", priorityNormalId);
    childReq.put("parentId", rollupParentId);
    childReq.put("subject", "自動集計子");
    childReq.put("estimatedHours", new BigDecimal("2.50"));
    childReq.put("doneRatio", 100);
    mockMvc
        .perform(
            post("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(childReq)))
        .andExpect(status().isCreated());

    JsonNode rollupJournals = getJournals(owner.token(), rollupParentId);
    assertThat(rollupJournals.size()).isEqualTo(1);
    String todayStr = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Tokyo")).toString();
    assertThat(toStringList(rollupJournals.get(0).get("displayDetails")))
        .containsExactly(
            "ステータス: 新規 → 完了",
            "予定工数: 未設定 → 2.50時間",
            "進捗率: 0% → 100%",
            "開始日: 未設定 → " + todayStr,
            "完了日: 未設定 → " + todayStr);
  }

  private Map<String, Object> diff(String field, Object oldVal, Object newVal) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("field", field);
    map.put("oldValue", oldVal);
    map.put("newValue", newVal);
    return map;
  }

  private List<String> toStringList(JsonNode arrayNode) {
    List<String> list = new ArrayList<>();
    for (JsonNode n : arrayNode) {
      list.add(n.asText());
    }
    return list;
  }

  private Long ensureTracker(String name, int order) {
    return trackerRepository.findAllByOrderByDisplayOrderAsc().stream()
        .filter(t -> name.equals(t.getName()))
        .findFirst()
        .orElseGet(
            () -> {
              Tracker t = new Tracker();
              t.setName(name);
              t.setDisplayOrder(order);
              return trackerRepository.save(t);
            })
        .getId();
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

  private Long ensurePriority(String name, boolean isDefault, int order) {
    return priorityRepository.findAllByOrderByDisplayOrderAsc().stream()
        .filter(p -> name.equals(p.getName()))
        .findFirst()
        .orElseGet(
            () -> {
              Priority p = new Priority();
              p.setName(name);
              p.setDefaultPriority(isDefault);
              p.setDisplayOrder(order);
              return priorityRepository.save(p);
            })
        .getId();
  }

  private AuthInfo register(String username, String displayName) throws Exception {
    Map<String, Object> req =
        Map.of(
            "username",
            username,
            "email",
            username + "@example.com",
            "password",
            "Password123!",
            "displayName",
            displayName);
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

  private Long createGroup(String token, String name) {
    UserGroup group = new UserGroup();
    group.setName(name);
    group.setDescription("テスト用グループ");
    return userGroupRepository.save(group).getId();
  }

  private Long createIssue(String token, Long projectId, String subject, Long parentId)
      throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerFeatureId);
    req.put("statusId", statusNewId);
    req.put("priorityId", priorityNormalId);
    if (parentId != null) {
      req.put("parentId", parentId);
    }
    req.put("subject", subject);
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
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private void updateIssue(String token, Long issueId, Map<String, Object> req) throws Exception {
    mockMvc
        .perform(
            put("/api/issues/" + issueId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(status().isOk());
  }

  private JsonNode getJournals(String token, Long issueId) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                get("/api/issues/" + issueId + "/journals")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private record AuthInfo(String token, Long userId) {}
}
