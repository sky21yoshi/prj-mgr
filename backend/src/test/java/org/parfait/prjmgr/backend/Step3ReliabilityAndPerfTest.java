package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** Step3（堅牢性・データ整合性・性能改善）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class Step3ReliabilityAndPerfTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  @Test
  void globalExceptionHandlerAndBoundaryValidationsReturn400() throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndGetToken("s3_val_" + suffix);

    // BUG-H7: 不正 JSON、パス型不一致、不正 sort 指定がいずれも 400 ErrorResponse で返ること
    mockMvc
        .perform(
            post("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{broken-json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    mockMvc
        .perform(
            get("/api/issues/not-a-number").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    mockMvc
        .perform(
            get("/api/issues")
                .param("sort", "nonExistentProperty,desc")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value(400));

    // BUG-M9: 負の予定工数および範囲外の祝日年指定が 400 で拒否されること
    long projectId = createProject(token, "s3-val-" + suffix, false);
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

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
                            "subject", "負工数テスト",
                            "estimatedHours", new BigDecimal("-1.00")))))
        .andExpect(status().isBadRequest());

    mockMvc
        .perform(
            get("/api/holidays")
                .param("year", "99999")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
        .andExpect(status().isBadRequest());
  }

  @Test
  void rejectsMultiHopCyclesForIssuesAndProjectsAndSupportsBatchGet() throws Exception {
    ensureMastersExist();
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String ownerToken = registerAndGetToken("s3_cyc_" + suffix);
    String outsiderToken = registerAndGetToken("s3_out_" + suffix);
    long trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long statusId = issueStatusRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    long priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    // BUG-M6: プロジェクト 2 段循環（P1 -> P2 -> P1）を拒否
    long p1 = createProject(ownerToken, "s3-p1-" + suffix, false);
    long p2 = createProjectWithParent(ownerToken, "s3-p2-" + suffix, p1);
    mockMvc
        .perform(
            put("/api/projects/" + p1)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "identifier", "s3-p1-" + suffix, "name", "Project 1", "parentId", p2))))
        .andExpect(status().isBadRequest());

    // BUG-M6: チケット 2 段循環（A -> B -> A）を拒否
    long issueA = createIssue(ownerToken, p1, trackerId, statusId, priorityId, null, "Issue A");
    long issueB = createIssue(ownerToken, p1, trackerId, statusId, priorityId, issueA, "Issue B");
    mockMvc
        .perform(
            put("/api/issues/" + issueA)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    objectMapper.writeValueAsString(
                        Map.of(
                            "projectId", p1,
                            "trackerId", trackerId,
                            "statusId", statusId,
                            "priorityId", priorityId,
                            "parentId", issueB,
                            "subject", "Issue A"))))
        .andExpect(status().isBadRequest());

    // PERF-H1: POST /api/issues/batch-get が要求順に返却し、非公開プロジェクトは部外者から除外すること
    MvcResult batchOwner =
        mockMvc
            .perform(
                post("/api/issues/batch-get")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(List.of(issueB, issueA))))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode arr = objectMapper.readTree(batchOwner.getResponse().getContentAsString());
    assertThat(arr.size()).isEqualTo(2);
    assertThat(arr.get(0).get("id").asLong()).isEqualTo(issueB);
    assertThat(arr.get(1).get("id").asLong()).isEqualTo(issueA);

    MvcResult batchOutsider =
        mockMvc
            .perform(
                post("/api/issues/batch-get")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsiderToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(List.of(issueB, issueA))))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(objectMapper.readTree(batchOutsider.getResponse().getContentAsString()).size())
        .isZero();
  }

  @Test
  void preventsDemotingLastActiveSystemAdmin() throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndGetToken("s3_adm_" + suffix);
    User target = userRepository.findByUsername("s3_adm_" + suffix).orElseThrow();
    // 他テストで作成された管理者がいる場合に備え、一時的にこのユーザーのみを唯一の有効管理者にする
    List<User> otherAdmins =
        userRepository.findAll().stream()
            .filter(u -> u.isAdmin() && u.isActive() && !u.getId().equals(target.getId()))
            .toList();
    for (User u : otherAdmins) {
      u.setAdmin(false);
    }
    userRepository.saveAll(otherAdmins);
    target.setAdmin(true);
    userRepository.save(target);

    try {
      mockMvc
          .perform(
              put("/api/users/me")
                  .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(
                      objectMapper.writeValueAsString(
                          Map.of(
                              "displayName",
                              "Last Admin",
                              "email",
                              "s3_adm_" + suffix + "@example.com",
                              "language",
                              "ja",
                              "admin",
                              false))))
          .andExpect(status().isBadRequest());
    } finally {
      for (User u : otherAdmins) {
        u.setAdmin(true);
      }
      userRepository.saveAll(otherAdmins);
    }
  }

  private String registerAndGetToken(String username) throws Exception {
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
    return objectMapper
        .readTree(res.getResponse().getContentAsString())
        .get("accessToken")
        .asText();
  }

  private long createProject(String token, String identifier, boolean isPublic) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/projects")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of(
                                "identifier", identifier,
                                "name", identifier,
                                "publicProject", isPublic))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private long createProjectWithParent(String token, String identifier, long parentId)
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
                                "identifier", identifier,
                                "name", identifier,
                                "parentId", parentId,
                                "publicProject", false))))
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
      Long parentId,
      String subject)
      throws Exception {
    var payload = new java.util.LinkedHashMap<String, Object>();
    payload.put("projectId", projectId);
    payload.put("trackerId", trackerId);
    payload.put("statusId", statusId);
    payload.put("priorityId", priorityId);
    if (parentId != null) {
      payload.put("parentId", parentId);
    }
    payload.put("subject", subject);
    MvcResult res =
        mockMvc
            .perform(
                post("/api/issues")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)))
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
}
