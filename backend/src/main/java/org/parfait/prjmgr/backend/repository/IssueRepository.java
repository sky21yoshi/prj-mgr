package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.Issue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/** {@link Issue} エンティティ用リポジトリ。 */
public interface IssueRepository
    extends JpaRepository<Issue, Long>, JpaSpecificationExecutor<Issue> {

  /**
   * 指定された親チケット ID を持つ直下の子チケット一覧を取得します。
   *
   * @param parentId 親チケット ID
   * @return 子チケット一覧
   */
  List<Issue> findByParentId(Long parentId);

  /**
   * 指定された親チケット ID を持つ子チケットが 1 件以上存在するか判定します。
   *
   * @param parentId 親チケット ID
   * @return 子チケットが存在する場合は {@code true}
   */
  boolean existsByParentId(Long parentId);
}
