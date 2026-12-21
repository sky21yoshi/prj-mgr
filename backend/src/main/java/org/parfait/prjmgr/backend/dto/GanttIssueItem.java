package org.parfait.prjmgr.backend.dto;

import java.time.LocalDate;
import org.parfait.prjmgr.backend.entity.Issue;

/** ガントチャートの各行・バー描画用チケット DTO。 */
public record GanttIssueItem(
    Long id,
    Long projectId,
    String projectName,
    Long parentId,
    Long displayParentId,
    int depth,
    boolean hasChildren,
    String trackerName,
    String statusName,
    boolean closed,
    String priorityName,
    Long versionId,
    String versionName,
    String subject,
    String assigneeName,
    String assigneeGroupName,
    LocalDate startDate,
    LocalDate dueDate,
    LocalDate actualStartDate,
    LocalDate actualEndDate,
    short doneRatio,
    boolean delayed) {

  /**
   * {@link Issue} エンティティおよび階層・遅延情報からガントチャート行 DTO を生成します。
   *
   * @param issue チケットエンティティ
   * @param displayParentId 描画ツリー上の親チケット ID（ルートの場合は null）
   * @param depth 表示階層深さ（0 以上）
   * @param hasChildren 描画対象内に子チケットが存在する場合は {@code true}
   * @param today 遅延判定の基準日（JST 当日）
   * @return ガントチャート行 DTO
   */
  public static GanttIssueItem from(
      Issue issue, Long displayParentId, int depth, boolean hasChildren, LocalDate today) {
    boolean closed = issue.getStatus().isClosed();
    boolean delayed = !closed && issue.getDueDate() != null && issue.getDueDate().isBefore(today);
    return new GanttIssueItem(
        issue.getId(),
        issue.getProject().getId(),
        issue.getProject().getName(),
        issue.getParent() != null ? issue.getParent().getId() : null,
        displayParentId,
        Math.max(depth, 0),
        hasChildren,
        issue.getTracker().getName(),
        issue.getStatus().getName(),
        closed,
        issue.getPriority().getName(),
        issue.getVersion() != null ? issue.getVersion().getId() : null,
        issue.getVersion() != null ? issue.getVersion().getName() : null,
        issue.getSubject(),
        issue.getAssignee() != null ? issue.getAssignee().getDisplayName() : null,
        issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getName() : null,
        issue.getStartDate(),
        issue.getDueDate(),
        issue.getActualStartDate(),
        issue.getActualEndDate(),
        issue.getDoneRatio(),
        delayed);
  }
}
