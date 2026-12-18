package org.parfait.prjmgr.frontend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.LinkedIssueSummaryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PageDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PasswordResetResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRepositoryDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectRepositoryRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RepositoryCommitDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RepositoryConnectionTestDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserGroupDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** フロントエンドの認証リダイレクトおよび画面表示の統合テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class FrontendControllersTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void unauthenticatedProjectsRedirectsToLogin() throws Exception {
    mockMvc
        .perform(get("/projects"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/login"));
  }

  @Test
  void loginAndViewProjectsSucceeds() throws Exception {
    UserDto user =
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now());
    AuthResponse auth = new AuthResponse("dummy-jwt-token", "Bearer", user);
    when(apiClient.login(any())).thenReturn(auth);
    when(apiClient.listProjects("dummy-jwt-token"))
        .thenReturn(
            List.of(
                new ProjectDto(
                    1L,
                    null,
                    "prj-alpha",
                    "Alpha Project",
                    "説明",
                    "ACTIVE",
                    true,
                    OffsetDateTime.now(),
                    OffsetDateTime.now())));

    MockHttpSession session = new MockHttpSession();
    mockMvc
        .perform(
            post("/login")
                .with(csrf())
                .session(session)
                .param("username", "alice")
                .param("password", "password123"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"));

    mockMvc
        .perform(get("/projects").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("projects/list"))
        .andExpect(model().attributeExists("projects"))
        .andExpect(
            model()
                .attribute(
                    "currentUser", session.getAttribute(SessionAuthHelper.SESSION_USER_KEY)));
  }

  @Test
  void issueSummaryReturnsSubjectAndCreateAcceptsParentId() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "dummy-jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now()));

    IssueDto parentIssue =
        new IssueDto(
            10L,
            1L,
            "Alpha Project",
            1L,
            "Feature",
            1L,
            "新規",
            false,
            2L,
            "通常",
            null,
            null,
            null,
            "親チケット題名",
            "説明",
            1L,
            "Alice",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            (short) 0,
            OffsetDateTime.now(),
            OffsetDateTime.now());

    when(apiClient.getIssue("dummy-jwt-token", 10L)).thenReturn(parentIssue);
    when(apiClient.getIssue("dummy-jwt-token", 999L))
        .thenThrow(new BackendApiException(404, "チケットが見つかりません"));

    mockMvc
        .perform(get("/issues/10/summary").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(10))
        .andExpect(jsonPath("$.subject").value("親チケット題名"))
        .andExpect(jsonPath("$.projectName").value("Alpha Project"));

    mockMvc.perform(get("/issues/999/summary").session(session)).andExpect(status().isNotFound());

    IssueDto childIssue =
        new IssueDto(
            11L,
            1L,
            "Alpha Project",
            1L,
            "Feature",
            1L,
            "新規",
            false,
            2L,
            "通常",
            10L,
            null,
            null,
            "子チケット",
            null,
            1L,
            "Alice",
            null,
            null,
            2L,
            "開発チーム",
            null,
            null,
            null,
            (short) 0,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.getMasters("dummy-jwt-token"))
        .thenReturn(new MasterResponse(List.of(), List.of(), List.of(), List.of()));
    when(apiClient.listGroups("dummy-jwt-token"))
        .thenReturn(
            List.of(
                new UserGroupDto(
                    2L, "開発チーム", "開発グループ", OffsetDateTime.now(), OffsetDateTime.now())));
    when(apiClient.createIssue(eq("dummy-jwt-token"), any())).thenReturn(childIssue);

    mockMvc
        .perform(get("/issues/new").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(model().attributeExists("groups"));

    mockMvc
        .perform(
            post("/issues")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("trackerId", "1")
                .param("statusId", "1")
                .param("priorityId", "2")
                .param("parentId", "10")
                .param("assigneeGroupId", "2")
                .param("subject", "子チケット"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/11"));
  }

  @Test
  void listIssuesSupportsAssigneeGroupFilterAndPagination() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "dummy-jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L, "alice", "alice@example.com", "Alice", "ja", false, true, OffsetDateTime.now()));

    IssueDto groupedIssue =
        new IssueDto(
            20L,
            1L,
            "Alpha Project",
            1L,
            "Feature",
            1L,
            "新規",
            false,
            2L,
            "通常",
            null,
            null,
            null,
            "グループ絞り込み対象",
            null,
            1L,
            "Alice",
            null,
            null,
            2L,
            "開発チーム",
            null,
            null,
            null,
            (short) 0,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.getMasters("dummy-jwt-token"))
        .thenReturn(new MasterResponse(List.of(), List.of(), List.of(), List.of()));
    when(apiClient.listProjects("dummy-jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("dummy-jwt-token"))
        .thenReturn(
            List.of(
                new UserGroupDto(
                    2L, "開発チーム", "開発グループ", OffsetDateTime.now(), OffsetDateTime.now())));
    when(apiClient.searchIssues(
            eq("dummy-jwt-token"),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            eq(Boolean.TRUE),
            anyInt(),
            anyInt()))
        .thenReturn(new PageDto<>(List.of(groupedIssue), 0, 20, 25L, 2));

    // 特定グループとステータスの複合絞り込み、およびページングリンクへの条件保持を検証
    mockMvc
        .perform(
            get("/issues").session(session).param("assigneeGroupId", "2").param("statusId", "1"))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/list"))
        .andExpect(model().attributeExists("groups"))
        .andExpect(model().attribute("assigneeGroupId", "2"))
        .andExpect(model().attribute("assignee", "group:2"))
        .andExpect(content().string(containsString("未割り当て")))
        .andExpect(content().string(containsString("assignee=group:2")));
    verify(apiClient)
        .searchIssues(
            "dummy-jwt-token",
            null,
            1L,
            null,
            null,
            null,
            null,
            2L,
            false,
            null,
            null,
            Boolean.TRUE,
            0,
            20);

    // 未設定指定時は unassignedGroup=true かつデフォルト openOnly=true でバックエンド検索されることを検証
    mockMvc
        .perform(get("/issues").session(session).param("assigneeGroupId", "unassigned"))
        .andExpect(status().isOk())
        .andExpect(model().attribute("assigneeGroupId", "unassigned"));
    verify(apiClient)
        .searchIssues(
            "dummy-jwt-token",
            null,
            null,
            Boolean.TRUE,
            null,
            null,
            null,
            null,
            true,
            null,
            null,
            Boolean.TRUE,
            0,
            20);

    // 不正文字列指定時は例外にせず安全に 0 件表示されることを検証
    mockMvc
        .perform(get("/issues").session(session).param("assigneeGroupId", "invalid"))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/list"))
        .andExpect(content().string(containsString("該当するチケットはありません。")));
  }

  @Test
  void loginFailureDisplaysUnifiedErrorMessageOnLoginView() throws Exception {
    when(apiClient.login(any())).thenThrow(new BackendApiException(401, "ユーザー名またはパスワードが違います。"));

    mockMvc
        .perform(
            post("/login").with(csrf()).param("username", "alice").param("password", "wrongpass"))
        .andExpect(status().isOk())
        .andExpect(view().name("auth/login"))
        .andExpect(model().attribute("errorMessage", "ユーザー名またはパスワードが違います。"))
        .andExpect(model().attribute("username", "alice"));
  }

  @Test
  void adminUserManagementAllowsResetAndDisplaysTemporaryPasswordOnce() throws Exception {
    MockHttpSession session = new MockHttpSession();
    UserDto adminUser =
        new UserDto(
            1L, "admin", "admin@example.com", "Admin", "ja", true, true, OffsetDateTime.now());
    UserDto targetUser =
        new UserDto(
            2L, "yoshi", "yoshi@example.com", "Yoshi", "ja", false, true, OffsetDateTime.now());
    UserDto inactiveUser =
        new UserDto(
            3L, "old", "old@example.com", "Old User", "ja", false, false, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "admin-jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, adminUser);

    when(apiClient.listUsers("admin-jwt-token"))
        .thenReturn(List.of(adminUser, targetUser, inactiveUser));
    PasswordResetResponseDto resetDto = new PasswordResetResponseDto(2L, "yoshi", "Abcd1234Efgh");
    when(apiClient.resetUserPassword("admin-jwt-token", 2L)).thenReturn(resetDto);

    mockMvc
        .perform(get("/admin/users").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("admin/users"))
        .andExpect(content().string(containsString("ユーザー管理")))
        .andExpect(content().string(containsString("本人（対象外）")))
        .andExpect(content().string(containsString("無効ユーザー（対象外）")))
        .andExpect(content().string(containsString("パスワード初期化")));

    mockMvc
        .perform(post("/admin/users/2/reset-password").with(csrf()).session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/admin/users"))
        .andExpect(flash().attribute("resetResult", resetDto))
        .andExpect(flash().attributeExists("successMessage"));

    // 1回目のリダイレクト先 GET では一時パスワードが表示され、2回目（再読み込み）では消えることを検証
    mockMvc
        .perform(get("/admin/users").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("Abcd1234Efgh")));

    mockMvc
        .perform(get("/admin/users").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("Abcd1234Efgh"))));
  }

  @Test
  void nonAdminCannotAccessAdminUserManagement() throws Exception {
    MockHttpSession session = new MockHttpSession();
    UserDto normalUser =
        new UserDto(
            2L, "yoshi", "yoshi@example.com", "Yoshi", "ja", false, true, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "user-jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, normalUser);
    when(apiClient.listProjects("user-jwt-token")).thenReturn(List.of());

    mockMvc
        .perform(get("/projects").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(not(containsString("/admin/users"))));

    mockMvc
        .perform(get("/admin/users").session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"))
        .andExpect(flash().attributeExists("errorMessage"));

    mockMvc
        .perform(post("/admin/users/3/reset-password").with(csrf()).session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/"))
        .andExpect(flash().attributeExists("errorMessage"));
  }

  @Test
  void issueTemplatesAndBulkCreateWorkEndToEnd() throws Exception {
    MockHttpSession session = new MockHttpSession();
    UserDto adminUser =
        new UserDto(
            1L, "admin", "admin@example.com", "Admin", "ja", true, true, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "tpl-jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, adminUser);

    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "prj-alpha",
            "Alpha Project",
            "説明",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    IssueTemplateItemDto itemDto =
        new IssueTemplateItemDto(1L, 1, 1L, "Feature", 1L, "新規", 2L, "通常", "基本設計", "詳細", null);
    IssueTemplateDto templateDto =
        new IssueTemplateDto(
            100L,
            1L,
            "Alpha Project",
            "開発セット",
            "説明",
            true,
            1L,
            "Admin",
            List.of(itemDto),
            OffsetDateTime.now(),
            OffsetDateTime.now());

    when(apiClient.listProjects("tpl-jwt-token")).thenReturn(List.of(project));
    when(apiClient.getMasters("tpl-jwt-token"))
        .thenReturn(new MasterResponse(List.of(), List.of(), List.of(), List.of()));
    when(apiClient.listIssueTemplates("tpl-jwt-token", null, false))
        .thenReturn(List.of(templateDto));
    when(apiClient.listIssueTemplates("tpl-jwt-token", 1L, true)).thenReturn(List.of(templateDto));
    when(apiClient.listVersions("tpl-jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listUsers("tpl-jwt-token")).thenReturn(List.of(adminUser));
    when(apiClient.listGroups("tpl-jwt-token")).thenReturn(List.of());
    when(apiClient.createIssueTemplate(eq("tpl-jwt-token"), any())).thenReturn(templateDto);

    mockMvc
        .perform(get("/issue-templates").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issue-templates/list"))
        .andExpect(content().string(containsString("開発セット")));

    mockMvc
        .perform(get("/issue-templates/new").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issue-templates/form"));

    mockMvc
        .perform(
            post("/issue-templates")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("name", "開発セット")
                .param("active", "true")
                .param("itemTrackerId", "1")
                .param("itemStatusId", "1")
                .param("itemPriorityId", "2")
                .param("itemSubject", "基本設計"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issue-templates"));

    IssueDto createdIssue =
        new IssueDto(
            55L,
            1L,
            "Alpha Project",
            1L,
            "Feature",
            1L,
            "新規",
            false,
            2L,
            "通常",
            10L,
            null,
            null,
            "基本設計",
            "詳細",
            1L,
            "Admin",
            null,
            null,
            2L,
            "開発チーム",
            null,
            null,
            null,
            (short) 0,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    BulkIssueCreateResponseDto bulkResp = new BulkIssueCreateResponseDto(1, List.of(createdIssue));
    when(apiClient.bulkCreateIssues(eq("tpl-jwt-token"), eq(100L), any())).thenReturn(bulkResp);

    var formResult =
        mockMvc
            .perform(get("/issues/bulk-new").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("issues/bulk-form"))
            .andExpect(content().string(containsString("開発セット")))
            .andReturn();
    String submissionToken =
        (String) formResult.getModelAndView().getModel().get("submissionToken");

    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "100")
                .param("parentId", "10")
                .param("submissionToken", submissionToken))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/bulk-new?projectId=1&templateId=100"))
        .andExpect(flash().attribute("bulkResult", bulkResp))
        .andExpect(flash().attributeExists("successMessage"));
  }

  @Test
  void bulkCreateFormDisplaysStartDateFieldAndValidatesSubmittedStartDate() throws Exception {
    MockHttpSession session = new MockHttpSession();
    UserDto adminUser =
        new UserDto(
            1L, "admin", "admin@example.com", "Admin", "ja", true, true, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "sd-jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, adminUser);

    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "prj-alpha",
            "Alpha Project",
            "説明",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    IssueTemplateItemDto itemDto =
        new IssueTemplateItemDto(1L, 1, 1L, "Feature", 1L, "新規", 2L, "通常", "基本設計", "詳細", null);
    IssueTemplateDto templateDto =
        new IssueTemplateDto(
            100L,
            1L,
            "Alpha Project",
            "開発セット",
            "説明",
            true,
            1L,
            "Admin",
            List.of(itemDto),
            OffsetDateTime.now(),
            OffsetDateTime.now());

    when(apiClient.listProjects("sd-jwt-token")).thenReturn(List.of(project));
    when(apiClient.listIssueTemplates("sd-jwt-token", 1L, true)).thenReturn(List.of(templateDto));
    when(apiClient.listVersions("sd-jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listUsers("sd-jwt-token")).thenReturn(List.of(adminUser));
    when(apiClient.listGroups("sd-jwt-token")).thenReturn(List.of());

    BulkIssueCreateResponseDto bulkResp = new BulkIssueCreateResponseDto(1, List.of());
    when(apiClient.bulkCreateIssues(eq("sd-jwt-token"), eq(100L), any())).thenReturn(bulkResp);

    // 1. 画面初期表示: 開始日（共通・任意）が空欄（value 未設定）で表示される
    var form1 =
        mockMvc
            .perform(get("/issues/bulk-new").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("issues/bulk-form"))
            .andExpect(content().string(containsString("開始予定日（共通・任意）")))
            .andExpect(
                content()
                    .string(containsString("id=\"b-start-date\" name=\"startDate\" type=\"date\"")))
            .andReturn();
    String token1 = (String) form1.getModelAndView().getModel().get("submissionToken");

    // 2. 有効な startDate 指定で POST → BackendApiClient に LocalDate として渡される
    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "100")
                .param("startDate", "2026-12-20")
                .param("submissionToken", token1))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/bulk-new?projectId=1&templateId=100"))
        .andExpect(flash().attributeExists("successMessage"));

    ArgumentCaptor<BulkIssueCreateRequest> captor =
        ArgumentCaptor.forClass(BulkIssueCreateRequest.class);
    verify(apiClient).bulkCreateIssues(eq("sd-jwt-token"), eq(100L), captor.capture());
    assertThat(captor.getValue().startDate()).isEqualTo(LocalDate.of(2026, 12, 20));

    // 3. 空欄で POST → BackendApiClient に startDate = null として渡される
    var form2 =
        mockMvc
            .perform(get("/issues/bulk-new").session(session))
            .andExpect(status().isOk())
            .andReturn();
    String token2 = (String) form2.getModelAndView().getModel().get("submissionToken");
    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "100")
                .param("startDate", "")
                .param("submissionToken", token2))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attributeExists("successMessage"));

    // 4. 不正な日付形式で POST → BackendApiClient は呼ばれず errorMessage でリダイレクトされる
    var form3 =
        mockMvc
            .perform(get("/issues/bulk-new").session(session))
            .andExpect(status().isOk())
            .andReturn();
    String token3 = (String) form3.getModelAndView().getModel().get("submissionToken");
    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "100")
                .param("startDate", "2026-99-99")
                .param("submissionToken", token3))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/bulk-new?projectId=1&templateId=100"))
        .andExpect(flash().attribute("errorMessage", "開始予定日は YYYY-MM-DD 形式で指定してください"));

    ArgumentCaptor<BulkIssueCreateRequest> allCaptor =
        ArgumentCaptor.forClass(BulkIssueCreateRequest.class);
    verify(apiClient, times(2)).bulkCreateIssues(eq("sd-jwt-token"), eq(100L), allCaptor.capture());
    assertThat(allCaptor.getAllValues().get(0).startDate()).isEqualTo(LocalDate.of(2026, 12, 20));
    assertThat(allCaptor.getAllValues().get(1).startDate()).isNull();
  }

  @Test
  void issueActualDatesListDetailFormAndBulkEditBinding() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "ad-jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L, "user1", "u1@example.com", "ユーザー1", "ja", false, true, OffsetDateTime.now()));

    IssueDto sampleIssue =
        new IssueDto(
            10L,
            1L,
            "デモPJ",
            1L,
            "Feature",
            2L,
            "進行中",
            false,
            2L,
            "通常",
            null,
            null,
            null,
            "日付項目テスト",
            "本文",
            1L,
            "ユーザー1",
            null,
            null,
            null,
            null,
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 20),
            LocalDate.of(2026, 12, 2),
            LocalDate.of(2026, 12, 15),
            null,
            (short) 50,
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            0,
            false);

    when(apiClient.listProjects("ad-jwt-token"))
        .thenReturn(
            List.of(new ProjectDto(1L, null, "demo", "デモPJ", "", "ACTIVE", true, null, null)));
    when(apiClient.getMasters("ad-jwt-token"))
        .thenReturn(new MasterResponse(List.of(), List.of(), List.of(), List.of()));
    when(apiClient.listUsers("ad-jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("ad-jwt-token")).thenReturn(List.of());
    when(apiClient.searchIssues(
            eq("ad-jwt-token"),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            eq(Boolean.TRUE),
            anyInt(),
            anyInt()))
        .thenReturn(new PageDto<>(List.of(sampleIssue), 0, 20, 1L, 1));
    when(apiClient.getIssue("ad-jwt-token", 10L)).thenReturn(sampleIssue);
    when(apiClient.listJournals("ad-jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listRelations("ad-jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listWatchers("ad-jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.createIssue(eq("ad-jwt-token"), any())).thenReturn(sampleIssue);
    when(apiClient.updateIssue(eq("ad-jwt-token"), eq(10L), any())).thenReturn(sampleIssue);
    when(apiClient.bulkEditIssues(eq("ad-jwt-token"), any()))
        .thenReturn(new IssueBulkEditResponseDto(1, List.of(sampleIssue)));

    // 1. 一覧画面: 開始予定日・期日・開始日・完了日の列ヘッダーと値が表示される
    mockMvc
        .perform(get("/issues").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("<th>開始予定日</th>")))
        .andExpect(content().string(containsString("<th>期日</th>")))
        .andExpect(content().string(containsString("<th>開始日</th>")))
        .andExpect(content().string(containsString("<th>完了日</th>")))
        .andExpect(content().string(containsString("2026-12-01")))
        .andExpect(content().string(containsString("2026-12-02")))
        .andExpect(content().string(containsString("2026-12-15")));

    // 2. 詳細画面: 「開始予定日 / 期日」「開始日 / 完了日」が表示される
    mockMvc
        .perform(get("/issues/10").session(session))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("開始予定日 / 期日")))
        .andExpect(content().string(containsString("開始日 / 完了日")));

    // 3. 単体作成・更新: actualStartDate / actualEndDate が IssueRequest へバインドされる
    mockMvc
        .perform(
            post("/issues")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("trackerId", "1")
                .param("statusId", "2")
                .param("priorityId", "2")
                .param("subject", "作成テスト")
                .param("startDate", "2026-12-01")
                .param("dueDate", "2026-12-20")
                .param("actualStartDate", "2026-12-02")
                .param("actualEndDate", "2026-12-15"))
        .andExpect(status().is3xxRedirection());

    ArgumentCaptor<IssueRequest> createCaptor = ArgumentCaptor.forClass(IssueRequest.class);
    verify(apiClient).createIssue(eq("ad-jwt-token"), createCaptor.capture());
    assertThat(createCaptor.getValue().actualStartDate()).isEqualTo(LocalDate.of(2026, 12, 2));
    assertThat(createCaptor.getValue().actualEndDate()).isEqualTo(LocalDate.of(2026, 12, 15));

    mockMvc
        .perform(
            post("/issues/10")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("trackerId", "1")
                .param("statusId", "2")
                .param("priorityId", "2")
                .param("subject", "更新テスト")
                .param("actualStartDate", "2026-12-03")
                .param("actualEndDate", "2026-12-16"))
        .andExpect(status().is3xxRedirection());

    ArgumentCaptor<IssueRequest> updateCaptor = ArgumentCaptor.forClass(IssueRequest.class);
    verify(apiClient).updateIssue(eq("ad-jwt-token"), eq(10L), updateCaptor.capture());
    assertThat(updateCaptor.getValue().actualStartDate()).isEqualTo(LocalDate.of(2026, 12, 3));
    assertThat(updateCaptor.getValue().actualEndDate()).isEqualTo(LocalDate.of(2026, 12, 16));

    // 4. 一括編集: actualStartDate / clearActualEndDate が IssueBulkEditRequest へバインドされる
    mockMvc
        .perform(
            post("/issues/bulk-edit")
                .with(csrf())
                .session(session)
                .param("issueIds", "10")
                .param("actualStartDate", "2026-12-04")
                .param("clearActualEndDate", "true"))
        .andExpect(status().is3xxRedirection());

    ArgumentCaptor<IssueBulkEditRequest> bulkCaptor =
        ArgumentCaptor.forClass(IssueBulkEditRequest.class);
    verify(apiClient).bulkEditIssues(eq("ad-jwt-token"), bulkCaptor.capture());
    assertThat(bulkCaptor.getValue().actualStartDate()).isEqualTo(LocalDate.of(2026, 12, 4));
    assertThat(bulkCaptor.getValue().clearActualStartDate()).isFalse();
    assertThat(bulkCaptor.getValue().actualEndDate()).isNull();
    assertThat(bulkCaptor.getValue().clearActualEndDate()).isTrue();
  }

  @Test
  void githubRepositoryScreenSaveTestDeleteAndIssueCommitsDisplay() throws Exception {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "gh-jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L, "admin", "admin@example.com", "管理者", "ja", true, true, OffsetDateTime.now()));

    ProjectDto project = new ProjectDto(1L, null, "demo", "デモPJ", "説明", "ACTIVE", true, null, null);
    ProjectRepositoryDto repoDto =
        new ProjectRepositoryDto(
            1L,
            1L,
            "octocat",
            "hello-world",
            "main",
            true,
            true,
            "/webhooks/github/token-abc",
            OffsetDateTime.now(),
            "SUCCESS",
            "1件のコミットを取り込みました",
            OffsetDateTime.now(),
            OffsetDateTime.now());
    RepositoryCommitDto commitDto =
        new RepositoryCommitDto(
            100L,
            "a1b2c3d4e5f6",
            "a1b2c3d",
            "fixes #10 不具合修正",
            "Taro",
            "taro@example.com",
            OffsetDateTime.now(),
            "https://github.com/octocat/hello-world/commit/a1b2c3d4e5f6",
            List.of(new LinkedIssueSummaryDto(10L, "不具合")));

    when(apiClient.getProject("gh-jwt-token", 1L)).thenReturn(project);
    when(apiClient.getMasters("gh-jwt-token"))
        .thenReturn(new MasterResponse(List.of(), List.of(), List.of(), List.of()));
    when(apiClient.listVersions("gh-jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listProjectMembers("gh-jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listUsers("gh-jwt-token")).thenReturn(List.of());
    when(apiClient.getProjectRepository("gh-jwt-token", 1L)).thenReturn(repoDto);
    when(apiClient.listProjectCommits("gh-jwt-token", 1L, 0, 20))
        .thenReturn(new PageDto<>(List.of(commitDto), 0, 20, 1L, 1));
    when(apiClient.upsertProjectRepository(eq("gh-jwt-token"), eq(1L), any())).thenReturn(repoDto);
    when(apiClient.testProjectRepository("gh-jwt-token", 1L))
        .thenReturn(new RepositoryConnectionTestDto(true, "接続に成功しました。"));
    IssueDto sampleIssue =
        new IssueDto(
            10L,
            1L,
            "デモPJ",
            1L,
            "Feature",
            2L,
            "進行中",
            false,
            2L,
            "通常",
            null,
            null,
            null,
            "不具合修正チケット",
            "説明",
            1L,
            "管理者",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            (short) 50,
            OffsetDateTime.now(),
            OffsetDateTime.now(),
            0,
            false);
    when(apiClient.getIssue("gh-jwt-token", 10L)).thenReturn(sampleIssue);
    when(apiClient.listJournals("gh-jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listRelations("gh-jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listWatchers("gh-jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listIssueCommits("gh-jwt-token", 10L)).thenReturn(List.of(commitDto));

    // 0. プロジェクト詳細画面に「リポジトリ」リンクが表示される
    mockMvc
        .perform(get("/projects/1").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("projects/detail"))
        .andExpect(content().string(containsString("/projects/1/repository")))
        .andExpect(content().string(containsString("リポジトリ")));

    // 1. 専用画面表示: Webhook URL・コミット一覧・紐付きチケットリンクが表示される
    mockMvc
        .perform(get("/projects/1/repository").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("projects/repository"))
        .andExpect(content().string(containsString("octocat/hello-world")))
        .andExpect(content().string(containsString("/webhooks/github/token-abc")))
        .andExpect(content().string(containsString("a1b2c3d")))
        .andExpect(content().string(containsString("fixes #10 不具合修正")));

    // 2. チケット詳細画面に「関連コミット」カードとコミット情報が表示される
    mockMvc
        .perform(get("/issues/10").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/detail"))
        .andExpect(content().string(containsString("関連コミット")))
        .andExpect(content().string(containsString("a1b2c3d")))
        .andExpect(content().string(containsString("fixes #10 不具合修正")));

    // 2. 設定保存 POST
    mockMvc
        .perform(
            post("/projects/1/repository")
                .with(csrf())
                .session(session)
                .param("owner", "octocat")
                .param("repoName", "hello-world")
                .param("targetBranch", "main")
                .param("webhookSecret", "secret-123456"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/projects/1/repository"))
        .andExpect(flash().attributeExists("successMessage"));
    verify(apiClient)
        .upsertProjectRepository(eq("gh-jwt-token"), eq(1L), any(ProjectRepositoryRequest.class));

    // 3. 接続テスト POST
    mockMvc
        .perform(post("/projects/1/repository/test").with(csrf()).session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attribute("successMessage", "接続に成功しました。"));

    // 4. 連携解除 POST
    mockMvc
        .perform(post("/projects/1/repository/delete").with(csrf()).session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attributeExists("successMessage"));
    verify(apiClient).deleteProjectRepository("gh-jwt-token", 1L);
  }
}
