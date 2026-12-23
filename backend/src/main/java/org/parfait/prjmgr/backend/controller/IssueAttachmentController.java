package org.parfait.prjmgr.backend.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.parfait.prjmgr.backend.dto.IssueAttachmentResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.IssueAttachmentService;
import org.parfait.prjmgr.backend.service.IssueAttachmentService.AttachmentDownload;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** チケット添付ファイル（一覧・アップロード・ダウンロード／プレビュー・削除）の REST API コントローラ。 */
@RestController
@RequestMapping("/api/issues/{issueId}/attachments")
public class IssueAttachmentController {

  private final IssueAttachmentService issueAttachmentService;

  public IssueAttachmentController(IssueAttachmentService issueAttachmentService) {
    this.issueAttachmentService = issueAttachmentService;
  }

  /**
   * 指定チケットの添付ファイルメタデータ一覧を取得します。
   *
   * @param issueId チケット ID
   * @param principal 認証済みユーザー情報
   * @return 添付ファイルメタデータ一覧
   */
  @GetMapping
  public ResponseEntity<List<IssueAttachmentResponse>> listAttachments(
      @PathVariable Long issueId, @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(issueAttachmentService.listAttachments(issueId, principal.getId()));
  }

  /**
   * 指定チケットへ添付ファイルをアップロードします。
   *
   * @param issueId チケット ID
   * @param file アップロードファイル
   * @param description 任意の説明文
   * @param principal 認証済みユーザー情報
   * @return 登録された添付ファイルメタデータ（201 Created）
   */
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<IssueAttachmentResponse> uploadAttachment(
      @PathVariable Long issueId,
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "description", required = false) String description,
      @AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(
            issueAttachmentService.uploadAttachment(issueId, file, description, principal.getId()));
  }

  /**
   * 添付ファイルの本体をダウンロードまたはインラインプレビュー用に返却します。
   *
   * @param issueId チケット ID
   * @param attachmentId 添付ファイル ID
   * @param inline 画像プレビュー時に {@code inline} 表示を要求するか
   * @param principal 認証済みユーザー情報
   * @return バイナリレスポンス
   */
  @GetMapping("/{attachmentId}/download")
  public ResponseEntity<byte[]> downloadAttachment(
      @PathVariable Long issueId,
      @PathVariable Long attachmentId,
      @RequestParam(defaultValue = "false") boolean inline,
      @AuthenticationPrincipal UserPrincipal principal) {
    AttachmentDownload dl =
        issueAttachmentService.downloadAttachment(issueId, attachmentId, principal.getId());
    boolean useInline = inline && dl.imagePreviewable();
    ContentDisposition disposition =
        (useInline ? ContentDisposition.inline() : ContentDisposition.attachment())
            .filename(dl.fileName(), StandardCharsets.UTF_8)
            .build();
    return ResponseEntity.ok()
        .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
        .header("X-Content-Type-Options", "nosniff")
        .contentType(MediaType.parseMediaType(dl.contentType()))
        .contentLength(dl.fileSize())
        .body(dl.content());
  }

  /**
   * 添付ファイルを削除します。
   *
   * @param issueId チケット ID
   * @param attachmentId 添付ファイル ID
   * @param principal 認証済みユーザー情報
   * @return 空のレスポンス（204 No Content）
   */
  @DeleteMapping("/{attachmentId}")
  public ResponseEntity<Void> deleteAttachment(
      @PathVariable Long issueId,
      @PathVariable Long attachmentId,
      @AuthenticationPrincipal UserPrincipal principal) {
    issueAttachmentService.deleteAttachment(issueId, attachmentId, principal.getId());
    return ResponseEntity.noContent().build();
  }
}
