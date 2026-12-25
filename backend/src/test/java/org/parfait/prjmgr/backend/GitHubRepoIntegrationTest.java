package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.service.GitHubApiClient;
import org.parfait.prjmgr.backend.service.SecretCryptoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** GitHub リポジトリ連携設定・接続確認・Webhook 受信・チケット紐付け・自動完了化の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class GitHubRepoIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private SecretCryptoService secretCryptoService;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  @MockitoBean private GitHubApiClient gitHubApiClient;

  private Long trackerFeatureId;
  private Long statusNewId;
  private Long statusInProgressId;
  private Long statusCompletedId;
  private Long priorityNormalId;

  @BeforeEach
  void setUpMasters() {
    trackerFeatureId = ensureTracker("Feature", 1);
    statusNewId = ensureStatus("新規", false, 1);
    statusInProgressId = ensureStatus("進行中", false, 2);
    statusCompletedId = ensureStatus("完了", true, 4);
    priorityNormalId = ensurePriority("通常", true, 2);
  }

  @Test
  void repositorySettingsAuthzMaskingAndConnectionTestWork() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String ownerToken = registerAndLogin("gh_owner_" + suffix);
    String outsiderToken = registerAndLogin("gh_out_" + suffix);
    Long privateProjectId = createProject(ownerToken, "gh-prv-" + suffix, false);

    // 1. 連携設定を登録（PAT あり）
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("owner", "octocat");
    req.put("repoName", "private-repo");
    req.put("targetBranch", "main");
    req.put("accessToken", "ghp_SecretToken123456");
    req.put("clearAccessToken", false);
    req.put("webhookSecret", "webhook-secret-12345");

    MvcResult saveRes =
        mockMvc
            .perform(
                put("/api/projects/" + privateProjectId + "/repository")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andReturn();
    String saveBody = saveRes.getResponse().getContentAsString();
    assertThat(saveBody).doesNotContain("ghp_SecretToken123456");
    assertThat(saveBody).doesNotContain("webhook-secret-12345");
    JsonNode repoJson = objectMapper.readTree(saveBody);
    assertThat(repoJson.get("hasAccessToken").asBoolean()).isTrue();
    assertThat(repoJson.get("hasWebhookSecret").asBoolean()).isTrue();
    assertThat(repoJson.get("webhookPath").asText()).startsWith("/webhooks/github/");

    // 2. 接続テスト（復号済み PAT が GitHubApiClient へ渡される）
    when(gitHubApiClient.testConnection(
            eq("octocat"), eq("private-repo"), eq("main"), eq("ghp_SecretToken123456")))
        .thenReturn(new GitHubApiClient.ConnectionResult(true, "接続に成功しました。"));
    MvcResult testRes =
        mockMvc
            .perform(
                post("/api/projects/" + privateProjectId + "/repository/test")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(testRes.getResponse().getContentAsString())
                .get("success")
                .asBoolean())
        .isTrue();

    // 3. PAT クリア更新 → hasAccessToken=false、接続テスト時は null で呼ばれる
    req.put("accessToken", "");
    req.put("clearAccessToken", true);
    req.put("webhookSecret", "");
    MvcResult updateRes =
        mockMvc
            .perform(
                put("/api/projects/" + privateProjectId + "/repository")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(updateRes.getResponse().getContentAsString())
                .get("hasAccessToken")
                .asBoolean())
        .isFalse();
    when(gitHubApiClient.testConnection(eq("octocat"), eq("private-repo"), eq("main"), isNull()))
        .thenReturn(new GitHubApiClient.ConnectionResult(true, "パブリック接続成功"));
    mockMvc
        .perform(
            post("/api/projects/" + privateProjectId + "/repository/test")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
        .andExpect(status().isOk());

    // 4. 非公開プロジェクトの部外者は閲覧・変更・削除いずれも 403
    mockMvc
        .perform(
            get("/api/projects/" + privateProjectId + "/repository")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            put("/api/projects/" + privateProjectId + "/repository")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            delete("/api/projects/" + privateProjectId + "/repository")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
        .andExpect(status().isForbidden());

    // 5. 公開プロジェクトでも PROJECT_MANAGE を持たない閲覧ユーザーには webhookPath 等をマスクする
    Long publicProjectId = createProject(ownerToken, "gh-pub-" + suffix, true);
    Map<String, Object> pubReq = new LinkedHashMap<>();
    pubReq.put("owner", "octocat");
    pubReq.put("repoName", "public-repo");
    pubReq.put("targetBranch", "main");
    pubReq.put("clearAccessToken", false);
    pubReq.put("webhookSecret", "public-webhook-secret-12345");
    mockMvc
        .perform(
            put("/api/projects/" + publicProjectId + "/repository")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pubReq)))
        .andExpect(status().isOk());

    MvcResult ownerGetRes =
        mockMvc
            .perform(
                get("/api/projects/" + publicProjectId + "/repository")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(ownerGetRes.getResponse().getContentAsString())
                .get("webhookPath")
                .asText())
        .startsWith("/webhooks/github/");

    MvcResult outsiderGetRes =
        mockMvc
            .perform(
                get("/api/projects/" + publicProjectId + "/repository")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode outsiderJson =
        objectMapper.readTree(outsiderGetRes.getResponse().getContentAsString());
    assertThat(outsiderJson.get("webhookPath").isNull()).isTrue();
    assertThat(outsiderJson.get("lastWebhookMessage").isNull()).isTrue();
  }

  @Test
  void webhookSignatureVerificationIdempotencyLinkingAndAutoCloseWithRollupWork() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String ownerToken = registerAndLogin("gh_wh_" + suffix);
    Long projectA = createProject(ownerToken, "gh-pja-" + suffix, true);
    Long projectB = createProject(ownerToken, "gh-pjb-" + suffix, true);

    String webhookSecret = "super-secret-key-98765";
    Map<String, Object> repoReq = new LinkedHashMap<>();
    repoReq.put("owner", "parfait");
    repoReq.put("repoName", "prj-mgr");
    repoReq.put("targetBranch", "main");
    repoReq.put("clearAccessToken", false);
    repoReq.put("webhookSecret", webhookSecret);
    MvcResult repoRes =
        mockMvc
            .perform(
                put("/api/projects/" + projectA + "/repository")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(repoReq)))
            .andExpect(status().isOk())
            .andReturn();
    String webhookPath =
        objectMapper
            .readTree(repoRes.getResponse().getContentAsString())
            .get("webhookPath")
            .asText();

    // チケット作成: 親チケット + 子チケット（A 内）、子持ち親保護検証用チケット（A 内）、既完了チケット（A 内）、参照のみチケット（A 内）、別プロジェクトチケット（B 内）
    Long parentId = createIssue(ownerToken, projectA, statusNewId, "親タスク", null);
    Long childId = createIssue(ownerToken, projectA, statusInProgressId, "子タスク", parentId);
    Long protectedParentId = createIssue(ownerToken, projectA, statusNewId, "直接クローズ保護親タスク", null);
    createIssue(ownerToken, projectA, statusInProgressId, "未完了子タスク", protectedParentId);
    Long alreadyClosedId = createIssue(ownerToken, projectA, statusCompletedId, "既完了タスク", null);
    Long refOnlyId = createIssue(ownerToken, projectA, statusInProgressId, "参照のみタスク", null);
    Long otherProjectIssueId =
        createIssue(ownerToken, projectB, statusInProgressId, "別PJタスク", null);

    // 1. 不正署名は 401 拒否
    byte[] pingBody = "{\"zen\":\"Keep it logically awesome.\"}".getBytes(StandardCharsets.UTF_8);
    mockMvc
        .perform(
            post(webhookPath)
                .header("X-GitHub-Event", "ping")
                .header("X-Hub-Signature-256", "sha256=invalid")
                .contentType(MediaType.APPLICATION_JSON)
                .content(pingBody))
        .andExpect(status().isUnauthorized());

    // 2. 正当な ping は 200 OK
    mockMvc
        .perform(
            post(webhookPath)
                .header("X-GitHub-Event", "ping")
                .header(
                    "X-Hub-Signature-256",
                    secretCryptoService.computeGitHubSignature(webhookSecret, pingBody))
                .contentType(MediaType.APPLICATION_JSON)
                .content(pingBody))
        .andExpect(status().isOk());

    // 3. 対象外ブランチ（develop）への push はスキップ
    byte[] otherBranchBody =
        objectMapper.writeValueAsBytes(
            Map.of(
                "ref",
                "refs/heads/develop",
                "commits",
                List.of(
                    Map.of(
                        "id",
                        "0000000000000000000000000000000000000001",
                        "message",
                        "fixes #" + childId,
                        "timestamp",
                        "2026-12-18T15:00:00+09:00",
                        "url",
                        "https://github.com/parfait/prj-mgr/commit/0000001",
                        "author",
                        Map.of("name", "Dev", "email", "dev@example.com")))));
    MvcResult skipRes =
        mockMvc
            .perform(
                post(webhookPath)
                    .header("X-GitHub-Event", "push")
                    .header(
                        "X-Hub-Signature-256",
                        secretCryptoService.computeGitHubSignature(webhookSecret, otherBranchBody))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(otherBranchBody))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(skipRes.getResponse().getContentAsString())
                .get("status")
                .asText())
        .isEqualTo("SKIPPED_BRANCH");

    // 4. 対象ブランチ（main）への push: 子チケット自動完了 + 親自動集計 + 子持ち親直接クローズ保護 + 既完了非更新 + 参照のみ紐付け + 別PJ無視
    int alreadyClosedJournalsBefore = getIssueJournals(ownerToken, alreadyClosedId).size();
    String commitSha = "a1b2c3d4e5f60000000000000000000000000001";
    byte[] pushBody =
        objectMapper.writeValueAsBytes(
            Map.of(
                "ref",
                "refs/heads/main",
                "commits",
                List.of(
                    Map.of(
                        "id",
                        commitSha,
                        "message",
                        "refs #"
                            + refOnlyId
                            + ", fixes #"
                            + childId
                            + ", fixes #"
                            + protectedParentId
                            + ", resolves #"
                            + alreadyClosedId
                            + ", closes #"
                            + otherProjectIssueId
                            + ", fixes #999999",
                        "timestamp",
                        "2026-12-18T15:20:00+09:00",
                        "url",
                        "https://github.com/parfait/prj-mgr/commit/" + commitSha,
                        "author",
                        Map.of("name", "Dev", "email", "gh_wh_" + suffix + "@example.com")))));
    String pushSig = secretCryptoService.computeGitHubSignature(webhookSecret, pushBody);
    MvcResult pushRes =
        mockMvc
            .perform(
                post(webhookPath)
                    .header("X-GitHub-Event", "push")
                    .header("X-Hub-Signature-256", pushSig)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(pushBody))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode pushJson = objectMapper.readTree(pushRes.getResponse().getContentAsString());
    assertThat(pushJson.get("importedCount").asInt()).isEqualTo(1);
    assertThat(pushJson.get("closedIssueCount").asInt()).isEqualTo(1);

    // 同一 push を再送しても冪等にスキップ（importedCount=0, closedIssueCount=0）
    MvcResult resendRes =
        mockMvc
            .perform(
                post(webhookPath)
                    .header("X-GitHub-Event", "push")
                    .header("X-Hub-Signature-256", pushSig)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(pushBody))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode resendJson = objectMapper.readTree(resendRes.getResponse().getContentAsString());
    assertThat(resendJson.get("importedCount").asInt()).isEqualTo(0);
    assertThat(resendJson.get("closedIssueCount").asInt()).isEqualTo(0);

    // 子チケットは「完了」・進捗率 100%・完了日当日
    LocalDate today = LocalDate.now(ZoneId.of("Asia/Tokyo"));
    JsonNode childIssue = getIssue(ownerToken, childId);
    assertThat(childIssue.get("statusName").asText()).isEqualTo("完了");
    assertThat(childIssue.get("doneRatio").asInt()).isEqualTo(100);
    assertThat(childIssue.get("actualEndDate").asText()).isEqualTo(today.toString());

    // 親チケットも自動集計で「完了」・進捗率 100%・完了日当日へ連動
    JsonNode parentIssue = getIssue(ownerToken, parentId);
    assertThat(parentIssue.get("statusName").asText()).isEqualTo("完了");
    assertThat(parentIssue.get("doneRatio").asInt()).isEqualTo(100);
    assertThat(parentIssue.get("actualEndDate").asText()).isEqualTo(today.toString());

    // 子チケットを持つ未完了の親チケットへ直接 fixes が来てもステータスは上書きされず、コミット紐付けのみ記録される
    JsonNode protectedParentIssue = getIssue(ownerToken, protectedParentId);
    assertThat(protectedParentIssue.get("statusName").asText()).isNotEqualTo("完了");
    MvcResult protectedParentCommitsRes =
        mockMvc
            .perform(
                get("/api/issues/" + protectedParentId + "/commits")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(protectedParentCommitsRes.getResponse().getContentAsString())
                .size())
        .isEqualTo(1);

    // 既に完了済みのチケットへ resolves が来てもコミット紐付けのみ行われ、重複履歴は発生しない
    JsonNode alreadyClosedIssue = getIssue(ownerToken, alreadyClosedId);
    assertThat(alreadyClosedIssue.get("statusName").asText()).isEqualTo("完了");
    assertThat(getIssueJournals(ownerToken, alreadyClosedId).size())
        .isEqualTo(alreadyClosedJournalsBefore);
    MvcResult alreadyClosedCommitsRes =
        mockMvc
            .perform(
                get("/api/issues/" + alreadyClosedId + "/commits")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(
            objectMapper
                .readTree(alreadyClosedCommitsRes.getResponse().getContentAsString())
                .size())
        .isEqualTo(1);

    // 参照のみチケットは「進行中」のまま、関連コミットが 1 件紐付く
    JsonNode refOnlyIssue = getIssue(ownerToken, refOnlyId);
    assertThat(refOnlyIssue.get("statusName").asText()).isEqualTo("進行中");
    MvcResult refCommitsRes =
        mockMvc
            .perform(
                get("/api/issues/" + refOnlyId + "/commits")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(refCommitsRes.getResponse().getContentAsString()).size())
        .isEqualTo(1);

    // 別プロジェクトチケットは紐付けもステータス変更も行われない
    JsonNode otherIssue = getIssue(ownerToken, otherProjectIssueId);
    assertThat(otherIssue.get("statusName").asText()).isEqualTo("進行中");
    MvcResult otherCommitsRes =
        mockMvc
            .perform(
                get("/api/issues/" + otherProjectIssueId + "/commits")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(otherCommitsRes.getResponse().getContentAsString()).size())
        .isEqualTo(0);

    // プロジェクトのコミット一覧取得（同一PJ内4件: refOnly, child, protectedParent, alreadyClosed が紐付く）
    MvcResult listRes =
        mockMvc
            .perform(
                get("/api/projects/" + projectA + "/repository/commits")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode listPage = objectMapper.readTree(listRes.getResponse().getContentAsString());
    assertThat(listPage.get("totalElements").asInt()).isEqualTo(1);
    assertThat(listPage.get("content").get(0).get("shortSha").asText()).isEqualTo("a1b2c3d");
    assertThat(listPage.get("content").get(0).get("linkedIssues").size()).isEqualTo(4);

    // 連携解除後もチケット本体は残存する
    mockMvc
        .perform(
            delete("/api/projects/" + projectA + "/repository")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
        .andExpect(status().isNoContent());
    assertThat(getIssue(ownerToken, childId).get("id").asLong()).isEqualTo(childId);
  }

  private JsonNode getIssue(String token, Long issueId) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                get("/api/issues/" + issueId).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private JsonNode getIssueJournals(String token, Long issueId) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                get("/api/issues/" + issueId + "/journals")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private Long createIssue(
      String token, Long projectId, Long statusId, String subject, Long parentId) throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("projectId", projectId);
    req.put("trackerId", trackerFeatureId);
    req.put("statusId", statusId);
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

  private Long createProject(String token, String identifier, boolean isPublic) throws Exception {
    Map<String, Object> req = new LinkedHashMap<>();
    req.put("name", "PJ " + identifier);
    req.put("identifier", identifier);
    req.put("description", "test");
    req.put("publicProject", isPublic);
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
