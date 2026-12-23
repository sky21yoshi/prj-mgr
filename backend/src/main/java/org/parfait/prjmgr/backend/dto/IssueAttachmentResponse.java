package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import java.util.Set;
import org.parfait.prjmgr.backend.entity.IssueAttachment;

/** チケット添付ファイルのメタデータレスポンス DTO（バイナリ本体は含まない）。 */
public record IssueAttachmentResponse(
    Long id,
    Long issueId,
    String fileName,
    String contentType,
    long fileSize,
    String description,
    boolean imagePreviewable,
    Long uploaderId,
    String uploaderName,
    OffsetDateTime createdAt) {

  /** インライン画像プレビューを許可する MIME タイプ集合（SVG 等は XSS 防止のため除外）。 */
  public static final Set<String> PREVIEWABLE_IMAGE_TYPES =
      Set.of("image/png", "image/jpeg", "image/gif", "image/webp");

  /**
   * JPQL コンストラクタ式向けのプロジェクション用コンストラクタ。
   *
   * @param id 添付ファイル ID
   * @param issueId チケット ID
   * @param fileName ファイル名
   * @param contentType MIME タイプ
   * @param fileSize ファイルサイズ
   * @param description 説明
   * @param uploaderId アップロード者 ID
   * @param uploaderName アップロード者表示名
   * @param createdAt 登録日時
   */
  public IssueAttachmentResponse(
      Long id,
      Long issueId,
      String fileName,
      String contentType,
      long fileSize,
      String description,
      Long uploaderId,
      String uploaderName,
      OffsetDateTime createdAt) {
    this(
        id,
        issueId,
        fileName,
        contentType,
        fileSize,
        description,
        isPreviewableImage(contentType),
        uploaderId,
        uploaderName,
        createdAt);
  }

  /**
   * {@link IssueAttachment} エンティティからレスポンス DTO を生成します。
   *
   * @param attachment 添付ファイルエンティティ
   * @return 添付ファイルメタデータ DTO
   */
  public static IssueAttachmentResponse from(IssueAttachment attachment) {
    return new IssueAttachmentResponse(
        attachment.getId(),
        attachment.getIssue().getId(),
        attachment.getFileName(),
        attachment.getContentType(),
        attachment.getFileSize(),
        attachment.getDescription(),
        isPreviewableImage(attachment.getContentType()),
        attachment.getUploader().getId(),
        attachment.getUploader().getDisplayName(),
        attachment.getCreatedAt());
  }

  /**
   * 指定された MIME タイプが安全なインライン画像プレビュー対象かを判定します。
   *
   * @param contentType MIME タイプ
   * @return プレビュー可能な画像形式であれば {@code true}
   */
  public static boolean isPreviewableImage(String contentType) {
    return contentType != null && PREVIEWABLE_IMAGE_TYPES.contains(contentType.toLowerCase());
  }
}
