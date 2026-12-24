package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Wiki 機能（CRUD・階層・版管理・競合・権限・活動連携・エクスポート）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class WikiIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private RoleRepository roleRepository;
  @Autowired private UserRepository userRepository;

  private Long viewerRoleId;
  private Long editorRoleId;
  private Long deleterRoleId;

  @BeforeEach
  void setUpRoles() {
    viewerRoleId = ensureRole("Wiki閲覧ロール", List.of("ISSUE_VIEW"));
    editorRoleId = ensureRole("Wiki編集ロール", List.of("ISSUE_VIEW", "ISSUE_EDIT"));
    deleterRoleId = ensureRole("Wiki削除ロール", List.of("ISSUE_VIEW", "ISSUE_EDIT", "ISSUE_DELETE"));
  }

  @Test
  void managesHierarchySearchRevisionsDiffRestoreAndUnchangedSave() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("wiki_own_" + suffix, "所有者");
    Long projectId = createProject(owner.token(), "wiki-pj-" + suffix, true);

    // 親ページと子ページを作成
    JsonNode parent = createPage(owner.token(), projectId, "議事録", "# 議事録一覧", null, "初版作成");
    Long parentId = parent.get("id").asLong();
    assertThat(parent.get("version").asInt()).isEqualTo(1);

    JsonNode child =
        createPage(owner.token(), projectId, "定例2026-12-24", "1行目\n2行目", parentId, "子ページ作成");
    Long childId = child.get("id").asLong();
    assertThat(child.get("breadcrumbs").size()).isEqualTo(1);
    assertThat(child.get("breadcrumbs").get(0).get("title").asText()).isEqualTo("議事録");

    // 同一プロジェクト内タイトル重複は 409
    mockMvc
        .perform(
            post("/api/projects/{projectId}/wiki", projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pageBody("議事録", "重複", null, null, null))))
        .andExpect(status().isConflict());

    // 階層ツリー順の一覧取得と検索
    JsonNode list = listPages(owner.token(), projectId, null);
    assertThat(list.size()).isEqualTo(2);
    assertThat(list.get(0).get("title").asText()).isEqualTo("議事録");
    assertThat(list.get(0).get("depth").asInt()).isEqualTo(0);
    assertThat(list.get(1).get("title").asText()).isEqualTo("定例2026-12-24");
    assertThat(list.get(1).get("depth").asInt()).isEqualTo(1);

    JsonNode searched = listPages(owner.token(), projectId, "2行目");
    assertThat(searched.size()).isEqualTo(1);
    assertThat(searched.get(0).get("id").asLong()).isEqualTo(childId);

    // 循環参照（親の親に子を設定）は 400
    mockMvc
        .perform(
            put("/api/projects/{projectId}/wiki/{pageId}", projectId, parentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        pageBody("議事録", "# 議事録一覧", childId, "循環テスト", 1))))
        .andExpect(status().isBadRequest());

    // 変更なし保存は新版を増やさず unchanged=true
    JsonNode unchanged =
        updatePage(
            owner.token(), projectId, childId, "定例2026-12-24", "1行目\n2行目", parentId, null, 1);
    assertThat(unchanged.get("unchanged").asBoolean()).isTrue();
    assertThat(unchanged.get("version").asInt()).isEqualTo(1);

    // 本文を更新 → v2
    JsonNode v2 =
        updatePage(
            owner.token(),
            projectId,
            childId,
            "定例2026-12-24",
            "1行目\n2行目更新\n3行目追加",
            parentId,
            "追記",
            1);
    assertThat(v2.get("unchanged").asBoolean()).isFalse();
    assertThat(v2.get("version").asInt()).isEqualTo(2);

    // 古い版番号での更新は 409 Conflict（楽観ロック）
    mockMvc
        .perform(
            put("/api/projects/{projectId}/wiki/{pageId}", projectId, childId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        pageBody("定例2026-12-24", "古い編集", parentId, null, 1))))
        .andExpect(status().isConflict());

    // 2 版間差分比較
    MvcResult diffRes =
        mockMvc
            .perform(
                get("/api/projects/{projectId}/wiki/{pageId}/diff", projectId, childId)
                    .param("fromVersion", "1")
                    .param("toVersion", "2")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode diff = objectMapper.readTree(diffRes.getResponse().getContentAsString());
    assertThat(diff.get("lines").toString()).contains("REMOVED").contains("ADDED");

    // 版 v1 へ復元 → v3 が生成される
    MvcResult restoreRes =
        mockMvc
            .perform(
                post(
                        "/api/projects/{projectId}/wiki/{pageId}/revisions/1/restore",
                        projectId,
                        childId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode v3 = objectMapper.readTree(restoreRes.getResponse().getContentAsString());
    assertThat(v3.get("version").asInt()).isEqualTo(3);
    assertThat(v3.get("content").asText()).isEqualTo("1行目\n2行目");

    // Markdown エクスポート
    MvcResult expRes =
        mockMvc
            .perform(
                get("/api/projects/{projectId}/wiki/{pageId}/export", projectId, childId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    String exported =
        new String(expRes.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    assertThat(exported).contains("# 定例2026-12-24").contains("1行目\n2行目");

    // 活動タイムラインに WIKI_UPDATED が記録されていること
    MvcResult actRes =
        mockMvc
            .perform(
                get("/api/activities")
                    .param("projectId", String.valueOf(projectId))
                    .param("types", "WIKI_UPDATED")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode actJson = objectMapper.readTree(actRes.getResponse().getContentAsString());
    assertThat(actJson.get("items").size()).isGreaterThanOrEqualTo(4);
    assertThat(actJson.get("items").get(0).get("eventType").asText()).isEqualTo("WIKI_UPDATED");

    // 親ページ削除 → 子ページは消えずルート階層へ移行
    mockMvc
        .perform(
            delete("/api/projects/{projectId}/wiki/{pageId}", projectId, parentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isNoContent());

    JsonNode childAfter = getPage(owner.token(), projectId, childId);
    assertThat(childAfter.get("parentId").isNull()).isTrue();
  }

  @Test
  void enforcesRolePermissionsAndPrivateProjectIsolation() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo manager = register("wiki_mgr_" + suffix, "管理者");
    AuthInfo viewer = register("wiki_vwr_" + suffix, "閲覧者");
    AuthInfo editor = register("wiki_edt_" + suffix, "編集者");
    AuthInfo deleter = register("wiki_del_" + suffix, "削除者");
    AuthInfo outsider = register("wiki_out_" + suffix, "部外者");
    AuthInfo sysAdmin = registerAdmin("wiki_adm_" + suffix, "システム管理者");

    Long privatePjId = createProject(manager.token(), "wiki-prv-" + suffix, false);
    addMember(manager.token(), privatePjId, viewer.userId(), Set.of(viewerRoleId));
    addMember(manager.token(), privatePjId, editor.userId(), Set.of(editorRoleId));
    addMember(manager.token(), privatePjId, deleter.userId(), Set.of(deleterRoleId));

    Long pageId =
        createPage(manager.token(), privatePjId, "機密手順書", "本文", null, "初期作成").get("id").asLong();

    // 未認証 → 401
    mockMvc
        .perform(get("/api/projects/{projectId}/wiki", privatePjId))
        .andExpect(status().isUnauthorized());

    // 非公開 PJ 部外者 → 403
    mockMvc
        .perform(
            get("/api/projects/{projectId}/wiki/{pageId}", privatePjId, pageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/projects/{projectId}/wiki/{pageId}/export", privatePjId, pageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());

    // 閲覧者: 閲覧可・作成/編集/削除不可（権限確認 API も canEdit=false, canDelete=false）
    MvcResult viewerPermRes =
        mockMvc
            .perform(
                get("/api/projects/{projectId}/wiki/permissions", privatePjId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode viewerPerm = objectMapper.readTree(viewerPermRes.getResponse().getContentAsString());
    assertThat(viewerPerm.get("canEdit").asBoolean()).isFalse();
    assertThat(viewerPerm.get("canDelete").asBoolean()).isFalse();

    JsonNode viewerDetail = getPage(viewer.token(), privatePjId, pageId);
    assertThat(viewerDetail.get("canEdit").asBoolean()).isFalse();
    assertThat(viewerDetail.get("canDelete").asBoolean()).isFalse();
    mockMvc
        .perform(
            post("/api/projects/{projectId}/wiki", privatePjId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(pageBody("不可", "x", null, null, null))))
        .andExpect(status().isForbidden());

    // 編集者: 編集可・削除不可
    JsonNode editorDetail = getPage(editor.token(), privatePjId, pageId);
    assertThat(editorDetail.get("canEdit").asBoolean()).isTrue();
    assertThat(editorDetail.get("canDelete").asBoolean()).isFalse();
    updatePage(editor.token(), privatePjId, pageId, "機密手順書", "編集者更新", null, "更新", 1);
    mockMvc
        .perform(
            delete("/api/projects/{projectId}/wiki/{pageId}", privatePjId, pageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token()))
        .andExpect(status().isForbidden());

    // 削除者（ISSUE_DELETE）: 削除可
    JsonNode deleterDetail = getPage(deleter.token(), privatePjId, pageId);
    assertThat(deleterDetail.get("canDelete").asBoolean()).isTrue();

    // システム管理者: 非公開 PJ でも閲覧・作成・削除可
    Long adminPageId =
        createPage(sysAdmin.token(), privatePjId, "管理者ページ", "本文", null, null).get("id").asLong();
    mockMvc
        .perform(
            delete("/api/projects/{projectId}/wiki/{pageId}", privatePjId, adminPageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + sysAdmin.token()))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            delete("/api/projects/{projectId}/wiki/{pageId}", privatePjId, pageId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + deleter.token()))
        .andExpect(status().isNoContent());
  }

  private Map<String, Object> pageBody(
      String title, String content, Long parentId, String changeComment, Integer expectedVersion) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("title", title);
    body.put("content", content);
    body.put("parentId", parentId);
    body.put("changeComment", changeComment);
    body.put("expectedVersion", expectedVersion);
    return body;
  }

  private JsonNode createPage(
      String token,
      Long projectId,
      String title,
      String content,
      Long parentId,
      String changeComment)
      throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects/{projectId}/wiki", projectId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            pageBody(title, content, parentId, changeComment, null))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private JsonNode updatePage(
      String token,
      Long projectId,
      Long pageId,
      String title,
      String content,
      Long parentId,
      String changeComment,
      int expectedVersion)
      throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                put("/api/projects/{projectId}/wiki/{pageId}", projectId, pageId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            pageBody(title, content, parentId, changeComment, expectedVersion))))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private JsonNode listPages(String token, Long projectId, String q) throws Exception {
    var req =
        get("/api/projects/{projectId}/wiki", projectId)
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    if (q != null) {
      req.param("q", q);
    }
    MvcResult res = mockMvc.perform(req).andExpect(status().isOk()).andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private JsonNode getPage(String token, Long projectId, Long pageId) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                get("/api/projects/{projectId}/wiki/{pageId}", projectId, pageId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private AuthInfo register(String username, String displayName) throws Exception {
    Map<String, Object> body =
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
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(json.get("user").get("id").asLong(), json.get("accessToken").asText());
  }

  private AuthInfo registerAdmin(String username, String displayName) throws Exception {
    AuthInfo info = register(username, displayName);
    User user = userRepository.findById(info.userId()).orElseThrow();
    user.setAdmin(true);
    userRepository.save(user);
    return info;
  }

  private Long createProject(String token, String identifier, boolean isPublic) throws Exception {
    Map<String, Object> body =
        Map.of(
            "identifier",
            identifier,
            "name",
            "PJ " + identifier,
            "description",
            "Wikiテスト",
            "publicProject",
            isPublic);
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

  private void addMember(String token, Long projectId, Long userId, Set<Long> roleIds)
      throws Exception {
    mockMvc
        .perform(
            put("/api/projects/{projectId}/members", projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(Map.of("userId", userId, "roleIds", roleIds))))
        .andExpect(status().isOk());
  }

  private Long ensureRole(String name, List<String> permissions) {
    return roleRepository.findAll().stream()
        .filter(r -> name.equals(r.getName()))
        .findFirst()
        .map(Role::getId)
        .orElseGet(
            () -> {
              Role r = new Role();
              r.setName(name);
              r.setPermissions(permissions);
              return roleRepository.save(r).getId();
            });
  }

  private record AuthInfo(Long userId, String token) {}
}
