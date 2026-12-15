package org.parfait.prjmgr.frontend.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.BulkIssueCreateResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueTemplateItemDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.MasterResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PriorityDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ProjectDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.TrackerDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** チケットテンプレート改善（一括プレビュー・単発適用・複製・並び替え）の画面テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueTemplateUxControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void bulkCreatePostBindsOverridesVariablesAndParentChildFlag() throws Exception {
    MockHttpSession session = authenticatedSession(false);
    session.setAttribute(
        IssueController.BULK_SUBMISSION_TOKENS_SESSION_KEY,
        new LinkedHashSet<>(Set.of("tok-ux-1")));
    when(apiClient.bulkCreateIssues(eq("jwt-token"), eq(10L), any()))
        .thenReturn(new BulkIssueCreateResponseDto(1, List.of()));

    mockMvc
        .perform(
            post("/issues/bulk-new")
                .session(session)
                .with(csrf())
                .param("projectId", "1")
                .param("templateId", "10")
                .param("submissionToken", "tok-ux-1")
                .param("createParentChildSet", "true")
                .param("varName", "機能名")
                .param("varValue", "検索")
                .param("itemTemplateItemId", "101", "102")
                .param("itemIncludedId", "101")
                .param("itemSubject", "[検索] 親タスク", "[検索] 子タスク")
                .param("itemAssigneeId", "2", "")
                .param("itemEstimatedHours", "3.5", "1.0"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/bulk-new?projectId=1&templateId=10"))
        .andExpect(flash().attributeExists("successMessage"));

    ArgumentCaptor<BulkIssueCreateRequest> captor =
        ArgumentCaptor.forClass(BulkIssueCreateRequest.class);
    verify(apiClient).bulkCreateIssues(eq("jwt-token"), eq(10L), captor.capture());

    BulkIssueCreateRequest sent = captor.getValue();
    assertThat(sent.createParentChildSet()).isTrue();
    assertThat(sent.variables()).containsEntry("機能名", "検索");
    assertThat(sent.items()).hasSize(2);
    assertThat(sent.items().get(0).templateItemId()).isEqualTo(101L);
    assertThat(sent.items().get(0).included()).isTrue();
    assertThat(sent.items().get(0).subject()).isEqualTo("[検索] 親タスク");
    assertThat(sent.items().get(0).assigneeId()).isEqualTo(2L);
    assertThat(sent.items().get(0).estimatedHours()).isEqualByComparingTo("3.5");
    assertThat(sent.items().get(1).templateItemId()).isEqualTo(102L);
    assertThat(sent.items().get(1).included()).isFalse();
    assertThat(sent.items().get(1).assigneeId()).isNull();
  }

  @Test
  void newIssueFormExposesTemplatesSelector() throws Exception {
    MockHttpSession session = authenticatedSession(false);
    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "prj-1",
            "Project One",
            "desc",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(project));
    when(apiClient.getMasters("jwt-token")).thenReturn(sampleMasters());
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());
    when(apiClient.listVersions("jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listIssueTemplates("jwt-token", 1L, true))
        .thenReturn(List.of(sampleTemplate(10L, 1L, "Project One", "バグ報告")));

    mockMvc
        .perform(get("/issues/new").param("projectId", "1").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/form"))
        .andExpect(model().attributeExists("templates"))
        .andExpect(content().string(containsString("テンプレートから入力")))
        .andExpect(content().string(containsString("バグ報告")))
        .andExpect(content().string(containsString("document.createElement('textarea')")))
        .andExpect(content().string(containsString("#singleTemplateVarsInputs [data-var-name]")));
  }

  @Test
  void bulkNewFormSupportsMultilineDescriptionVariablesAndPreservesNewlinesOnSubmit()
      throws Exception {
    MockHttpSession session = authenticatedSession(false);
    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "prj-1",
            "Project One",
            "desc",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(project));
    when(apiClient.listIssueTemplates("jwt-token", 1L, true))
        .thenReturn(List.of(sampleTemplate(10L, 1L, "Project One", "調査テンプレート")));
    when(apiClient.listVersions("jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());

    var bulkFormRes =
        mockMvc
            .perform(get("/issues/bulk-new").param("projectId", "1").session(session))
            .andExpect(status().isOk())
            .andExpect(view().name("issues/bulk-form"))
            .andExpect(content().string(containsString("document.createElement('textarea')")))
            .andExpect(
                content().string(containsString("#template-variables-inputs [name=\"varValue\"]")))
            .andExpect(content().string(containsString("name=\"submissionToken\"")))
            .andExpect(content().string(containsString("initBulkSubmitGuard")))
            .andExpect(content().string(containsString("id=\"bulk-create-submit-btn\"")))
            .andReturn();
    String submissionToken =
        (String) bulkFormRes.getModelAndView().getModel().get("submissionToken");

    when(apiClient.bulkCreateIssues(eq("jwt-token"), eq(10L), any(BulkIssueCreateRequest.class)))
        .thenReturn(new BulkIssueCreateResponseDto(1, List.of()));

    String multilineValue = "1行目の手順\n2行目の手順\n3行目の確認";
    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "10")
                .param("submissionToken", submissionToken)
                .param("varName", "詳細手順")
                .param("varValue", multilineValue))
        .andExpect(status().is3xxRedirection());

    ArgumentCaptor<BulkIssueCreateRequest> captor =
        ArgumentCaptor.forClass(BulkIssueCreateRequest.class);
    verify(apiClient).bulkCreateIssues(eq("jwt-token"), eq(10L), captor.capture());
    assertThat(captor.getValue().variables()).containsEntry("詳細手順", multilineValue);
  }

  @Test
  void bulkCreateBlocksDuplicateSubmissionAndInvalidTokenWhileAllowingMultipleTabs()
      throws Exception {
    MockHttpSession session = authenticatedSession(false);
    ProjectDto project =
        new ProjectDto(
            1L,
            null,
            "prj-1",
            "Project One",
            "desc",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(project));
    when(apiClient.listIssueTemplates("jwt-token", 1L, true))
        .thenReturn(List.of(sampleTemplate(10L, 1L, "Project One", "重複防止テスト")));
    when(apiClient.listVersions("jwt-token", 1L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());
    when(apiClient.bulkCreateIssues(eq("jwt-token"), eq(10L), any(BulkIssueCreateRequest.class)))
        .thenReturn(new BulkIssueCreateResponseDto(2, List.of()));

    // 2 タブ同時にフォームを開いたケースを想定して 2 つのトークンを発行
    var tab1 =
        mockMvc
            .perform(get("/issues/bulk-new").param("projectId", "1").session(session))
            .andExpect(status().isOk())
            .andReturn();
    var tab2 =
        mockMvc
            .perform(get("/issues/bulk-new").param("projectId", "1").session(session))
            .andExpect(status().isOk())
            .andReturn();
    String token1 = (String) tab1.getModelAndView().getModel().get("submissionToken");
    String token2 = (String) tab2.getModelAndView().getModel().get("submissionToken");
    assertThat(token1).isNotBlank().isNotEqualTo(token2);

    // 1 回目の送信は成功しバックエンドが 1 回だけ呼ばれる
    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "10")
                .param("submissionToken", token1))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attributeExists("successMessage"));

    // 同一トークンによる 2 回目の送信（二重送信）はバックエンドを呼ばずにブロックされる
    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "10")
                .param("submissionToken", token1))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attributeExists("errorMessage"));

    // トークン未指定・不正トークンもバックエンドを呼ばずにブロックされる
    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "10"))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attributeExists("errorMessage"));

    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "10")
                .param("submissionToken", "invalid-token"))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attributeExists("errorMessage"));

    verify(apiClient, times(1))
        .bulkCreateIssues(eq("jwt-token"), eq(10L), any(BulkIssueCreateRequest.class));

    // 別タブのトークン token2 は引き続き 1 回だけ有効に消費できる
    mockMvc
        .perform(
            post("/issues/bulk-new")
                .with(csrf())
                .session(session)
                .param("projectId", "1")
                .param("templateId", "10")
                .param("submissionToken", token2))
        .andExpect(status().is3xxRedirection())
        .andExpect(flash().attributeExists("successMessage"));

    verify(apiClient, times(2))
        .bulkCreateIssues(eq("jwt-token"), eq(10L), any(BulkIssueCreateRequest.class));
  }

  @Test
  void copyTemplatePrefillsNewFormAndFallsBackProjectForNonAdmin() throws Exception {
    MockHttpSession session = authenticatedSession(false);
    ProjectDto project =
        new ProjectDto(
            5L,
            null,
            "prj-5",
            "Project Five",
            "desc",
            "ACTIVE",
            true,
            OffsetDateTime.now(),
            OffsetDateTime.now());
    IssueTemplateDto globalTemplate = sampleTemplate(20L, null, null, "共通定型");

    when(apiClient.getIssueTemplate("jwt-token", 20L)).thenReturn(globalTemplate);
    when(apiClient.getMasters("jwt-token")).thenReturn(sampleMasters());
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(project));

    mockMvc
        .perform(get("/issue-templates/new").param("copyFrom", "20").session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issue-templates/form"))
        .andExpect(model().attribute("selectedProjectId", 5L))
        .andExpect(content().string(containsString("共通定型 (コピー)")))
        .andExpect(content().string(containsString("moveTemplateRow")))
        .andExpect(content().string(containsString("<textarea")))
        .andExpect(content().string(not(containsString("全プロジェクト共通（システム管理者のみ）"))));
  }

  private MockHttpSession authenticatedSession(boolean admin) {
    MockHttpSession session = new MockHttpSession();
    UserDto user =
        new UserDto(
            2L, "alice", "alice@example.com", "Alice", "ja", admin, true, OffsetDateTime.now());
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(SessionAuthHelper.SESSION_USER_KEY, user);
    return session;
  }

  private MasterResponse sampleMasters() {
    return new MasterResponse(
        List.of(new TrackerDto(1L, "Feature", "desc", 1)),
        List.of(new IssueStatusDto(1L, "New", false, 1)),
        List.of(new PriorityDto(1L, "Normal", true, 1)),
        List.of());
  }

  private IssueTemplateDto sampleTemplate(
      Long id, Long projectId, String projectName, String name) {
    IssueTemplateItemDto item =
        new IssueTemplateItemDto(
            101L,
            1,
            1L,
            "Feature",
            1L,
            "New",
            1L,
            "Normal",
            "{{機能名}} 調査",
            "手順1\n手順2",
            new BigDecimal("1.5"));
    return new IssueTemplateDto(
        id,
        projectId,
        projectName,
        name,
        "説明",
        true,
        2L,
        "Alice",
        List.of(item),
        OffsetDateTime.now(),
        OffsetDateTime.now());
  }
}
