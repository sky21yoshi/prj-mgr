package org.parfait.prjmgr.backend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.backend.dto.BulkIssueCreateRequest;
import org.parfait.prjmgr.backend.dto.BulkIssueItemOverride;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.parfait.prjmgr.backend.entity.IssueTemplate;
import org.parfait.prjmgr.backend.entity.IssueTemplateItem;
import org.parfait.prjmgr.backend.entity.Priority;
import org.parfait.prjmgr.backend.entity.Project;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.parfait.prjmgr.backend.entity.Role;
import org.parfait.prjmgr.backend.entity.Tracker;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.IssueStatusRepository;
import org.parfait.prjmgr.backend.repository.IssueTemplateRepository;
import org.parfait.prjmgr.backend.repository.PriorityRepository;
import org.parfait.prjmgr.backend.repository.ProjectMemberRepository;
import org.parfait.prjmgr.backend.repository.ProjectRepository;
import org.parfait.prjmgr.backend.repository.RoleRepository;
import org.parfait.prjmgr.backend.repository.TrackerRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

/** チケットテンプレート一括起票改善（個別調整・親子セット起票・変数展開）の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IssueTemplateBulkImprovementTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private UserRepository userRepository;
  @Autowired private RoleRepository roleRepository;
  @Autowired private ProjectRepository projectRepository;
  @Autowired private ProjectMemberRepository projectMemberRepository;
  @Autowired private TrackerRepository trackerRepository;
  @Autowired private IssueStatusRepository statusRepository;
  @Autowired private PriorityRepository priorityRepository;
  @Autowired private IssueTemplateRepository templateRepository;
  @Autowired private IssueRepository issueRepository;
  @Autowired private PasswordEncoder passwordEncoder;

  private User memberUser;
  private User subAssignee;
  private Project project;
  private Tracker tracker;
  private IssueStatus status;
  private Priority priority;
  private IssueTemplate template;
  private String token;

  @BeforeEach
  void setUp() throws Exception {
    Role devRole =
        roleRepository.findAll().stream()
            .filter(r -> r.getPermissions().contains("ISSUE_CREATE"))
            .findFirst()
            .orElseGet(
                () -> {
                  Role role = new Role();
                  role.setName("開発者テスト");
                  role.setDisplayOrder(2);
                  role.setPermissions(List.of("ISSUE_VIEW", "ISSUE_CREATE", "ISSUE_EDIT"));
                  return roleRepository.save(role);
                });

    memberUser = createUser("tpl_imp_user", "tpl_imp_user@example.com", "Template User");
    subAssignee = createUser("tpl_imp_sub", "tpl_imp_sub@example.com", "Sub Assignee");

    project = new Project();
    project.setIdentifier("tpl-imp-prj");
    project.setName("テンプレート改善プロジェクト");
    project = projectRepository.save(project);

    addMember(project, memberUser, devRole);
    addMember(project, subAssignee, devRole);

    tracker =
        trackerRepository.findAll().stream()
            .findFirst()
            .orElseGet(
                () -> {
                  Tracker t = new Tracker();
                  t.setName("Feature");
                  t.setDisplayOrder(1);
                  return trackerRepository.save(t);
                });
    status =
        statusRepository.findAll().stream()
            .findFirst()
            .orElseGet(
                () -> {
                  IssueStatus s = new IssueStatus();
                  s.setName("New");
                  s.setClosed(false);
                  s.setDisplayOrder(1);
                  return statusRepository.save(s);
                });
    priority =
        priorityRepository.findAll().stream()
            .findFirst()
            .orElseGet(
                () -> {
                  Priority p = new Priority();
                  p.setName("Normal");
                  p.setDefaultPriority(true);
                  p.setDisplayOrder(1);
                  return priorityRepository.save(p);
                });

    IssueTemplate tpl = new IssueTemplate();
    tpl.setProject(project);
    tpl.setName("機能開発セット");
    tpl.setDescription("設計・実装・テスト一式");
    tpl.setActive(true);
    tpl.setCreatedBy(memberUser);
    tpl.replaceItems(
        List.of(
            buildItem(
                1, "[{{機能名}}] 親タスク {{対象日}}", "親説明: {{機能名}}\n期限: {{対象日}}", new BigDecimal("2.0")),
            buildItem(2, "[{{機能名}}] 実装", "実装説明: {{機能名}}", new BigDecimal("4.0")),
            buildItem(3, "[{{機能名}}] テスト", "テスト説明: {{機能名}}", new BigDecimal("1.5"))));
    template = templateRepository.save(tpl);

    token = loginAndGetToken("tpl_imp_user", "password123");
  }

  @Test
  void bulkCreateSupportsSkipOverridesAndVariableExpansion() throws Exception {
    List<IssueTemplateItem> items = template.getItems();
    BulkIssueCreateRequest req =
        new BulkIssueCreateRequest(
            project.getId(),
            null,
            memberUser.getId(),
            null,
            null,
            false,
            Map.of("機能名", "プロフィール"),
            List.of(
                new BulkIssueItemOverride(
                    items.get(0).getId(), true, "[{{機能名}}] 親タスク調整", null, new BigDecimal("3.0")),
                new BulkIssueItemOverride(
                    items.get(1).getId(), false, "[{{機能名}}] 実装", null, new BigDecimal("4.0")),
                new BulkIssueItemOverride(
                    items.get(2).getId(),
                    true,
                    "[{{機能名}}] テスト",
                    subAssignee.getId(),
                    new BigDecimal("2.5"))));

    MvcResult res =
        mockMvc
            .perform(
                post("/api/issue-templates/" + template.getId() + "/bulk-create")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.createdCount").value(2))
            .andReturn();

    JsonNode body = objectMapper.readTree(res.getResponse().getContentAsString());
    JsonNode created0 = body.get("issues").get(0);
    JsonNode created1 = body.get("issues").get(1);

    assertThat(created0.get("subject").asText()).isEqualTo("[プロフィール] 親タスク調整");
    assertThat(created0.get("description").asText()).isEqualTo("親説明: プロフィール\n期限: ");
    assertThat(created0.get("assigneeId").asLong()).isEqualTo(memberUser.getId());
    assertThat(created0.get("estimatedHours").decimalValue()).isEqualByComparingTo("3.0");

    assertThat(created1.get("subject").asText()).isEqualTo("[プロフィール] テスト");
    assertThat(created1.get("assigneeId").asLong()).isEqualTo(subAssignee.getId());
    assertThat(created1.get("estimatedHours").decimalValue()).isEqualByComparingTo("2.5");
  }

  @Test
  void bulkCreateRejectsWhenAllItemsExcludedOrInvalidItemId() throws Exception {
    List<IssueTemplateItem> items = template.getItems();
    BulkIssueCreateRequest noneReq =
        new BulkIssueCreateRequest(
            project.getId(),
            null,
            null,
            null,
            null,
            false,
            null,
            List.of(
                new BulkIssueItemOverride(items.get(0).getId(), false, "A", null, null),
                new BulkIssueItemOverride(items.get(1).getId(), false, "B", null, null),
                new BulkIssueItemOverride(items.get(2).getId(), false, "C", null, null)));

    mockMvc
        .perform(
            post("/api/issue-templates/" + template.getId() + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(noneReq)))
        .andExpect(status().isBadRequest());

    BulkIssueCreateRequest invalidItemReq =
        new BulkIssueCreateRequest(
            project.getId(),
            null,
            null,
            null,
            null,
            false,
            null,
            List.of(new BulkIssueItemOverride(999999L, true, "Invalid", null, null)));

    mockMvc
        .perform(
            post("/api/issue-templates/" + template.getId() + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(invalidItemReq)))
        .andExpect(status().isBadRequest());
  }

  @Test
  void bulkCreateParentChildSetChainsToFirstIssueAndSupportsCommonParent() throws Exception {
    Issue epic = new Issue();
    epic.setProject(project);
    epic.setTracker(tracker);
    epic.setStatus(status);
    epic.setPriority(priority);
    epic.setAuthor(memberUser);
    epic.setSubject("親エピック");
    epic = issueRepository.save(epic);

    List<IssueTemplateItem> items = template.getItems();
    BulkIssueCreateRequest req =
        new BulkIssueCreateRequest(
            project.getId(),
            null,
            null,
            null,
            epic.getId(),
            true,
            Map.of("機能名", "検索", "対象日", "2026-12-10"),
            List.of(
                new BulkIssueItemOverride(items.get(0).getId(), true, null, null, null),
                new BulkIssueItemOverride(items.get(1).getId(), true, null, null, null),
                new BulkIssueItemOverride(items.get(2).getId(), true, null, null, null)));

    MvcResult res =
        mockMvc
            .perform(
                post("/api/issue-templates/" + template.getId() + "/bulk-create")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.createdCount").value(3))
            .andReturn();

    JsonNode issues = objectMapper.readTree(res.getResponse().getContentAsString()).get("issues");
    long firstId = issues.get(0).get("id").asLong();
    assertThat(issues.get(0).get("parentId").asLong()).isEqualTo(epic.getId());
    assertThat(issues.get(1).get("parentId").asLong()).isEqualTo(firstId);
    assertThat(issues.get(2).get("parentId").asLong()).isEqualTo(firstId);
  }

  @Test
  void bulkCreateRejectsBlankSubjectAfterVariableSubstitutionAndKeepsLegacyCompatibility()
      throws Exception {
    IssueTemplate varOnlyTpl = new IssueTemplate();
    varOnlyTpl.setProject(project);
    varOnlyTpl.setName("変数のみ題名");
    varOnlyTpl.setActive(true);
    varOnlyTpl.setCreatedBy(memberUser);
    varOnlyTpl.replaceItems(List.of(buildItem(1, "{{タイトル}}", "説明", null)));
    varOnlyTpl = templateRepository.save(varOnlyTpl);

    BulkIssueCreateRequest blankSubjectReq =
        new BulkIssueCreateRequest(project.getId(), null, null, null, null, false, Map.of(), null);

    mockMvc
        .perform(
            post("/api/issue-templates/" + varOnlyTpl.getId() + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(blankSubjectReq)))
        .andExpect(status().isBadRequest());

    BulkIssueCreateRequest legacyReq =
        new BulkIssueCreateRequest(project.getId(), null, null, null, null);
    mockMvc
        .perform(
            post("/api/issue-templates/" + template.getId() + "/bulk-create")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(legacyReq)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.createdCount").value(3));
  }

  private IssueTemplateItem buildItem(
      int order, String subject, String description, BigDecimal estimatedHours) {
    IssueTemplateItem item = new IssueTemplateItem();
    item.setDisplayOrder(order);
    item.setTracker(tracker);
    item.setStatus(status);
    item.setPriority(priority);
    item.setSubject(subject);
    item.setDescription(description);
    item.setEstimatedHours(estimatedHours);
    return item;
  }

  private User createUser(String username, String email, String displayName) {
    User user = new User();
    user.setUsername(username);
    user.setEmail(email);
    user.setDisplayName(displayName);
    user.setPasswordHash(passwordEncoder.encode("password123"));
    user.setLanguage("ja");
    user.setAdmin(false);
    user.setActive(true);
    return userRepository.save(user);
  }

  private void addMember(Project targetProject, User user, Role role) {
    ProjectMember member = new ProjectMember();
    member.setProject(targetProject);
    member.setUser(user);
    member.setRoles(new HashSet<>(Set.of(role)));
    projectMemberRepository.save(member);
  }

  private String loginAndGetToken(String username, String password) throws Exception {
    MvcResult res =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        objectMapper.writeValueAsString(
                            Map.of("username", username, "password", password))))
            .andExpect(status().isOk())
            .andReturn();
    return objectMapper
        .readTree(res.getResponse().getContentAsString())
        .get("accessToken")
        .asText();
  }
}
