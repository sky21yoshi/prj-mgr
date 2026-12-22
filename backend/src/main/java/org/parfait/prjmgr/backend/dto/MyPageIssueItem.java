package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import org.parfait.prjmgr.backend.entity.Issue;

/** マイページの各ウィジェット（担当・期限間近・ウォッチ中）に表示するチケット行 DTO。 */
public record MyPageIssueItem(
    Long id,
    Long projectId,
    String projectName,
    String trackerName,
    String statusName,
    String priorityName,
    String subject,
    String assigneeName,
    String assigneeGroupName,
    LocalDate dueDate,
    short doneRatio,
    OffsetDateTime updatedAt,
    String dueStatus,
    Long daysRemaining) {

  /**
   * {@link Issue} エンティティおよび JST 基準日からマイページ行 DTO を生成します。
   *
   * @param issue チケットエンティティ
   * @param today JST 当日
   * @param dueSoonDays 期限間近とみなす残り日数しきい値
   * @return マイページ行 DTO
   */
  public static MyPageIssueItem from(Issue issue, LocalDate today, int dueSoonDays) {
    LocalDate dueDate = issue.getDueDate();
    String dueStatus;
    Long daysRemaining;
    if (dueDate == null) {
      dueStatus = "NONE";
      daysRemaining = null;
    } else {
      long diff = ChronoUnit.DAYS.between(today, dueDate);
      daysRemaining = diff;
      if (diff < 0) {
        dueStatus = "OVERDUE";
      } else if (diff == 0) {
        dueStatus = "DUE_TODAY";
      } else if (diff <= dueSoonDays) {
        dueStatus = "DUE_SOON";
      } else {
        dueStatus = "NORMAL";
      }
    }
    return new MyPageIssueItem(
        issue.getId(),
        issue.getProject().getId(),
        issue.getProject().getName(),
        issue.getTracker().getName(),
        issue.getStatus().getName(),
        issue.getPriority().getName(),
        issue.getSubject(),
        issue.getAssignee() != null ? issue.getAssignee().getDisplayName() : null,
        issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getName() : null,
        dueDate,
        issue.getDoneRatio(),
        issue.getUpdatedAt(),
        dueStatus,
        daysRemaining);
  }
}
