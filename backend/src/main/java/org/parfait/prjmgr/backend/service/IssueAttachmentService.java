package org.parfait.prjmgr.backend.service;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.parfait.prjmgr.backend.dto.IssueAttachmentResponse;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.entity.IssueAttachment;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.IssueAttachmentRepository;
import org.parfait.prjmgr.backend.repository.IssueJournalRepository;
import org.parfait.prjmgr.backend.repository.IssueRepository;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** チケット添付ファイルのアップロード・一覧取得・ダウンロード・削除を管理するサービス。 */
@Service
public class IssueAttachmentService {

  private static final Logger log = LoggerFactory.getLogger(IssueAttachmentService.class);

  /** 1 ファイルあたりの最大サイズ（10MB）。 */
  public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;

  /** 1 チケットあたりの最大添付ファイル件数。 */
  public static final int MAX_ATTACHMENTS_PER_ISSUE = 20;

  /** 説明文の最大文字数。 */
  public static final int MAX_DESCRIPTION_LENGTH = 500;

  /** 許可する拡張子と正規化 MIME タイプの対応マップ（HTML/SVG/実行形式等は除外）。 */
  private static final Map<String, String> ALLOWED_EXTENSIONS =
      Map.ofEntries(
          Map.entry("png", "image/png"),
          Map.entry("jpg", "image/jpeg"),
          Map.entry("jpeg", "image/jpeg"),
          Map.entry("gif", "image/gif"),
          Map.entry("webp", "image/webp"),
          Map.entry("pdf", "application/pdf"),
          Map.entry("txt", "text/plain"),
          Map.entry("md", "text/markdown"),
          Map.entry("csv", "text/csv"),
          Map.entry("json", "application/json"),
          Map.entry("xml", "application/xml"),
          Map.entry("log", "text/plain"),
          Map.entry("doc", "application/msword"),
          Map.entry(
              "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
          Map.entry("xls", "application/vnd.ms-excel"),
          Map.entry("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
          Map.entry("ppt", "application/vnd.ms-powerpoint"),
          Map.entry(
              "pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
          Map.entry("zip", "application/zip"));

  private final IssueRepository issueRepository;
  private final IssueAttachmentRepository issueAttachmentRepository;
  private final IssueJournalRepository issueJournalRepository;
  private final UserRepository userRepository;
  private final AuthorizationService authorizationService;

  public IssueAttachmentService(
      IssueRepository issueRepository,
      IssueAttachmentRepository issueAttachmentRepository,
      IssueJournalRepository issueJournalRepository,
      UserRepository userRepository,
      AuthorizationService authorizationService) {
    this.issueRepository = issueRepository;
    this.issueAttachmentRepository = issueAttachmentRepository;
    this.issueJournalRepository = issueJournalRepository;
    this.userRepository = userRepository;
    this.authorizationService = authorizationService;
  }

  /** ダウンロード用データキャリア。 */
  public record AttachmentDownload(
      String fileName,
      String contentType,
      long fileSize,
      boolean imagePreviewable,
      byte[] content) {}

  /**
   * 指定チケットの添付ファイルメタデータ一覧を取得します。
   *
   * @param issueId チケット ID
   * @param userId 閲覧ユーザー ID
   * @return 添付ファイルメタデータ一覧
   */
  @Transactional(readOnly = true)
  public List<IssueAttachmentResponse> listAttachments(Long issueId, Long userId) {
    Issue issue = findIssue(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    return issueAttachmentRepository.findMetadataByIssueId(issueId);
  }

  /**
   * 指定チケットへファイルを添付し、変更履歴へ自動記録します。
   *
   * @param issueId チケット ID
   * @param file アップロードファイル
   * @param description 任意の説明文
   * @param operatorUserId 操作実行ユーザー ID
   * @return 登録された添付ファイルメタデータ
   */
  @Transactional
  public IssueAttachmentResponse uploadAttachment(
      Long issueId, MultipartFile file, String description, Long operatorUserId) {
    Issue issue = findIssue(issueId);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), operatorUserId, "ISSUE_EDIT");

    if (file == null || file.isEmpty() || file.getSize() <= 0) {
      throw new IllegalArgumentException(MessageResolver.msg("attachment.error.empty"));
    }
    if (file.getSize() > MAX_FILE_SIZE_BYTES) {
      throw new IllegalArgumentException(MessageResolver.msg("attachment.error.maxSize"));
    }
    long currentCount = issueAttachmentRepository.countByIssueId(issueId);
    if (currentCount >= MAX_ATTACHMENTS_PER_ISSUE) {
      throw new IllegalArgumentException(
          MessageResolver.msg("attachment.error.maxCount", MAX_ATTACHMENTS_PER_ISSUE));
    }

    String sanitizedName = sanitizeFileName(file.getOriginalFilename());
    String contentType = resolveAllowedContentType(sanitizedName);
    String normalizedDescription = normalizeDescription(description);

    byte[] bytes;
    try {
      bytes = file.getBytes();
    } catch (IOException ex) {
      throw new IllegalArgumentException(MessageResolver.msg("attachment.error.readFailed"), ex);
    }
    if (bytes.length == 0) {
      throw new IllegalArgumentException(MessageResolver.msg("attachment.error.emptySimple"));
    }
    if (bytes.length > MAX_FILE_SIZE_BYTES) {
      throw new IllegalArgumentException(MessageResolver.msg("attachment.error.maxSize"));
    }

    User uploader = findUser(operatorUserId);
    IssueAttachment attachment = new IssueAttachment();
    attachment.setIssue(issue);
    attachment.setUploader(uploader);
    attachment.setFileName(sanitizedName);
    attachment.setContentType(contentType);
    attachment.setFileSize(bytes.length);
    attachment.setDescription(normalizedDescription);
    attachment.setContent(bytes);
    IssueAttachment saved = issueAttachmentRepository.save(attachment);

    recordAttachmentJournal(
        issue, uploader, MessageResolver.msg("attachment.journal.added", sanitizedName));
    log.info(
        "添付ファイルを登録しました: issueId={}, attachmentId={}, fileName={}, size={}, operatorUserId={}",
        issueId,
        saved.getId(),
        sanitizedName,
        bytes.length,
        operatorUserId);
    return IssueAttachmentResponse.from(saved);
  }

  /**
   * 添付ファイルの本体データを取得します。
   *
   * @param issueId チケット ID
   * @param attachmentId 添付ファイル ID
   * @param userId 閲覧ユーザー ID
   * @return ダウンロード用データ
   */
  @Transactional(readOnly = true)
  public AttachmentDownload downloadAttachment(Long issueId, Long attachmentId, Long userId) {
    Issue issue = findIssue(issueId);
    authorizationService.requireProjectView(issue.getProject(), userId);
    IssueAttachment attachment =
        issueAttachmentRepository
            .findByIdAndIssueId(attachmentId, issueId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("attachment.error.notFound", attachmentId)));
    return new AttachmentDownload(
        attachment.getFileName(),
        attachment.getContentType(),
        attachment.getFileSize(),
        IssueAttachmentResponse.isPreviewableImage(attachment.getContentType()),
        attachment.getContent());
  }

  /**
   * 添付ファイルを削除し、変更履歴へ自動記録します。
   *
   * @param issueId チケット ID
   * @param attachmentId 添付ファイル ID
   * @param operatorUserId 操作実行ユーザー ID
   */
  @Transactional
  public void deleteAttachment(Long issueId, Long attachmentId, Long operatorUserId) {
    Issue issue = findIssue(issueId);
    authorizationService.requireProjectPermission(
        issue.getProject().getId(), operatorUserId, "ISSUE_EDIT");
    IssueAttachment attachment =
        issueAttachmentRepository
            .findByIdAndIssueId(attachmentId, issueId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("attachment.error.notFound", attachmentId)));
    String fileName = attachment.getFileName();
    issueAttachmentRepository.delete(attachment);

    User operator = findUser(operatorUserId);
    recordAttachmentJournal(
        issue, operator, MessageResolver.msg("attachment.journal.deleted", fileName));
    log.info(
        "添付ファイルを削除しました: issueId={}, attachmentId={}, fileName={}, operatorUserId={}",
        issueId,
        attachmentId,
        fileName,
        operatorUserId);
  }

