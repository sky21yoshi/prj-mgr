package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.Issue;

/** チケット CSV エクスポート 1 行分のレスポンス DTO。 */
public record IssueExportRowResponse(
    Long id,
    String projectIdentifier,
    String projectName,
    String trackerName,
    String statusName,
    String priorityName,
    String subject,
    String description,
    String assigneeUsername,
    String assigneeGroupName,
    String versionName,
    Long parentId,
    LocalDate startDate,
    LocalDate dueDate,
    LocalDate actualStartDate,
    LocalDate actualEndDate,
    BigDecimal estimatedHours,
    short doneRatio,
    String authorUsername,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {

  /** {@link Issue} エンティティからエクスポート用行 DTO を生成します。 */
  public static IssueExportRowResponse from(Issue issue) {
    return new IssueExportRowResponse(
        issue.getId(),
        issue.getProject().getIdentifier(),
        issue.getProject().getName(),
        issue.getTracker().getName(),
        issue.getStatus().getName(),
        issue.getPriority().getName(),
        issue.getSubject(),
        issue.getDescription(),
        issue.getAssignee() != null ? issue.getAssignee().getUsername() : null,
        issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getName() : null,
        issue.getVersion() != null ? issue.getVersion().getName() : null,
        issue.getParent() != null ? issue.getParent().getId() : null,
        issue.getStartDate(),
        issue.getDueDate(),
        issue.getActualStartDate(),
        issue.getActualEndDate(),
        issue.getEstimatedHours(),
        issue.getDoneRatio(),
        issue.getAuthor().getUsername(),
        issue.getCreatedAt(),
        issue.getUpdatedAt());
  }
}
