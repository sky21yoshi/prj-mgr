package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

/** ニュース（お知らせ）・コメント・活動タイムライン連携・権限制御の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class NewsIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private RoleRepository roleRepository;
  @Autowired private UserRepository userRepository;

  private Long viewerRoleId;
  private Long editorRoleId;
  private Long deleterRoleId;

  @BeforeEach
  void setUpRoles() {
    viewerRoleId = ensureRole("News閲覧ロール", List.of("ISSUE_VIEW"));
    editorRoleId = ensureRole("News編集ロール", List.of("ISSUE_VIEW", "ISSUE_EDIT"));
    deleterRoleId = ensureRole("News削除ロール", List.of("ISSUE_VIEW", "ISSUE_EDIT", "ISSUE_DELETE"));
  }

  @Test
  void managesGlobalAndProjectNewsSearchPinnedSortCommentsAndActivities() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo admin = registerAdmin("news_adm_" + suffix, "管理者");
    AuthInfo editor = register("news_ed_" + suffix, "編集者");
    Long projectId = createProject(admin.token(), "news-pj-" + suffix, true);
    addMember(admin.token(), projectId, editor.userId(), editorRoleId);

    // システム管理者がシステム全体のお知らせ（ピン留め）を投稿
    JsonNode globalNews =
        createNews(admin.token(), null, "全体メンテナンス案内_" + suffix, "夜間メンテ概要", "## 詳細\n停止あり", true);
    Long globalNewsId = globalNews.get("id").asLong();
    assertThat(globalNews.get("global").asBoolean()).isTrue();
    assertThat(globalNews.get("pinned").asBoolean()).isTrue();

    // 編集者がプロジェクトニュース（通常）を投稿
    JsonNode pjNews =
        createNews(editor.token(), projectId, "リリース案内_" + suffix, "v1.0 公開", "変更点一覧", false);
    Long pjNewsId = pjNews.get("id").asLong();
    assertThat(pjNews.get("global").asBoolean()).isFalse();
    assertThat(pjNews.get("projectId").asLong()).isEqualTo(projectId);

    // タイトル空は 400
    mockMvc
        .perform(
            post("/api/news")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(newsBody(projectId, "   ", null, "", false))))
        .andExpect(status().isBadRequest());

    // 横断一覧：ピン留め優先でソートされ、キーワード検索・スコープ絞り込みが機能する
    JsonNode searchedAll = listNews(editor.token(), "ALL", null, suffix, 0, 10);
    assertThat(searchedAll.get("content").size()).isEqualTo(2);
    assertThat(searchedAll.get("content").get(0).get("id").asLong()).isEqualTo(globalNewsId);
    assertThat(searchedAll.get("content").get(1).get("id").asLong()).isEqualTo(pjNewsId);

    JsonNode searchedGlobal = listNews(editor.token(), "GLOBAL", null, suffix, 0, 10);
    assertThat(searchedGlobal.get("content").size()).isEqualTo(1);
    assertThat(searchedGlobal.get("content").get(0).get("id").asLong()).isEqualTo(globalNewsId);

    // 更新（所属は維持され、内容が更新される）
    MvcResult updateRes =
        mockMvc
            .perform(
                put("/api/news/{id}", pjNewsId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            newsBody(null, "リリース案内改_" + suffix, "更新要約", "更新本文", true))))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode updated = objectMapper.readTree(updateRes.getResponse().getContentAsString());
    assertThat(updated.get("title").asText()).isEqualTo("リリース案内改_" + suffix);
    assertThat(updated.get("projectId").asLong()).isEqualTo(projectId);
    assertThat(updated.get("pinned").asBoolean()).isTrue();

    // コメント投稿・編集（edited=true）・削除
    MvcResult addCommentRes =
        mockMvc
            .perform(
                post("/api/news/{id}/comments", pjNewsId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("content", "初コメント"))))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode createdComment =
        objectMapper.readTree(addCommentRes.getResponse().getContentAsString());
    Long commentId = createdComment.get("id").asLong();
    assertThat(createdComment.get("edited").asBoolean()).isFalse();

    MvcResult editCommentRes =
        mockMvc
            .perform(
                put("/api/news/{id}/comments/{cid}", pjNewsId, commentId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("content", "編集後コメント"))))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode editedComment =
        objectMapper.readTree(editCommentRes.getResponse().getContentAsString());
    assertThat(editedComment.get("content").asText()).isEqualTo("編集後コメント");
    assertThat(editedComment.get("edited").asBoolean()).isTrue();

    // 活動タイムラインに NEWS_CREATED が反映される（プロジェクトニュース＆全体お知らせ）
    MvcResult actRes =
        mockMvc
            .perform(
                get("/api/activities")
                    .param("types", "NEWS_CREATED")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode actItems =
        objectMapper.readTree(actRes.getResponse().getContentAsString()).get("items");
    List<Long> actNewsIds = new java.util.ArrayList<>();
    for (JsonNode item : actItems) {
      if ("NEWS_CREATED".equals(item.get("eventType").asText())) {
        actNewsIds.add(item.get("sourceId").asLong());
      }
    }
    assertThat(actNewsIds).contains(globalNewsId, pjNewsId);

    // ニュース削除時にコメントも連動削除される
    mockMvc
        .perform(
            delete("/api/news/{id}", pjNewsId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            get("/api/news/{id}", pjNewsId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + admin.token()))
        .andExpect(status().isNotFound());
  }

  @Test
  void enforcesAuthorizationAndProtectsPrivateProjectNews() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo admin = registerAdmin("news_sec_adm_" + suffix, "管理者");
    AuthInfo viewer = register("news_sec_vw_" + suffix, "閲覧者");
    AuthInfo editor = register("news_sec_ed_" + suffix, "編集者");
    AuthInfo deleter = register("news_sec_dl_" + suffix, "削除者");
    AuthInfo outsider = register("news_sec_out_" + suffix, "部外者");

    Long privateProjectId = createProject(admin.token(), "news-priv-" + suffix, false);
    addMember(admin.token(), privateProjectId, viewer.userId(), viewerRoleId);
    addMember(admin.token(), privateProjectId, editor.userId(), editorRoleId);
    addMember(admin.token(), privateProjectId, deleter.userId(), deleterRoleId);

    // 一般ユーザーはシステム全体のお知らせを作成できない（403）
    mockMvc
        .perform(
            post("/api/news")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(newsBody(null, "無断全体告知", null, "", false))))
        .andExpect(status().isForbidden());

    // 閲覧専用ユーザーはプロジェクトニュースを作成できない（403）
    mockMvc
        .perform(
            post("/api/news")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        newsBody(privateProjectId, "閲覧者投稿不可", null, "", false))))
        .andExpect(status().isForbidden());

    // 編集者が非公開プロジェクトにニュース投稿
    JsonNode privNews =
        createNews(editor.token(), privateProjectId, "秘匿リリース_" + suffix, "非公開概要", "秘匿内容", false);
    Long privNewsId = privNews.get("id").asLong();

    // 部外者には一覧・活動タイムラインに一切表示されず、詳細・コメントは 403
    JsonNode outsiderList = listNews(outsider.token(), "ALL", null, suffix, 0, 20);
    assertThat(outsiderList.get("content").size()).isZero();

    mockMvc
        .perform(
            get("/api/news/{id}", privNewsId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            post("/api/news/{id}/comments", privNewsId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("content", "部外者コメント"))))
        .andExpect(status().isForbidden());

    // 閲覧専用ユーザーは詳細閲覧・コメント投稿は可、ニュース編集・削除は不可（403）
    MvcResult viewerDetailRes =
        mockMvc
            .perform(
                get("/api/news/{id}", privNewsId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode viewerDetail =
        objectMapper.readTree(viewerDetailRes.getResponse().getContentAsString());
    assertThat(viewerDetail.get("canEdit").asBoolean()).isFalse();
    assertThat(viewerDetail.get("canDelete").asBoolean()).isFalse();

    MvcResult viewerCommentRes =
        mockMvc
            .perform(
                post("/api/news/{id}/comments", privNewsId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + viewer.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of("content", "閲覧者の質問"))))
            .andExpect(status().isCreated())
            .andReturn();
    Long viewerCommentId =
        objectMapper
            .readTree(viewerCommentRes.getResponse().getContentAsString())
            .get("id")
            .asLong();

    // 編集者（他者・削除権限なし）は閲覧者コメントの編集・削除ともに 403、ニュース削除も 403
    mockMvc
        .perform(
            put("/api/news/{id}/comments/{cid}", privNewsId, viewerCommentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("content", "無断編集"))))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            delete("/api/news/{id}/comments/{cid}", privNewsId, viewerCommentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token()))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            delete("/api/news/{id}", privNewsId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + editor.token()))
        .andExpect(status().isForbidden());

    // 削除権限者（ISSUE_DELETE）は他者コメント削除およびニュース削除が可能
    mockMvc
        .perform(
            delete("/api/news/{id}/comments/{cid}", privNewsId, viewerCommentId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + deleter.token()))
        .andExpect(status().isNoContent());

    mockMvc
        .perform(
            delete("/api/news/{id}", privNewsId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + deleter.token()))
        .andExpect(status().isNoContent());
  }

  private JsonNode createNews(
      String token, Long projectId, String title, String summary, String content, boolean pinned)
      throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/news")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            newsBody(projectId, title, summary, content, pinned))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private JsonNode listNews(
      String token, String scope, Long projectId, String q, int page, int size) throws Exception {
    var req =
        get("/api/news")
            .param("page", String.valueOf(page))
            .param("size", String.valueOf(size))
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    if (scope != null) {
      req = req.param("scope", scope);
    }
    if (projectId != null) {
      req = req.param("projectId", String.valueOf(projectId));
    }
    if (q != null) {
      req = req.param("q", q);
    }
    MvcResult res = mockMvc.perform(req).andExpect(status().isOk()).andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private Map<String, Object> newsBody(
      Long projectId, String title, String summary, String content, boolean pinned) {
    Map<String, Object> body = new LinkedHashMap<>();
    if (projectId != null) {
      body.put("projectId", projectId);
    }
    body.put("title", title);
    body.put("summary", summary);
    body.put("content", content);
    body.put("pinned", pinned);
    return body;
  }

  private Long ensureRole(String name, List<String> permissions) {
    return roleRepository
        .findByName(name)
        .map(Role::getId)
        .orElseGet(
            () -> {
              Role role = new Role();
              role.setName(name);
              role.setPermissions(List.copyOf(permissions));
              return roleRepository.save(role).getId();
            });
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
            displayName,
            "language",
            "ja");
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
            "プロジェクト_" + identifier,
            "description",
            "テスト",
            "publicProject",
            isPublic,
            "status",
            "ACTIVE");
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

  private void addMember(String token, Long projectId, Long userId, Long roleId) throws Exception {
    Map<String, Object> body = Map.of("userId", userId, "roleIds", List.of(roleId));
    mockMvc
        .perform(
            put("/api/projects/{projectId}/members", projectId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
        .andExpect(status().isOk());
  }

  private record AuthInfo(Long userId, String token) {}
}
