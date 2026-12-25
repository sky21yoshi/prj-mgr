package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueBulkEditResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueCsvImportRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueCsvImportResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueExportRowDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueStatusDto;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** チケット一括編集・CSV エクスポート・CSV インポート画面の MockMvc テスト。 */
@SpringBootTest
@AutoConfigureMockMvc
class IssueBulkEditCsvControllerTest {

  @Autowired private MockMvc mockMvc;
  @MockitoBean private BackendApiClient apiClient;

  @BeforeEach
  void setUpMocks() {
    MasterResponse masters =
        new MasterResponse(
            List.of(new TrackerDto(1L, "Feature", "desc", 1)),
            List.of(
                new IssueStatusDto(1L, "新規", false, 1), new IssueStatusDto(2L, "進行中", false, 2)),
            List.of(new PriorityDto(1L, "通常", true, 1)),
            List.of());
    ProjectDto pj1 =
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
    when(apiClient.getMasters("jwt-token")).thenReturn(masters);
    when(apiClient.listProjects("jwt-token")).thenReturn(List.of(pj1));
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());
    when(apiClient.listGroups("jwt-token")).thenReturn(List.of());
    when(apiClient.listVersions("jwt-token", 1L)).thenReturn(List.of());
  }

  @Test
  void bulkEditFormRedirectsWhenNoIssuesSelectedAndDisablesVersionAcrossProjects()
      throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(get("/issues/bulk-edit").session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues"))
        .andExpect(flash().attributeExists("errorMessage"));

    when(apiClient.getIssuesByIds("jwt-token", List.of(10L, 20L)))
        .thenReturn(
            List.of(sampleIssue(10L, 1L, "PJ1", "題名10"), sampleIssue(20L, 2L, "PJ2", "題名20")));

    mockMvc
        .perform(get("/issues/bulk-edit").session(session).param("issueIds", "10", "20"))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/bulk-edit"))
        .andExpect(model().attribute("singleProject", false))
        .andExpect(content().string(containsString("複数プロジェクトのチケットが選択されているため")));

    verify(apiClient).getIssuesByIds("jwt-token", List.of(10L, 20L));
    verify(apiClient, never()).getIssue(eq("jwt-token"), any());
  }

  @Test
  void bulkEditPostUpdatesAndRedirectsOrRendersDetailsOnError() throws Exception {
    MockHttpSession session = authenticatedSession();
    when(apiClient.bulkEditIssues(eq("jwt-token"), any(IssueBulkEditRequest.class)))
        .thenReturn(new IssueBulkEditResponseDto(2, List.of()));

    mockMvc
        .perform(
            post("/issues/bulk-edit")
                .with(csrf())
                .session(session)
                .param("issueIds", "10", "11")
                .param("statusId", "2")
                .param("assigneeValue", "__CLEAR__"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues"))
        .andExpect(flash().attribute("successMessage", "2 件のチケットを一括更新しました。"));

    verify(apiClient).bulkEditIssues(eq("jwt-token"), any(IssueBulkEditRequest.class));
  }

  @Test
  void exportCsvReturnsBomCsvAttachmentAndGuardsEmptySelection() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(post("/issues/export").with(csrf()).session(session))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues"))
        .andExpect(flash().attributeExists("errorMessage"));

    IssueExportRowDto row =
        new IssueExportRowDto(
            10L,
            "demo",
            "デモPJ",
            "Feature",
            "新規",
            "通常",
            "テスト題名",
            "説明文",
            "admin",
            null,
            null,
            null,
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 10),
            new BigDecimal("2.0"),
            (short) 0,
            "admin",
            OffsetDateTime.now(),
            OffsetDateTime.now());
    when(apiClient.exportIssues("jwt-token", List.of(10L))).thenReturn(List.of(row));

    mockMvc
        .perform(post("/issues/export").with(csrf()).session(session).param("issueIds", "10"))
        .andExpect(status().isOk())
        .andExpect(header().string("Content-Disposition", containsString("attachment")))
        .andExpect(content().contentType("text/csv;charset=UTF-8"))
        .andExpect(content().string(containsString("プロジェクト,トラッカー,ステータス")))
        .andExpect(content().string(containsString("テスト題名")));
  }

  @Test
  void importTemplateAndUploadSupportSuccessAndErrorDetails() throws Exception {
    MockHttpSession session = authenticatedSession();

    mockMvc
        .perform(get("/issues/import/template").session(session))
        .andExpect(status().isOk())
        .andExpect(
            header().string("Content-Disposition", containsString("issues-import-template.csv")))
        .andExpect(content().string(containsString("demo")));

    // 正常アップロード
    String csvContent = "プロジェクト,トラッカー,題名\ndemo,Feature,CSVからの起票\n";
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "issues.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8));
    when(apiClient.importIssuesCsv(eq("jwt-token"), any(IssueCsvImportRequest.class)))
        .thenReturn(
            new IssueCsvImportResponseDto(
                1, 1, 0, List.of(sampleIssue(101L, 1L, "デモPJ", "CSVからの起票"))));

    mockMvc
        .perform(
            multipart("/issues/import")
                .file(file)
                .param("mode", "CREATE_ONLY")
                .with(csrf())
                .session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/import"))
        .andExpect(model().attributeExists("importResult"))
        .andExpect(content().string(containsString("CSVからの起票")));

    // 非 CSV ファイル拒否
    MockMultipartFile invalidFile =
        new MockMultipartFile(
            "file", "notes.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8));
    mockMvc
        .perform(multipart("/issues/import").file(invalidFile).with(csrf()).session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/import"))
        .andExpect(model().attribute("errorMessage", "CSV形式（.csv）のファイルをアップロードしてください。"));

    // バックエンド検証エラー詳細表示
    when(apiClient.importIssuesCsv(eq("jwt-token"), any(IssueCsvImportRequest.class)))
        .thenThrow(
            new BackendApiException(400, "CSVインポートの内容に誤りがあります", List.of("行2 [プロジェクト]: 見つかりません")));

    mockMvc
        .perform(multipart("/issues/import").file(file).with(csrf()).session(session))
        .andExpect(status().isOk())
        .andExpect(view().name("issues/import"))
        .andExpect(content().string(containsString("行2 [プロジェクト]: 見つかりません")));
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

  private IssueDto sampleIssue(Long id, Long projectId, String projectName, String subject) {
    return new IssueDto(
        id,
        projectId,
        projectName,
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
        subject,
        "desc",
        1L,
        "管理者",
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
  }
}
