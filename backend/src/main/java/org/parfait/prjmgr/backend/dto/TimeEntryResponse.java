package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.TimeEntry;

/** 作業時間（工数）レスポンス DTO。 */
public record TimeEntryResponse(
    Long id,
    Long projectId,
    String projectName,
    Long issueId,
    String issueSubject,
    Long userId,
    String userName,
    String activityName,
    LocalDate spentOn,
    BigDecimal hours,
    String comments,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {

  /** {@link TimeEntry} エンティティからレスポンス DTO を生成します。 */
  public static TimeEntryResponse from(TimeEntry entry) {
    return new TimeEntryResponse(
        entry.getId(),
        entry.getProject().getId(),
        entry.getProject().getName(),
        entry.getIssue() != null ? entry.getIssue().getId() : null,
        entry.getIssue() != null ? entry.getIssue().getSubject() : null,
        entry.getUser().getId(),
        entry.getUser().getDisplayName(),
        entry.getActivityName(),
        entry.getSpentOn(),
        entry.getHours(),
        entry.getComments(),
        entry.getCreatedAt(),
        entry.getUpdatedAt());
  }
}
