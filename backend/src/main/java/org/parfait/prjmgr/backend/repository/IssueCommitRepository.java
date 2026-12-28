package org.parfait.prjmgr.backend.repository;

import java.util.Collection;
import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueCommit;
import org.parfait.prjmgr.backend.entity.IssueCommitId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link IssueCommit} エンティティのリポジトリ。 */
public interface IssueCommitRepository extends JpaRepository<IssueCommit, IssueCommitId> {

  /** 指定チケットに紐づくコミット関連をコミット日時降順で取得します。 */
  @Query(
      "SELECT ic FROM IssueCommit ic JOIN FETCH ic.commit c "
          + "WHERE ic.issue.id = :issueId ORDER BY c.committedAt DESC, c.id DESC")
  List<IssueCommit> findByIssueIdWithCommitOrderByCommittedAtDesc(@Param("issueId") Long issueId);

  /** 複数コミット ID に紐づくチケット関連を一括取得します（N+1 回避用）。 */
  @Query(
      "SELECT ic FROM IssueCommit ic JOIN FETCH ic.issue i "
          + "WHERE ic.commit.id IN :commitIds ORDER BY i.id ASC")
  List<IssueCommit> findByCommitIdInWithIssue(@Param("commitIds") Collection<Long> commitIds);

  /** 指定連携リポジトリに属するコミットの紐付けを単一バルク DELETE で全削除します（PERF-M4）。 */
  @Modifying(flushAutomatically = true)
  @Query(
      "DELETE FROM IssueCommit ic WHERE ic.commit.id IN"
          + " (SELECT c.id FROM RepositoryCommit c WHERE c.repository.id = :repositoryId)")
  void deleteByCommitRepositoryId(@Param("repositoryId") Long repositoryId);
}
