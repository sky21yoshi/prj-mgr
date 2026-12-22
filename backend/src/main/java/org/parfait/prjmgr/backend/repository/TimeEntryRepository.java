package org.parfait.prjmgr.backend.repository;

import java.util.Collection;
import java.util.List;
import org.parfait.prjmgr.backend.entity.TimeEntry;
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
}
