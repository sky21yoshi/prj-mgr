package org.parfait.prjmgr.backend.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link RepositoryCommit} エンティティのリポジトリ。 */
public interface RepositoryCommitRepository
    extends JpaRepository<RepositoryCommit, Long>, JpaSpecificationExecutor<RepositoryCommit> {

  /** 連携リポジトリ内で指定 SHA のコミットを検索します。 */
  Optional<RepositoryCommit> findByRepositoryIdAndCommitSha(Long repositoryId, String commitSha);

  /** 連携リポジトリのコミット一覧をコミット日時降順・ID 降順でページング取得します。 */
  Page<RepositoryCommit> findByRepositoryIdOrderByCommittedAtDescIdDesc(
      Long repositoryId, Pageable pageable);

  /** 指定連携リポジトリに紐づくコミットを単一バルク DELETE で全削除します（PERF-M4）。 */
  @Modifying(flushAutomatically = true)
  @Query("DELETE FROM RepositoryCommit c WHERE c.repository.id = :repositoryId")
  void deleteByRepositoryId(@Param("repositoryId") Long repositoryId);

  /**
   * 指定プロジェクト群・期間内のコミット履歴をコミット日時降順で取得します。
   *
   * @param projectIds 対象プロジェクト ID 群
   * @param from 開始日時（以上）
   * @param to 終了日時（未満）
   * @param pageable 取得件数制限
   * @return コミット一覧
   */
  @Query(
      "SELECT c FROM RepositoryCommit c"
          + " JOIN FETCH c.repository r"
          + " JOIN FETCH r.project"
          + " WHERE r.project.id IN :projectIds"
          + " AND c.committedAt >= :from AND c.committedAt < :to"
          + " ORDER BY c.committedAt DESC, c.id DESC")
  List<RepositoryCommit> findRecentByProjectIds(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      Pageable pageable);
}
