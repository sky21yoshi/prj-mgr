package org.parfait.prjmgr.backend;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

/** チケット一覧 API の未クローズフィルタ（{@code openOnly}）および後方互換性の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueOpenStatusFilterTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository issueStatusRepository;
  @Autowired private PriorityRepository priorityRepository;

  private Long trackerId;
  private Long priorityId;
  private Long statusOpenNewId;
  private Long statusOpenInProgressId;
  private Long statusClosedDoneId;
  private Long statusClosedRejectedId;

  @BeforeEach
  void setUpMasters() {
    if (trackerRepository.count() == 0) {
      Tracker tracker = new Tracker();
      tracker.setName("Feature");
      tracker.setDisplayOrder(1);
      trackerRepository.save(tracker);
    }
    if (priorityRepository.count() == 0) {
      Priority priority = new Priority();
      priority.setName("通常");
      priority.setDefaultPriority(true);
      priority.setDisplayOrder(1);
      priorityRepository.save(priority);
    }
    trackerId = trackerRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();
    priorityId = priorityRepository.findAllByOrderByDisplayOrderAsc().get(0).getId();

    statusOpenNewId = ensureStatus("新規", false, 1).getId();
    statusOpenInProgressId = ensureStatus("進行中", false, 2).getId();
    statusClosedDoneId = ensureStatus("完了", true, 3).getId();
    statusClosedRejectedId = ensureStatus("却下", true, 4).getId();
  }

  @Test
  void openOnlyReturnsOnlyNonClosedIssuesWhileOmittedPreservesBackwardCompatibility()
      throws Exception {
    String suffix = UUID.randomUUID().toString().substring(0, 8);
    String token = registerAndGetToken("openfilter_" + suffix);
    Long projectId = createProject(token, "open-filter-" + suffix);

    createIssue(token, projectId, statusOpenNewId, "未クローズ新規-" + suffix);
    createIssue(token, projectId, statusOpenInProgressId, "未クローズ進行中-" + suffix);
    createIssue(token, projectId, statusClosedDoneId, "クローズ完了-" + suffix);
    createIssue(token, projectId, statusClosedRejectedId, "クローズ却下-" + suffix);

    // openOnly=true は複数のクローズ扱いステータス（完了・却下）をすべて除外する
    mockMvc
        .perform(
            get("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .param("projectId", String.valueOf(projectId))
                .param("openOnly", "true"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(2)))
        .andExpect(
            jsonPath(
                "$.content[*].subject",
                containsInAnyOrder("未クローズ新規-" + suffix, "未クローズ進行中-" + suffix)));

    // openOnly 未指定時は後方互換性を維持し、クローズ済みを含む全 4 件を返却する
    mockMvc
        .perform(
            get("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .param("projectId", String.valueOf(projectId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(4)));

    // openOnly=true と keyword の併用絞り込みができること
    mockMvc
        .perform(
            get("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .param("projectId", String.valueOf(projectId))
                .param("openOnly", "true")
                .param("keyword", "進行中"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].subject").value("未クローズ進行中-" + suffix));

    // クローズ済み個別ステータス指定時は該当ステータスのみ取得できること
    mockMvc
        .perform(
            get("/api/issues")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .param("projectId", String.valueOf(projectId))
                .param("statusId", String.valueOf(statusClosedRejectedId)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].subject").value("クローズ却下-" + suffix));
  }

  private IssueStatus ensureStatus(String name, boolean closed, int order) {
    return issueStatusRepository.findAllByOrderByDisplayOrderAsc().stream()
        .filter(s -> name.equals(s.getName()))
        .findFirst()
        .orElseGet(
            () -> {
              IssueStatus status = new IssueStatus();
              status.setName(name);
              status.setClosed(closed);
              status.setDisplayOrder(order);
              return issueStatusRepository.save(status);
            });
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
                                "password123",
                                "displayName",
                                "テストユーザー"))))
            .andExpect(status().isCreated())
            .andReturn();
    JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
    return json.get("accessToken").asText();
  }

  private Long createProject(String token, String identifier) throws Exception {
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
                                "テストプロジェクト-" + identifier,
                                "publicProject",
                                true))))
            .andExpect(status().isCreated())
            .andReturn();
    return objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asLong();
  }

  private void createIssue(String token, Long projectId, Long statusId, String subject)
      throws Exception {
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
                            subject))))
        .andExpect(status().isCreated());
  }
}
