package org.parfait.prjmgr.backend.repository;

import java.util.Optional;
import org.parfait.prjmgr.backend.entity.RepositoryCommit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link RepositoryCommit} エンティティのリポジトリ。 */
public interface RepositoryCommitRepository extends JpaRepository<RepositoryCommit, Long> {

  /** 連携リポジトリ内で指定 SHA のコミットを検索します。 */
  Optional<RepositoryCommit> findByRepositoryIdAndCommitSha(Long repositoryId, String commitSha);

  /** 連携リポジトリのコミット一覧をコミット日時降順・ID 降順でページング取得します。 */
  Page<RepositoryCommit> findByRepositoryIdOrderByCommittedAtDescIdDesc(
      Long repositoryId, Pageable pageable);

  /** 指定連携リポジトリに紐づくコミットを全削除します。 */
  void deleteByRepositoryId(Long repositoryId);
}
