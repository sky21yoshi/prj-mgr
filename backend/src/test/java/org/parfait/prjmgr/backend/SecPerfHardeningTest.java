package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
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
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** セキュリティ残存 Medium（SEC-M1〜M4, SEC-M7）および性能改善（PERF-H2, PERF-M3）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class SecPerfHardeningTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private ProjectMemberRepository projectMemberRepository;

  @Test
  void enforcesPrivateProjectBoundariesAcrossCsvParentProjectRelationsAndTimeEntries()
      throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("sph_own_" + suffix);
    AuthInfo outsider = register("sph_out_" + suffix);
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    String secretIdent = "secret-pj-" + suffix;
    long privatePj = createProject(owner.token(), secretIdent, false, null);
    long publicPj = createProject(owner.token(), "public-pj-" + suffix, true, null);
    long outsiderPj = createProject(outsider.token(), "out-pj-" + suffix, false, null);

    long privateIssue =
        createIssue(owner.token(), privatePj, trackerId, statusId, priorityId, "非公開チケット");
    long publicIssue =
        createIssue(owner.token(), publicPj, trackerId, statusId, priorityId, "公開チケット");

    // SEC-M1: 非公開チケット ID を CSV UPSERT してもエラーメッセージへ非公開プロジェクト識別子を出さないこと
    Map<String, Object> csvRow = new LinkedHashMap<>();
    csvRow.put("rowNumber", 2);
    csvRow.put("id", String.valueOf(privateIssue));
    csvRow.put("subject", "不正更新");
    MvcResult csvRes =
        mockMvc
            .perform(
                post("/api/issues/import")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "mode",
                                "UPSERT",
                                "defaultProjectId",
                                outsiderPj,
                                "presentColumns",
                                List.of("id", "subject"),
                                "rows",
                                List.of(csvRow)))))
            .andExpect(status().isBadRequest())
            .andReturn();
    assertThat(csvRes.getResponse().getContentAsString()).doesNotContain(secretIdent);

    // SEC-M2: 閲覧権限のない非公開プロジェクトを parentId に指定したプロジェクト作成・更新が 403 になること
    mockMvc
        .perform(
            post("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "identifier",
                            "child-deny-" + suffix,
                            "name",
                            "Child Deny",
                            "parentId",
                            privatePj))))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            put("/api/projects/" + outsiderPj)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "identifier",
                            "out-pj-" + suffix,
                            "name",
                            "Out Updated",
                            "parentId",
                            privatePj))))
        .andExpect(status().isForbidden());

    // SEC-M3: 公開チケットと非公開チケットの関連は部外者には除外され、所有者には返ること
    mockMvc
        .perform(
            post("/api/issues/" + publicIssue + "/relations")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("issueToId", privateIssue, "relationType", "RELATES"))))
        .andExpect(status().isCreated());

    MvcResult ownerRels =
        mockMvc
            .perform(
                get("/api/issues/" + publicIssue + "/relations")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(ownerRels.getResponse().getContentAsString()).size())
        .isEqualTo(1);

    MvcResult outsiderRels =
        mockMvc
            .perform(
                get("/api/issues/" + publicIssue + "/relations")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(outsiderRels.getResponse().getContentAsString()).size())
        .isZero();

    // SEC-M7: 工数記録後にプロジェクトから除名された本人の更新・削除が 403 になること
    MvcResult teCreated =
        mockMvc
            .perform(
                post("/api/time-entries")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "projectId",
                                outsiderPj,
                                "activityName",
                                "開発",
                                "spentOn",
                                LocalDate.of(2026, 12, 10).toString(),
                                "hours",
                                new BigDecimal("2.50")))))
            .andExpect(status().isCreated())
            .andReturn();
    long timeEntryId =
        objectMapper.readTree(teCreated.getResponse().getContentAsString()).get("id").asLong();

    // PERF-H2: summarizeTimeEntries が DB 集計で正しい合計時間・件数を返すこと
    mockMvc
        .perform(
            get("/api/time-entries/summary")
                .param("projectId", String.valueOf(outsiderPj))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalHours").value(2.5))
        .andExpect(jsonPath("$.entryCount").value(1));

    // メンバー除名後は本人の工数であっても更新・削除が 403 で拒否されること
    projectMemberRepository
        .findByProjectIdAndUserId(outsiderPj, outsider.userId())
        .ifPresent(projectMemberRepository::delete);

    mockMvc
        .perform(
            put("/api/time-entries/" + timeEntryId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "projectId",
                            outsiderPj,
                            "activityName",
                            "開発",
                            "spentOn",
                            LocalDate.of(2026, 12, 10).toString(),
                            "hours",
                            new BigDecimal("1.00")))))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(
            delete("/api/time-entries/" + timeEntryId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());
  }

  @Test
  void escapesLikeWildcardsInIssueNewsAndWikiSearch() throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("sph_lk_" + suffix);
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    long pj = createProject(owner.token(), "like-pj-" + suffix, false, null);
    createIssue(owner.token(), pj, trackerId, statusId, priorityId, "進捗100%達成_" + suffix);
    createIssue(owner.token(), pj, trackerId, statusId, priorityId, "通常チケット" + suffix);

    // SEC-M4: チケット検索で % がワイルドカード展開されず 1 件のみ一致すること
    mockMvc
        .perform(
            get("/api/issues")
                .param("projectId", String.valueOf(pj))
                .param("keyword", "100%達成_")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1));

    // SEC-M4: ニュース検索でも % がワイルドカード展開されないこと
    mockMvc
        .perform(
            post("/api/news")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("projectId", pj, "title", "割引50%_案内" + suffix, "content", "本文"))))
        .andExpect(status().isCreated());
    mockMvc
        .perform(
            post("/api/news")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("projectId", pj, "title", "通常案内" + suffix, "content", "本文"))))
        .andExpect(status().isCreated());

    mockMvc
        .perform(
            get("/api/news")
                .param("projectId", String.valueOf(pj))
                .param("q", "50%_")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1));

    // PERF-M3: Wiki キーワード検索でもプロジェクション＆LIKE エスケープで 1 件のみ一致すること
    mockMvc
        .perform(
            post("/api/projects/" + pj + "/wiki")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of("title", "設計_100%仕様", "content", "詳細本文"))))
        .andExpect(status().isCreated());
    mockMvc
        .perform(
            post("/api/projects/" + pj + "/wiki")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(Map.of("title", "通常Wiki", "content", "別本文"))))
        .andExpect(status().isCreated());

    MvcResult wikiSearch =
        mockMvc
            .perform(
                get("/api/projects/" + pj + "/wiki")
                    .param("q", "100%")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(wikiSearch.getResponse().getContentAsString()).size())
        .isEqualTo(1);
  }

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
                                "password",
                                "Password123!",
                                "displayName",
                                username))))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return new AuthInfo(json.get("user").get("id").asLong(), json.get("accessToken").asText());
  }

  private long createProject(String token, String identifier, boolean isPublic, Long parentId)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("identifier", identifier);
    body.put("name", identifier);
    body.put("publicProject", isPublic);
    if (parentId != null) {
      body.put("parentId", parentId);
    }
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

  private long createIssue(
      String token, long projectId, long trackerId, long statusId, long priorityId, String subject)
      throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "projectId", projectId,
                                "trackerId", trackerId,
                                "statusId", statusId,
                                "priorityId", priorityId,
                                "subject", subject))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private void ensureMastersExist() {
    if (trackerRepository.count() == 0) {
      Tracker t = new Tracker();
      t.setName("Feature");
      trackerRepository.save(t);
    }
    if (issueStatusRepository.count() == 0) {
      IssueStatus s = new IssueStatus();
      s.setName("新規");
      issueStatusRepository.save(s);
    }
    if (priorityRepository.count() == 0) {
      Priority p = new Priority();
      p.setName("通常");
      priorityRepository.save(p);
    }
  }

  private record AuthInfo(Long userId, String token) {}
}
