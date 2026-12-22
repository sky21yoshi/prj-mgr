package org.parfait.prjmgr.backend.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import org.parfait.prjmgr.backend.entity.Issue;

/** ロードマップ画面の各バージョン配下および未設定一覧に表示するチケット行 DTO。 */
public record RoadmapIssueItem(
    Long id,
    Long trackerId,
    String trackerName,
    String statusName,
    boolean closed,
    boolean rejected,
    String priorityName,
    String subject,
    String assigneeName,
    String assigneeGroupName,
    LocalDate dueDate,
    short doneRatio,
    BigDecimal estimatedHours,
    BigDecimal spentHours,
    boolean overdue) {

  /** 却下扱いとするステータス名。 */
  public static final String STATUS_REJECTED = "却下";

  /**
   * {@link Issue} エンティティ、実績工数合計および JST 基準日からロードマップチケット行 DTO を生成します。
   *
   * @param issue チケットエンティティ
   * @param spentHours 当該チケットの実績工数合計
   * @param today JST 当日
   * @return ロードマップチケット行 DTO
   */
  public static RoadmapIssueItem from(Issue issue, BigDecimal spentHours, LocalDate today) {
    boolean closed = issue.getStatus().isClosed();
    boolean rejected = STATUS_REJECTED.equals(issue.getStatus().getName());
    LocalDate dueDate = issue.getDueDate();
    boolean overdue = !closed && dueDate != null && dueDate.isBefore(today);
    BigDecimal normalizedSpent =
        spentHours != null
            ? spentHours.setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    BigDecimal normalizedEstimated =
        issue.getEstimatedHours() != null
            ? issue.getEstimatedHours().setScale(2, RoundingMode.HALF_UP)
            : null;
    return new RoadmapIssueItem(
        issue.getId(),
        issue.getTracker().getId(),
        issue.getTracker().getName(),
        issue.getStatus().getName(),
        closed,
        rejected,
        issue.getPriority().getName(),
        issue.getSubject(),
        issue.getAssignee() != null ? issue.getAssignee().getDisplayName() : null,
        issue.getAssigneeGroup() != null ? issue.getAssigneeGroup().getName() : null,
        dueDate,
        issue.getDoneRatio(),
        normalizedEstimated,
        normalizedSpent,
        overdue);
  }
}