  private void recordAttachmentJournal(Issue issue, User actor, String note) {
    IssueJournal journal = new IssueJournal();
    journal.setIssue(issue);
    journal.setUser(actor);
    journal.setNotes(note);
    issueJournalRepository.save(journal);
  }

  private Issue findIssue(Long issueId) {
    return issueRepository
        .findById(issueId)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(
                    MessageResolver.msg("issue.error.notFound", issueId)));
  }

  private User findUser(Long userId) {
    return userRepository
        .findById(userId)
        .orElseThrow(
            () ->
                new ResourceNotFoundException(
                    MessageResolver.msg("user.error.notFoundById", userId)));
  }

  /**
   * パストラバーサルや制御文字を除去してファイル名を無害化します。
   *
   * @param originalFilename 元ファイル名
   * @return 無害化済みファイル名
   */
  String sanitizeFileName(String originalFilename) {
    if (originalFilename == null || originalFilename.isBlank()) {
      throw new IllegalArgumentException(MessageResolver.msg("attachment.error.nameMissing"));
    }
    String normalized = originalFilename.replace('\\', '/');
    int lastSlash = normalized.lastIndexOf('/');
    String baseName = lastSlash >= 0 ? normalized.substring(lastSlash + 1) : normalized;
    baseName = baseName.replaceAll("[\\p{Cntrl}]", "").replace("..", "").trim();
    if (baseName.isBlank() || baseName.startsWith(".")) {
      throw new IllegalArgumentException(MessageResolver.msg("attachment.error.nameInvalid"));
    }
    if (baseName.length() > 255) {
      int dot = baseName.lastIndexOf('.');
      if (dot > 0) {
        String ext = baseName.substring(dot);
        baseName = baseName.substring(0, Math.max(1, 255 - ext.length())) + ext;
      } else {
        baseName = baseName.substring(0, 255);
      }
    }
    return baseName;
  }

  private String resolveAllowedContentType(String fileName) {
    int dot = fileName.lastIndexOf('.');
    if (dot <= 0 || dot == fileName.length() - 1) {
      throw new IllegalArgumentException(MessageResolver.msg("attachment.error.noExtension"));
    }
    String ext = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    String mime = ALLOWED_EXTENSIONS.get(ext);
    if (mime == null) {
      throw new IllegalArgumentException(
          MessageResolver.msg("attachment.error.invalidExtension", ext));
    }
    return mime;
  }

  private String normalizeDescription(String description) {
    if (description == null || description.isBlank()) {
      return null;
    }
    String trimmed = description.trim();
    if (trimmed.length() > MAX_DESCRIPTION_LENGTH) {
      throw new IllegalArgumentException(
          MessageResolver.msg("attachment.error.descriptionMax", MAX_DESCRIPTION_LENGTH));
    }
    return trimmed;
  }
}
