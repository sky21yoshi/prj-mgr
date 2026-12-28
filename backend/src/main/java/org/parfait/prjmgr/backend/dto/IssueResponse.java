package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.Issue;

/** チケットレスポンス DTO。 */
public record IssueResponse(
    Long id,
    Long projectId,
    String projectName,
    Long trackerId,
    String trackerName,
    Long statusId,
    String statusName,
    boolean closed,
    Long priorityId,
    String priorityName,
    Long parentId,
    Long versionId,
    String versionName,
    String subject,
    String description,
    Long authorId,
    String authorName,
    Long assigneeId,
    String assigneeName,
    Long assigneeGroupId,
    String assigneeGroupName,
    LocalDate startDate,
    LocalDate dueDate,
    LocalDate actualStartDate,
    LocalDate actualEndDate,
    BigDecimal estimatedHours,
    short doneRatio,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt,
    int depth,
    boolean hasChildren,
    int lockVersion) {

  /** {@link Issue} エンティティからレスポンス DTO（表示階層深さ 0、子チケット有無 false）を生成します。 */
  public static IssueResponse from(Issue issue) {
    return from(issue, 0, false);
  }

  /**
   * {@link Issue} エンティティと一覧表示用の階層深さからレスポンス DTO（子チケット有無 false）を生成します。
   *
   * @param issue チケットエンティティ
   * @param depth 表示階層深さ（0 以上、負数が渡された場合は 0 に丸める）
   * @return レスポンス DTO
   */
  public static IssueResponse from(Issue issue, int depth) {
    return from(issue, depth, false);
  }

  /**
   * {@link Issue} エンティティ・表示階層深さ・子チケット有無からレスポンス DTO を生成します。
   *
   * @param issue チケットエンティティ
   * @param depth 表示階層深さ（0 以上、負数が渡された場合は 0 に丸める）
   * @param hasChildren 子チケットが 1 件以上存在する場合は {@code true}
   * @return レスポンス DTO
   */
  public static IssueResponse from(Issue issue, int depth, boolean hasChildren) {
    return new IssueResponse(
        issue.getId(),
        issue.getProject().getId(),
        issue.getProject().getName(),
        issue.getTracker().getId(),
        issue.getTracker().getName(),
        issue.getStatus().getId(),
        issue.getStatus().getName(),
        issue.getStatus().isClosed(),
        issue.getPriority().getId(),
        issue.getPriority().getName(),
        issue.getParent() != null ? issue.getParent().getId() : null,
        issue.getVersion() != null ? issue.getVersion().getId() : null,
        issue.getVersion() != null ? issue.getVersion().getName() : null,
        issue.getSubject(),
        issue.getDescription(),
        issue.getAuthor().getId(),
        issue.getAuthor().getDisplayName(),
        issue.getAssignee() != null ? issue.getAssignee().getId() : null,
        issue.getAssignee() != null ? issue.getAssignee().getDisplayName() : null,
        issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getId() : null,
        issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getName() : null,
        issue.getStartDate(),
        issue.getDueDate(),
        issue.getActualStartDate(),
        issue.getActualEndDate(),
        issue.getEstimatedHours(),
        issue.getDoneRatio(),
        issue.getCreatedAt(),
        issue.getUpdatedAt(),
        Math.max(depth, 0),
        hasChildren,
        issue.getLockVersion());
  }
}
