package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.util.MessageResolver;

/** カレンダー画面に表示するチケット予定 1 件分の DTO。 */
public record CalendarIssueItem(
    Long id,
    Long projectId,
    String projectName,
    String trackerName,
    String statusName,
    boolean closed,
    String priorityName,
    String subject,
    String assigneeName,
    LocalDate startDate,
    LocalDate dueDate,
    boolean overdue) {

  /**
   * {@link Issue} エンティティおよび基準日（JST 当日）からカレンダー表示用チケット DTO を生成します。
   *
   * @param issue チケットエンティティ
   * @param today 遅延判定の基準日（JST 当日）
   * @return カレンダー表示用チケット DTO
   */
  public static CalendarIssueItem from(Issue issue, LocalDate today) {
    boolean closed = issue.getStatus().isClosed();
    LocalDate dueDate = issue.getDueDate();
    boolean overdue = !closed && dueDate != null && dueDate.isBefore(today);

    String assigneeName = null;
    if (issue.getAssignee() != null) {
      assigneeName = issue.getAssignee().getDisplayName();
    } else if (issue.getAssigneeGroup() != null) {
      assigneeName =
          issue.getAssigneeGroup().getName() + MessageResolver.msg("journal.label.groupSuffix");
    }

    return new CalendarIssueItem(
        issue.getId(),
        issue.getProject().getId(),
        issue.getProject().getName(),
        issue.getTracker().getName(),
        issue.getStatus().getName(),
        closed,
        issue.getPriority().getName(),
        issue.getSubject(),
        assigneeName,
        issue.getStartDate(),
        dueDate,
        overdue);
  }
}
