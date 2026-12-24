package org.parfait.prjmgr.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/** 工数集計（多軸・期間推移）および予実比較（親子二重計上防止・権限制御）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class TimeReportIntegrationTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  private Long trackerFeatureId;
  private Long statusNewId;
  private Long priorityNormalId;

  @BeforeEach
  void setUpMasters() {
    trackerFeatureId = ensureTracker("Feature", 1);
    statusNewId = ensureStatus("新規", false, 1);
    priorityNormalId = ensurePriority("通常", true, 2);
  }

  @Test
  void aggregatesMultiAxisSummaryPeriodsAndPreventsParentChildDoubleCountingInBudget()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    AuthInfo owner = register("tr_own_" + suffix, "集計所有者");
    AuthInfo outsider = register("tr_out_" + suffix, "部外者");

    Long publicPjId = createProject(owner.token(), "tr-pub-" + suffix, true);
    Long privatePjId = createProject(owner.token(), "tr-prv-" + suffix, false);

    // 親チケット + 子チケット2件（親は子から自動集計されるため予定合計は 4.00 + 2.00 = 6.00 のみ）
    Long parentId = createIssue(owner.token(), publicPjId, "親チケット", null, null);
    Long child1Id =
        createIssue(owner.token(), publicPjId, "子チケット超過", parentId, new BigDecimal("4.00"));
    Long child2Id =
        createIssue(owner.token(), publicPjId, "子チケット未超過", parentId, new BigDecimal("2.00"));
    Long noEstId = createIssue(owner.token(), publicPjId, "予定未設定チケット", null, null);

    // 工数登録（公開PJ: 超過子 5.50h、未超過子 1.00h、予定未設定 0.50h、チケット未紐付け 1.00h → 計 8.00h）
    logTime(owner.token(), publicPjId, child1Id, "開発", "2026-11-28", new BigDecimal("3.00"));
    logTime(owner.token(), publicPjId, child1Id, "開発", "2026-12-10", new BigDecimal("2.50"));
    logTime(owner.token(), publicPjId, child2Id, "設計", "2026-12-15", new BigDecimal("1.00"));
    logTime(owner.token(), publicPjId, noEstId, "調査", "2026-12-20", new BigDecimal("0.50"));
    logTime(owner.token(), publicPjId, null, "調査", "2026-12-20", new BigDecimal("1.00"));

    // 非公開 PJ にも工数登録（部外者からは見えないこと）
    logTime(owner.token(), privatePjId, null, "開発", "2026-12-20", new BigDecimal("9.00"));

    // 1. 期間逆転指定 + トラッカー別 + 月次推移
    MvcResult summaryRes =
        mockMvc
            .perform(
                get("/api/time-entries/report/summary")
                    .param("projectId", String.valueOf(publicPjId))
                    .param("from", "2026-12-31")
                    .param("to", "2026-11-01")
                    .param("groupBy", "TRACKER")
                    .param("granularity", "MONTHLY")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode summary = objectMapper.readTree(summaryRes.getResponse().getContentAsString());
    assertThat(summary.get("fromDate").asText()).isEqualTo("2026-11-01");
    assertThat(summary.get("toDate").asText()).isEqualTo("2026-12-31");
    assertThat(summary.get("totalHours").decimalValue()).isEqualByComparingTo("8.00");
    assertThat(summary.get("totalEntries").asLong()).isEqualTo(5L);
    assertThat(summary.get("breakdowns").toString()).contains("Feature").contains("チケット未指定");
    assertThat(summary.get("periods").size()).isEqualTo(2);

    // 2. 予実比較（親チケットの予定工数 6.00h が二重計上されず合計 6.00h となること）
    MvcResult budgetRes =
        mockMvc
            .perform(
                get("/api/time-entries/report/budget")
                    .param("projectId", String.valueOf(publicPjId))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode budget = objectMapper.readTree(budgetRes.getResponse().getContentAsString());
    assertThat(budget.get("totalEstimatedHours").decimalValue()).isEqualByComparingTo("6.00");
    assertThat(budget.get("totalActualHours").decimalValue()).isEqualByComparingTo("8.00");
    assertThat(budget.get("unassignedIssueActualHours").decimalValue())
        .isEqualByComparingTo("1.00");
    assertThat(budget.get("totalVarianceHours").decimalValue()).isEqualByComparingTo("2.00");
    assertThat(budget.get("overrunIssueCount").asInt()).isEqualTo(1);

    // 超過のみフィルタ
    MvcResult overrunRes =
        mockMvc
            .perform(
                get("/api/time-entries/report/budget")
                    .param("projectId", String.valueOf(publicPjId))
                    .param("overrunOnly", "true")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + owner.token()))
            .andExpect(status().isOk())
            .andReturn();
    JsonNode overrun = objectMapper.readTree(overrunRes.getResponse().getContentAsString());
    assertThat(overrun.get("issues").size()).isEqualTo(1);
    assertThat(overrun.get("issues").get(0).get("issueId").asLong()).isEqualTo(child1Id);
    assertThat(overrun.get("issues").get(0).get("overrun").asBoolean()).isTrue();

    // 3. 権限チェック: 未認証 401 / 非公開 PJ 直接指定 403 / 全体取得で非公開 PJ が混入しないこと
    mockMvc.perform(get("/api/time-entries/report/summary")).andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            get("/api/time-entries/report/summary")
                .param("projectId", String.valueOf(privatePjId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            get("/api/time-entries/report/budget")
                .param("projectId", String.valueOf(privatePjId))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
        .andExpect(status().isForbidden());

    MvcResult outsiderAllRes =
        mockMvc
            .perform(
                get("/api/time-entries/report/summary")
                    .param("from", "2026-12-01")
                    .param("to", "2026-12-31")
                    .param("groupBy", "PROJECT")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + outsider.token()))
            .andExpect(status().isOk())
            .andReturn();
    assertThat(outsiderAllRes.getResponse().getContentAsString())
        .doesNotContain("PJ tr-prv-" + suffix);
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

  private Long createProject(String token, String identifier, boolean isPublic) throws Exception {
    Map<String, Object> body =
        Map.of(
            "identifier",
            identifier,
            "name",
            "PJ " + identifier,
            "description",
            "レポートテスト",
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

  private Long createIssue(
      String token, Long projectId, String subject, Long parentId, BigDecimal estimatedHours)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("projectId", projectId);
    body.put("trackerId", trackerFeatureId);
    body.put("statusId", statusNewId);
    body.put("priorityId", priorityNormalId);
    body.put("subject", subject);
    if (parentId != null) {
      body.put("parentId", parentId);
    }
    if (estimatedHours != null) {
      body.put("estimatedHours", estimatedHours);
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
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private void logTime(
      String token,
      Long projectId,
      Long issueId,
      String activityName,
      String spentOn,
      BigDecimal hours)
      throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("projectId", projectId);
    if (issueId != null) {
      body.put("issueId", issueId);
    }
    body.put("activityName", activityName);
    body.put("spentOn", spentOn);
    body.put("hours", hours);
    body.put("comments", "テスト作業");
    mockMvc
        .perform(
            post("/api/time-entries")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
        .andExpect(status().isCreated());
  }

  private Long ensureTracker(String name, int order) {
    return trackerRepository.findAll().stream()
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
    return issueStatusRepository.findAll().stream()
        .filter(s -> name.equals(s.getName()))
        .findFirst()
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
    return priorityRepository.findAll().stream()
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

  private record AuthInfo(Long userId, String token) {}
}
