package org.parfait.prjmgr.backend.repository;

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
}
