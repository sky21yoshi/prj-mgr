package org.parfait.prjmgr.frontend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PriorityDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserGroupDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 統合された担当者欄（起票・編集・詳細・一括編集・テンプレート一括起票・一覧フィルタ）の MockMvc テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueUnifiedAssigneeControllerTest {

  @Autowired private MockMvc mockMvc;
  @MockitoBean private BackendApiClient apiClient;

  @BeforeEach
  void setUpMocks() {
    MasterResponse masters =
        new MasterResponse(
            List.of(new TrackerDto(1L, "Feature", "desc", 1)),
            List.of(new IssueStatusDto(1L, "新規", false, 1)),
            List.of(new PriorityDto(1L, "通常", true, 1)),
            List.of());
    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "demo",
            "デモPJ",
            "",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    UserDto user =
        new UserDto(
            1L, "yamada", "yamada@example.com", "山田太郎", "ja", false, true, OffsetDateTime.now());
    UserGroupDto group =
        new UserGroupDto(2L, "開発チーム", "desc", OffsetDateTime.now(), OffsetDateTime.now());

    when(apiClient.getMasters("jwt-token")).thenReturn(masters);
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(project));
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of(user));
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of(group));
    when(apiClient.listVersions("jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listIssueTemplates("jwt-token", 1L, true)).thenReturn(List.of());
  }

  @Test
  void createFormRendersUnifiedSelectAndHidesGroupOptgroupWhenNoGroups() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(get("/issues/new").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(content().string(containsString("name=\"assignee\"")))
        .andExpect(content().string(containsString("<optgroup label=\"ユーザー\">")))
        .andExpect(content().string(containsString("<optgroup label=\"グループ\">")))
        .andExpect(content().string(containsString("value=\"user:1\"")))
        .andExpect(content().string(containsString("value=\"group:2\"")));

    // グループが 0 件のときはグループ optgroup を出力しない
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());
    mockMvc
        .perform(get("/issues/new").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("<optgroup label=\"グループ\">"))));
  }

  @Test
  void createIssueParsesGroupSelectionAndRejectsInvalidFormat() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.createIssue(eq("jwt-token"), any(IssueRequest.class)))
        .thenReturn(sampleIssue(100L, null, null, 2L, "開発チーム"));

    mockMvc
        .perform(
            post("/issues")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("trackerId", "1")
                .param("statusId", "1")
                .param("priorityId", "1")
                .param("subject", "グループ担当起票")
                .param("assignee", "group:2"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/100"));

    ArgumentCaptor<IssueRequest> captor = ArgumentCaptor.forClass(IssueRequest.class);
    verify(apiClient).createIssue(eq("jwt-token"), captor.capture());
    assertThat(captor.getValue().assigneeId()).isNull();
    assertThat(captor.getValue().assigneeGroupId()).isEqualTo(2L);

    // BUG-M4: 不正形式時は入力内容を保持したままフォームを再描画する
    mockMvc
        .perform(
            post("/issues")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("trackerId", "1")
                .param("statusId", "1")
                .param("priorityId", "1")
                .param("subject", "不正形式")
                .param("assignee", "invalid:99"))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(model().attributeExists("errorMessage"))
        .andExpect(content().string(containsString("不正形式")));
  }

  @Test
  void bulkCreateParsesUnifiedCommonAndItemAssignees() throws Exception {
    MockHttpSession session = authenticatedSession();
    session.setAttribute(
        IssueController.BULK_SUBMISSION_TOKENS_SESSION_KEY,
        new LinkedHashSet<>(Set.of("test-token-unified")));
    when(apiClient.bulkCreateIssues(eq("jwt-token"), eq(10L), any(BulkIssueCreateRequest.class)))
        .thenReturn(new BulkIssueCreateResponseDto(2, List.of()));

    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "10")
                .param("assignee", "group:2")
                .param("submissionToken", "test-token-unified")
                .param("itemTemplateItemId", "101", "102")
                .param("itemIncludedId", "101", "102")
                .param("itemSubject", "明細A", "明細B")
                .param("itemAssignee", "user:1", "unassigned"))
        .andExpect(status().is3xxRedirection());

    ArgumentCaptor<BulkIssueCreateRequest> captor =
        ArgumentCaptor.forClass(BulkIssueCreateRequest.class);
    verify(apiClient).bulkCreateIssues(eq("jwt-token"), eq(10L), captor.capture());
    BulkIssueCreateRequest sent = captor.getValue();
    assertThat(sent.assigneeId()).isNull();
    assertThat(sent.assigneeGroupId()).isEqualTo(2L);
    assertThat(sent.items()).hasSize(2);
    assertThat(sent.items().get(0).assigneeId()).isEqualTo(1L);
    assertThat(sent.items().get(0).assigneeGroupId()).isNull();
    assertThat(sent.items().get(1).clearAssignee()).isTrue();
  }

  @Test
  void bulkEditUnifiedClearAndGroupSelectionWork() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.bulkEditIssues(eq("jwt-token"), any(IssueBulkEditRequest.class)))
        .thenReturn(new IssueBulkEditResponseDto(1, List.of()));

    mockMvc
        .perform(
            post("/issues/bulk-edit")
                .with(csrf())
                .session(session)
                .param("issueIds", "10")
                .param("assignee", "__CLEAR__"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues"));

    ArgumentCaptor<IssueBulkEditRequest> captor =
        ArgumentCaptor.forClass(IssueBulkEditRequest.class);
    verify(apiClient).bulkEditIssues(eq("jwt-token"), captor.capture());
    assertThat(captor.getValue().clearAssignee()).isTrue();
    assertThat(captor.getValue().clearAssigneeGroup()).isTrue();
  }

  @Test
  void listFilterSupportsUnifiedUserGroupUnassignedAndInvalidValues() throws Exception {
    MockHttpSession session = authenticatedSession();
    PageDto<IssueDto> page =
        new PageDto<>(List.of(sampleIssue(1L, null, null, 2L, "開発チーム")), 0, 20, 25L, 2);

    // 未割り当て検索
    when(apiClient.searchIssues(
            "jwt-token",
            null,
            null,
            Boolean.TRUE,
            null,
            null,
            null,
            null,
            false,
            Boolean.TRUE,
            null,
            Boolean.TRUE,
            0,
            20))
        .thenReturn(page);
    mockMvc
        .perform(get("/issues").session(session).param("assignee", "unassigned"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("assignee=unassigned")));

    // 個人ユーザー検索
    when(apiClient.searchIssues(
            "jwt-token",
            null,
            null,
            Boolean.TRUE,
            null,
            null,
            1L,
            null,
            false,
            null,
            null,
            Boolean.TRUE,
            0,
            20))
        .thenReturn(page);
    mockMvc
        .perform(get("/issues").session(session).param("assignee", "user:1"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("assignee=user:1")));

    // グループ検索
    when(apiClient.searchIssues(
            "jwt-token",
            null,
            null,
            Boolean.TRUE,
            null,
            null,
            null,
            2L,
            false,
            null,
            null,
            Boolean.TRUE,
            0,
            20))
        .thenReturn(page);
    mockMvc
        .perform(get("/issues").session(session).param("assignee", "group:2"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("グループ: 開発チーム")));

    // 不正値は 0 件空ページ
    mockMvc
        .perform(get("/issues").session(session).param("assignee", "bogus"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("該当するチケットはありません。")));
  }

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    UserDto user =
        new UserDto(
            1L, "admin", "admin@example.com", "管理者", "ja", true, true, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, user);
    return session;
  }

  private IssueDto sampleIssue(
      Long id, Long assigneeId, String assigneeName, Long groupId, String groupName) {
    return new IssueDto(
        id,
        1L,
        "デモPJ",
        1L,
        "Feature",
        1L,
        "新規",
        false,
        1L,
        "通常",
        null,
        null,
        null,
        "サンプル題名",
        "desc",
        1L,
        "管理者",
        assigneeId,
        assigneeName,
        groupId,
        groupName,
        null,
        null,
        null,
        (short) 0,
        OffsetDateTime.now(),
        OffsetDateTime.now());
  }
}
