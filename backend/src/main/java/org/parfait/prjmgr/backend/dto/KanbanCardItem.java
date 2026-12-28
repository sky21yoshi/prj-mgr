package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.entity.Issue;
import org.parfait.prjmgr.backend.util.MessageResolver;

/** カンバンボード上に表示するチケットカード 1 件分の DTO。 */
public record KanbanCardItem(
    Long id,
    Long projectId,
    String projectName,
    String trackerName,
    Long statusId,
    String statusName,
    boolean closed,
    String priorityName,
    int priorityDisplayOrder,
    String subject,
    String assigneeName,
    LocalDate dueDate,
    short doneRatio,
    boolean overdue,
    Long parentId,
    boolean hasChildren,
    boolean editable,
    boolean movable) {

  /**
   * {@link Issue} エンティティおよび判定済みフラグからカンバンカード DTO を生成します。
   *
   * @param issue チケットエンティティ
   * @param today 遅延判定基準日（JST 当日）
   * @param hasChildren 子チケットを 1 件以上持つ場合は {@code true}
   * @param editable 実行ユーザーが対象プロジェクトで編集権限を持つ場合は {@code true}
   * @return カンバンカード DTO
   */
  public static KanbanCardItem from(
      Issue issue, LocalDate today, boolean hasChildren, boolean editable) {
    boolean closed = issue.getStatus().isClosed();
    LocalDate dueDate = issue.getDueDate();
    boolean overdue = !closed && dueDate != null && dueDate.isBefore(today);
    boolean movable = editable && !hasChildren;

    String assigneeName = null;
    if (issue.getAssignee() != null) {
      assigneeName = issue.getAssignee().getDisplayName();
    } else if (issue.getAssigneeGroup() != null) {
      assigneeName =
          issue.getAssigneeGroup().getName() + MessageResolver.msg("journal.label.groupSuffix");
    }

    return new KanbanCardItem(
        issue.getId(),
        issue.getProject().getId(),
        issue.getProject().getName(),
        issue.getTracker().getName(),
        issue.getStatus().getId(),
        issue.getStatus().getName(),
        closed,
        issue.getPriority().getName(),
        issue.getPriority().getDisplayOrder(),
        issue.getSubject(),
        assigneeName,
        dueDate,
        issue.getDoneRatio(),
        overdue,
        issue.getParent() != null ? issue.getParent().getId() : null,
        hasChildren,
        editable,
        movable);
  }
}
