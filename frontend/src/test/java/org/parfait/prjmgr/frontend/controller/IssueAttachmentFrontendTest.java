package org.parfait.prjmgr.frontend.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.config.FrontendSecurityConfig;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueAttachmentDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.service.IssueCsvCodec;
import org.parfait.prjmgr.frontend.service.MarkdownRenderer;
import org.parfait.prjmgr.frontend.web.FrontendExceptionHandler;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** チケット詳細画面の添付ファイル機能に関する {@link IssueController} のテスト。 */
@WebMvcTest({IssueController.class, IssueAttachmentController.class})
@Import({
  SessionAuthHelper.class,
  FrontendSecurityConfig.class,
  FrontendExceptionHandler.class,
  MarkdownRenderer.class,
  IssueCsvCodec.class
})
class IssueAttachmentFrontendTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private BackendApiClient apiClient;

  @Test
  void rendersAttachmentsWithImagePreviewAndSupportsUploadDownloadPreviewDelete() throws Exception {
    OffsetDateTime now = OffsetDateTime.now();
    IssueDto issue =
        new IssueDto(
            10L,
            1L,
            "サンプルPJ",
            1L,
            "Feature",
            1L,
            "進行中",
            false,
            1L,
            "通常",
            null,
            null,
            null,
            "添付テストチケット",
            "説明",
            1L,
            "山田 太郎",
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            (short) 0,
            now,
            now,
            0);
    IssueAttachmentDto imgAtt =
        new IssueAttachmentDto(
            100L, 10L, "screen.png", "image/png", 2048L, "画面キャプチャ", true, 1L, "山田 太郎", now);
    IssueAttachmentDto pdfAtt =
        new IssueAttachmentDto(
            101L, 10L, "spec.pdf", "application/pdf", 5120L, null, false, 1L, "山田 太郎", now);

    when(apiClient.getIssue("jwt-token", 10L)).thenReturn(issue);
    when(apiClient.listJournals("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listRelations("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listWatchers("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listIssueAttachments("jwt-token", 10L)).thenReturn(List.of(imgAtt, pdfAtt));
    when(apiClient.listIssueCommits("jwt-token", 10L)).thenReturn(List.of());
    when(apiClient.listUsers("jwt-token")).thenReturn(List.of());

    mockMvc
        .perform(get("/issues/10").session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("添付ファイル")))
        .andExpect(content().string(containsString("2 / 20 件")))
        .andExpect(content().string(containsString("/issues/10/attachments/100/preview")))
        .andExpect(content().string(containsString("screen.png")))
        .andExpect(content().string(containsString("spec.pdf")));

    // アップロード
    MockMultipartFile file =
        new MockMultipartFile(
            "file", "note.txt", "text/plain", "abc".getBytes(StandardCharsets.UTF_8));
    mockMvc
        .perform(
            multipart("/issues/10/attachments")
                .file(file)
                .param("description", "メモ")
                .with(csrf())
                .session(authenticatedSession()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/10"))
        .andExpect(flash().attributeExists("successMessage"));
    verify(apiClient).uploadIssueAttachment(eq("jwt-token"), eq(10L), any(), eq("メモ"));

    // プレビュー中継
    byte[] imgBytes = new byte[] {1, 2, 3};
    when(apiClient.downloadIssueAttachment("jwt-token", 10L, 100L, true))
        .thenReturn(
            ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"screen.png\"")
                .body(imgBytes));
    mockMvc
        .perform(get("/issues/10/attachments/100/preview").session(authenticatedSession()))
        .andExpect(status().isOk())
        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
        .andExpect(content().bytes(imgBytes));

    // 削除
    mockMvc
        .perform(
            post("/issues/10/attachments/100/delete").with(csrf()).session(authenticatedSession()))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/issues/10"))
        .andExpect(flash().attributeExists("successMessage"));
    verify(apiClient).deleteIssueAttachment("jwt-token", 10L, 100L);
  }

  private MockHttpSession authenticatedSession() {
    MockHttpSession session = new MockHttpSession();
    session.setAttribute(SessionAuthHelper.SESSION_TOKEN_KEY, "jwt-token");
    session.setAttribute(
        SessionAuthHelper.SESSION_USER_KEY,
        new UserDto(
            1L, "taro", "taro@example.com", "山田 太郎", "ja", false, true, OffsetDateTime.now()));
    return session;
  }
}
