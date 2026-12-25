package org.parfait.prjmgr.backend.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueJournal;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link IssueJournal} エンティティ用リポジトリ。 */
public interface IssueJournalRepository
    extends JpaRepository<IssueJournal, Long>, JpaSpecificationExecutor<IssueJournal> {

  /** 指定チケット ID の変更履歴・コメントを作成日時昇順で取得します。 */
  List<IssueJournal> findByIssueIdOrderByCreatedAtAsc(Long issueId);

  /** 指定チケット ID に紐づく変更履歴・コメントを単一バルク DELETE で削除します。 */
  @Modifying(flushAutomatically = true)
  @Query("DELETE FROM IssueJournal j WHERE j.issue.id = :issueId")
  void deleteByIssueId(@Param("issueId") Long issueId);

  /**
   * 指定プロジェクト群・期間内の変更履歴・コメントを作成日時降順で取得します。
   *
   * @param projectIds 対象プロジェクト ID 群
   * @param from 開始日時（以上）
   * @param to 終了日時（未満）
   * @param pageable 取得件数制限
   * @return 変更履歴一覧
   */
  @Query(
      "SELECT j FROM IssueJournal j"
          + " JOIN FETCH j.issue i"
          + " JOIN FETCH i.project"
          + " JOIN FETCH j.user"
          + " WHERE i.project.id IN :projectIds"
          + " AND j.createdAt >= :from AND j.createdAt < :to"
          + " ORDER BY j.createdAt DESC, j.id DESC")
  List<IssueJournal> findRecentByProjectIds(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      Pageable pageable);
}
