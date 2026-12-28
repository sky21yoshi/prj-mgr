package org.parfait.prjmgr.backend.repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.parfait.prjmgr.backend.entity.TimeEntry;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link TimeEntry} エンティティ用リポジトリ。 */
public interface TimeEntryRepository
    extends JpaRepository<TimeEntry, Long>, JpaSpecificationExecutor<TimeEntry> {

  /**
   * 指定されたチケット ID 群ごとの実績工数合計を一括集計します。
   *
   * @param issueIds 対象チケット ID 群
   * @return {@code [issueId, sumHours]} の配列リスト
   */
  @Query(
      "SELECT t.issue.id, COALESCE(SUM(t.hours), 0) FROM TimeEntry t"
          + " WHERE t.issue.id IN :issueIds GROUP BY t.issue.id")
  List<Object[]> sumHoursByIssueIdIn(@Param("issueIds") Collection<Long> issueIds);

  /**
   * 指定プロジェクト群・期間内の工数記録を作成日時降順で取得します。
   *
   * @param projectIds 対象プロジェクト ID 群
   * @param from 開始日時（以上）
   * @param to 終了日時（未満）
   * @param pageable 取得件数制限
   * @return 工数記録一覧
   */
  @Query(
      "SELECT t FROM TimeEntry t"
          + " JOIN FETCH t.project"
          + " JOIN FETCH t.user"
          + " LEFT JOIN FETCH t.issue"
          + " WHERE t.project.id IN :projectIds"
          + " AND t.createdAt >= :from AND t.createdAt < :to"
          + " ORDER BY t.createdAt DESC, t.id DESC")
  List<TimeEntry> findRecentByProjectIds(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      Pageable pageable);

  /**
   * 予実比較レポート向けに指定プロジェクト群のチケット別累計実績工数を DB 側で一括集計します（PERF-H2）。
   *
   * @param projectIds 対象プロジェクト ID 群
   * @return {@code [issueId, sumHours]} の配列リスト
   */
  @Query(
      "SELECT t.issue.id, COALESCE(SUM(t.hours), 0) FROM TimeEntry t"
          + " WHERE t.project.id IN :projectIds AND t.issue IS NOT NULL"
          + " GROUP BY t.issue.id")
  List<Object[]> sumHoursGroupedByIssueForProjects(
      @Param("projectIds") Collection<Long> projectIds);

  /**
   * 予実比較レポート向けに指定プロジェクト群のチケット未紐付け累計実績工数を DB 側で一括集計します（PERF-H2）。
   *
   * @param projectIds 対象プロジェクト ID 群
   * @return {@code [projectId, sumHours]} の配列リスト
   */
  @Query(
      "SELECT t.project.id, COALESCE(SUM(t.hours), 0) FROM TimeEntry t"
          + " WHERE t.project.id IN :projectIds AND t.issue IS NULL"
          + " GROUP BY t.project.id")
  List<Object[]> sumUnassignedHoursGroupedByProject(
      @Param("projectIds") Collection<Long> projectIds);

  /** 多軸集計（プロジェクト別）を DB 側 GROUP BY で実行します（PERF-H2）。 */
  @Query(
      "SELECT p.id, p.name, COALESCE(SUM(t.hours), 0), COUNT(t.id) FROM TimeEntry t"
          + " JOIN t.project p"
          + " WHERE p.id IN :projectIds AND t.spentOn >= :from AND t.spentOn <= :to"
          + " AND (:targetUserId IS NULL OR t.user.id = :targetUserId)"
          + " AND (:activityName IS NULL OR t.activityName = :activityName)"
          + " GROUP BY p.id, p.name")
  List<Object[]> aggregateSummaryByProject(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("targetUserId") Long targetUserId,
      @Param("activityName") String activityName);

  /** 多軸集計（作業者別）を DB 側 GROUP BY で実行します（PERF-H2）。 */
  @Query(
      "SELECT u.id, u.displayName, COALESCE(SUM(t.hours), 0), COUNT(t.id) FROM TimeEntry t"
          + " JOIN t.user u"
          + " WHERE t.project.id IN :projectIds AND t.spentOn >= :from AND t.spentOn <= :to"
          + " AND (:targetUserId IS NULL OR u.id = :targetUserId)"
          + " AND (:activityName IS NULL OR t.activityName = :activityName)"
          + " GROUP BY u.id, u.displayName")
  List<Object[]> aggregateSummaryByUser(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("targetUserId") Long targetUserId,
      @Param("activityName") String activityName);

  /** 多軸集計（作業分類別）を DB 側 GROUP BY で実行します（PERF-H2）。 */
  @Query(
      "SELECT t.activityName, COALESCE(SUM(t.hours), 0), COUNT(t.id) FROM TimeEntry t"
          + " WHERE t.project.id IN :projectIds AND t.spentOn >= :from AND t.spentOn <= :to"
          + " AND (:targetUserId IS NULL OR t.user.id = :targetUserId)"
          + " AND (:activityName IS NULL OR t.activityName = :activityName)"
          + " GROUP BY t.activityName")
  List<Object[]> aggregateSummaryByActivity(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("targetUserId") Long targetUserId,
      @Param("activityName") String activityName);

  /** 多軸集計（トラッカー別）を DB 側 GROUP BY で実行します（PERF-H2）。 */
  @Query(
      "SELECT tr.id, tr.name, COALESCE(SUM(t.hours), 0), COUNT(t.id) FROM TimeEntry t"
          + " LEFT JOIN t.issue i"
          + " LEFT JOIN i.tracker tr"
          + " WHERE t.project.id IN :projectIds AND t.spentOn >= :from AND t.spentOn <= :to"
          + " AND (:targetUserId IS NULL OR t.user.id = :targetUserId)"
          + " AND (:activityName IS NULL OR t.activityName = :activityName)"
          + " GROUP BY tr.id, tr.name")
  List<Object[]> aggregateSummaryByTracker(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("targetUserId") Long targetUserId,
      @Param("activityName") String activityName);

  /** 期間推移レポート向けに作業日別合計・件数を DB 側 GROUP BY で集計します（PERF-H2）。 */
  @Query(
      "SELECT t.spentOn, COALESCE(SUM(t.hours), 0), COUNT(t.id) FROM TimeEntry t"
          + " WHERE t.project.id IN :projectIds AND t.spentOn >= :from AND t.spentOn <= :to"
          + " AND (:targetUserId IS NULL OR t.user.id = :targetUserId)"
          + " AND (:activityName IS NULL OR t.activityName = :activityName)"
          + " GROUP BY t.spentOn ORDER BY t.spentOn ASC")
  List<Object[]> aggregateSummaryBySpentOn(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") LocalDate from,
      @Param("to") LocalDate to,
      @Param("targetUserId") Long targetUserId,
      @Param("activityName") String activityName);
}
