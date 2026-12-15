package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** チケット一覧 API（{@code GET /api/issues}）の親子階層並べ替え・ページング・エッジケース統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueHierarchySearchTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  private Long trackerId;
  private Long openStatusId;
  private Long closedStatusId;
  private Long priorityId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      t.setDisplayOrder(1);
      trackerRepository.save(t);
    }
    if (issueStatusRepository.findAllByOrderByDisplayOrderAsc().stream()
        .noneMatch(s -> !s.isClosed())) {
      IssueStatus open = new IssueStatus();
      open.setName("新規");
      open.setClosed(false);
      open.setDisplayOrder(1);
      issueStatusRepository.save(open);
    }
    if (issueStatusRepository.findAllByOrderByDisplayOrderAsc().stream()
        .noneMatch(IssueStatus::isClosed)) {
      IssueStatus closed = new IssueStatus();
      closed.setName("完了");
      closed.setClosed(true);
      closed.setDisplayOrder(99);
      issueStatusRepository.save(closed);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      p.setDefaultPriority(true);
      p.setDisplayOrder(1);
      priorityRepository.save(p);
    }
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    List<IssueStatus> statuses = issueStatusRepository.findAllByOrderByDisplayOrderAsc();
    openStatusId = statuses.stream().filter(s -> !s.isClosed()).findFirst().orElseThrow().getId();
    closedStatusId =
        statuses.stream().filter(IssueStatus::isClosed).findFirst().orElseThrow().getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
  }

  @Test
  void ordersParentChildrenGrandchildrenDeterministicallyAndKeepsFlatBackwardCompatibility()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("h_basic_" + suffix);
    Long projectId = createProject(auth.token(), "h-basic-" + suffix, true);

    Long parentA = createIssue(auth.token(), projectId, openStatusId, null, "親A");
    Long independentB = createIssue(auth.token(), projectId, openStatusId, null, "独立B");
    Long childA1 = createIssue(auth.token(), projectId, openStatusId, parentA, "子A-1");
    Long childA2 = createIssue(auth.token(), projectId, openStatusId, parentA, "子A-2");
    Long grandChildA11 = createIssue(auth.token(), projectId, openStatusId, childA1, "孫A-1-1");

    // 独立B > 親A の順に親を更新日時設定し、子A-1 が独立Bより新しくても親Aが独立Bを追い越さないことを確認
    Instant base = Instant.parse("2026-12-11T00:00:00Z");
    setUpdatedAt(parentA, base.plusSeconds(10));
    setUpdatedAt(independentB, base.plusSeconds(20));
    setUpdatedAt(childA2, base.plusSeconds(30));
    setUpdatedAt(childA1, base.plusSeconds(40));
    setUpdatedAt(grandChildA11, base.plusSeconds(50));

    // hierarchical=true: 独立B(0) -> 親A(0) -> 子A-1(1) -> 孫A-1-1(2) -> 子A-2(1)
    JsonNode hierarchicalBody =
        searchIssues(auth.token(), projectId, null, true, 0, 20, "updatedAt,desc");
    List<Long> ids = extractIds(hierarchicalBody.get("content"));
    List<Integer> depths = extractDepths(hierarchicalBody.get("content"));
    assertThat(ids).containsExactly(independentB, parentA, childA1, grandChildA11, childA2);
    assertThat(depths).containsExactly(0, 0, 1, 2, 1);

    // hierarchical 未指定 / false: 従来どおり更新日時降順のフラット表示・全件 depth=0
    JsonNode flatBody = searchIssues(auth.token(), projectId, null, null, 0, 20, "updatedAt,desc");
    assertThat(extractIds(flatBody.get("content")))
        .containsExactly(grandChildA11, childA1, childA2, independentB, parentA);
    assertThat(extractDepths(flatBody.get("content"))).containsExactly(0, 0, 0, 0, 0);

    JsonNode explicitFalseBody =
        searchIssues(auth.token(), projectId, null, false, 0, 20, "updatedAt,desc");
    assertThat(extractIds(explicitFalseBody.get("content")))
        .containsExactly(grandChildA11, childA1, childA2, independentB, parentA);
    assertThat(extractDepths(explicitFalseBody.get("content"))).containsExactly(0, 0, 0, 0, 0);
  }

  @Test
  void promotesOrphanedChildToTopLevelWhenParentExcludedByFilter() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("h_filter_" + suffix);
    Long projectId = createProject(auth.token(), "h-filter-" + suffix, true);

    Long closedParent = createIssue(auth.token(), projectId, closedStatusId, null, "クローズ親");
    Long openChild = createIssue(auth.token(), projectId, openStatusId, closedParent, "未クローズ子");
    Long openGrandChild = createIssue(auth.token(), projectId, openStatusId, openChild, "未クローズ孫");
    // 親チケット自動ロールアップにより未クローズ子作成時に親が未クローズへ更新されるため、
    // フィルタで親が除外されたケースを再現するため直接クローズ状態へ戻す
    jdbcTemplate.update(
        "UPDATE issues SET status_id = ? WHERE id = ?", closedStatusId, closedParent);

    JsonNode body = searchIssues(auth.token(), projectId, true, true, 0, 20, "updatedAt,desc");
    assertThat(extractIds(body.get("content"))).containsExactly(openChild, openGrandChild);
    assertThat(extractDepths(body.get("content"))).containsExactly(0, 1);
  }

  @Test
  void paginatesAfterHierarchyOrderingAndPreservesDepthAcrossPageBoundary() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo auth = register("h_page_" + suffix);
    Long projectId = createProject(auth.token(), "h-page-" + suffix, true);

    Long parent = createIssue(auth.token(), projectId, openStatusId, null, "大量子の親");
    Instant base = Instant.parse("2026-12-11T01:00:00Z");
    setUpdatedAt(parent, base.plusSeconds(100));

    List<Long> expectedChildrenDesc = new ArrayList<>();
    for (int i = 1; i <= 22; i++) {
      Long child = createIssue(auth.token(), projectId, openStatusId, parent, "子-" + i);
      setUpdatedAt(child, base.plusSeconds(i));
      expectedChildrenDesc.add(0, child);
    }

    JsonNode page0 = searchIssues(auth.token(), projectId, null, true, 0, 20, "updatedAt,desc");
    JsonNode page1 = searchIssues(auth.token(), projectId, null, true, 1, 20, "updatedAt,desc");

    assertThat(page0.get("totalElements").asLong()).isEqualTo(23L);
    assertThat(page0.get("totalPages").asInt()).isEqualTo(2);
    assertThat(page0.get("content").size()).isEqualTo(20);
    assertThat(page1.get("content").size()).isEqualTo(3);

    // 1 ページ目先頭は親(depth=0)、2 ページ目先頭は子(depth=1)を維持
    assertThat(page0.get("content").get(0).get("id").asLong()).isEqualTo(parent);
    assertThat(page0.get("content").get(0).get("depth").asInt()).isEqualTo(0);
    assertThat(page1.get("content").get(0).get("depth").asInt()).isEqualTo(1);

    List<Long> combined = new ArrayList<>();
    combined.addAll(extractIds(page0.get("content")));
    combined.addAll(extractIds(page1.get("content")));
    List<Long> expectedAll = new ArrayList<>();
    expectedAll.add(parent);
    expectedAll.addAll(expectedChildrenDesc);
    assertThat(combined).containsExactlyElementsOf(expectedAll);
  }

  @Test
  void handlesCycleSelfReferenceAndInaccessibleParentWithoutDuplicatesOrInfiniteLoop()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo adminAuth = register("h_cycle_admin_" + suffix);
    AuthInfo viewerAuth = register("h_cycle_view_" + suffix);

    Long privateProjectId = createProject(adminAuth.token(), "h-priv-" + suffix, false);
    Long publicProjectId = createProject(adminAuth.token(), "h-pub-" + suffix, true);

    Long privateParent =
        createIssue(adminAuth.token(), privateProjectId, openStatusId, null, "非公開親");
    Long cycleA = createIssue(adminAuth.token(), publicProjectId, openStatusId, null, "循環A");
    Long cycleB = createIssue(adminAuth.token(), publicProjectId, openStatusId, cycleA, "循環B");
    Long selfRef = createIssue(adminAuth.token(), publicProjectId, openStatusId, null, "自己参照");
    Long crossProjectChild =
        createIssue(adminAuth.token(), publicProjectId, openStatusId, null, "権限外親の子");

    // DB 直接更新で循環参照 (A <-> B)、自己参照 (selfRef -> selfRef)、権限外プロジェクト親参照を構築
    jdbcTemplate.update("UPDATE issues SET parent_id = ? WHERE id = ?", cycleB, cycleA);
    jdbcTemplate.update("UPDATE issues SET parent_id = ? WHERE id = ?", selfRef, selfRef);
    jdbcTemplate.update(
        "UPDATE issues SET parent_id = ? WHERE id = ?", privateParent, crossProjectChild);

    // viewerAuth は publicProjectId のみ閲覧可能（privateParent は権限外）
    JsonNode body =
        searchIssues(viewerAuth.token(), publicProjectId, null, true, 0, 20, "updatedAt,desc");
    List<Long> returnedIds = extractIds(body.get("content"));

    // 全 4 件が重複・欠落・無限ループなしで返却されること
    assertThat(returnedIds).hasSize(4);
    assertThat(new HashSet<>(returnedIds))
        .isEqualTo(Set.of(cycleA, cycleB, selfRef, crossProjectChild));

    // 権限外親を持つ子および自己参照チケットは depth=0 で返却されること
    for (JsonNode row : body.get("content")) {
      long id = row.get("id").asLong();
      if (id == crossProjectChild || id == selfRef) {
        assertThat(row.get("depth").asInt()).isEqualTo(0);
      }
    }
  }

  private void setUpdatedAt(Long issueId, Instant instant) {
    jdbcTemplate.update(
        "UPDATE issues SET updated_at = ? WHERE id = ?", Timestamp.from(instant), issueId);
  }

  private JsonNode searchIssues(
      String token,
      Long projectId,
      Boolean openOnly,
      Boolean hierarchical,
      int page,
      int size,
      String sort)
      throws Exception {
    var req =
        get("/api/issues")
            .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
            .param("projectId", String.valueOf(projectId))
            .param("page", String.valueOf(page))
            .param("size", String.valueOf(size))
            .param("sort", sort);
    if (openOnly != null) {
      req.param("openOnly", String.valueOf(openOnly));
    }
    if (hierarchical != null) {
      req.param("hierarchical", String.valueOf(hierarchical));
    }
    MvcResult res = mockMvc.perform(req).andExpect(status().isOk()).andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString());
  }

  private List<Long> extractIds(JsonNode content) {
    List<Long> ids = new ArrayList<>();
    for (JsonNode node : content) {
      ids.add(node.get("id").asLong());
    }
    return ids;
  }

  private List<Integer> extractDepths(JsonNode content) {
    List<Integer> depths = new ArrayList<>();
    for (JsonNode node : content) {
      depths.add(node.get("depth").asInt());
    }
    return depths;
  }

  private AuthInfo register(String username) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("username", username);
    body.put("email", username + "@example.com");
    body.put("password", "Password123!");
    body.put("displayName", username);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(json.get("accessToken").asText(), json.get("user").get("id").asLong());
  }

  private Long createProject(String token, String identifier, boolean publicProject)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("identifier", identifier);
    body.put("name", "PJ " + identifier);
    body.put("description", "hierarchy test project");
    body.put("publicProject", publicProject);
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

  private Long createIssue(
      String token, Long projectId, Long statusId, Long parentId, String subject) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("projectId", projectId);
    body.put("trackerId", trackerId);
    body.put("statusId", statusId);
    body.put("priorityId", priorityId);
    body.put("parentId", parentId);
    body.put("subject", subject);
    body.put("description", "desc");
    body.put("doneRatio", 0);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private record AuthInfo(String token, Long userId) {}
}
