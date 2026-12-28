package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** チケット添付ファイルのアップロード・ダウンロード・プレビュー・削除を担当するコントローラ。 */
@Controller
@RequestMapping("/issues")
public class IssueAttachmentController {

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public IssueAttachmentController(
      BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * チケット詳細画面から添付ファイルをアップロードします。
   *
   * @param id チケット ID
   * @param file アップロードファイル
   * @param description 任意の説明文
   * @param session HTTP セッション
   * @param redirectAttributes フラッシュ属性
   * @return チケット詳細画面へのリダイレクト
   */
  @PostMapping("/{id}/attachments")
  public String uploadAttachment(
      @PathVariable Long id,
      @RequestParam("file") MultipartFile file,
      @RequestParam(required = false) String description,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.uploadIssueAttachment(token, id, file, description);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("attachment.msg.uploaded"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  /**
   * 添付ファイルをダウンロード用バイナリとして中継返却します。
   *
   * @param id チケット ID
   * @param attachmentId 添付ファイル ID
   * @param session HTTP セッション
   * @return バイナリレスポンス
   */
  @GetMapping("/{id}/attachments/{attachmentId}/download")
  public ResponseEntity<byte[]> downloadAttachment(
      @PathVariable Long id, @PathVariable Long attachmentId, HttpSession session) {
    String token = sessionAuthHelper.requireToken(session);
    return relayAttachmentResponse(
        apiClient.downloadIssueAttachment(token, id, attachmentId, false));
  }

  /**
   * 添付画像をインラインプレビュー用バイナリとして中継返却します。
   *
   * @param id チケット ID
   * @param attachmentId 添付ファイル ID
   * @param session HTTP セッション
   * @return バイナリレスポンス
   */
  @GetMapping("/{id}/attachments/{attachmentId}/preview")
  public ResponseEntity<byte[]> previewAttachment(
      @PathVariable Long id, @PathVariable Long attachmentId, HttpSession session) {
    String token = sessionAuthHelper.requireToken(session);
    return relayAttachmentResponse(
        apiClient.downloadIssueAttachment(token, id, attachmentId, true));
  }

  /**
   * 添付ファイルを削除します。
   *
   * @param id チケット ID
   * @param attachmentId 添付ファイル ID
   * @param session HTTP セッション
   * @param redirectAttributes フラッシュ属性
   * @return チケット詳細画面へのリダイレクト
   */
  @PostMapping("/{id}/attachments/{attachmentId}/delete")
  public String deleteAttachment(
      @PathVariable Long id,
      @PathVariable Long attachmentId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.deleteIssueAttachment(token, id, attachmentId);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("attachment.msg.deleted"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/issues/" + id;
  }

  private ResponseEntity<byte[]> relayAttachmentResponse(ResponseEntity<byte[]> upstream) {
    ResponseEntity.BodyBuilder builder =
        ResponseEntity.status(upstream.getStatusCode()).header("X-Content-Type-Options", "nosniff");
    MediaType contentType = upstream.getHeaders().getContentType();
    if (contentType != null) {
      builder.contentType(contentType);
    }
    String disposition = upstream.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION);
    if (disposition != null) {
      builder.header(HttpHeaders.CONTENT_DISPOSITION, disposition);
    }
    return builder.body(upstream.getBody());
  }
}
