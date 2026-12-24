package org.parfait.prjmgr.backend.repository;

import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.entity.WikiPage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link WikiPage} エンティティのデータアクセスを提供するリポジトリ。 */
public interface WikiPageRepository
    extends JpaRepository<WikiPage, Long>, JpaSpecificationExecutor<WikiPage> {

  /** 指定プロジェクト内の全 Wiki ページをタイトル昇順で取得します。 */
  List<WikiPage> findByProjectIdOrderByTitleAsc(Long projectId);

  /** 指定 ID およびプロジェクト ID に一致する Wiki ページを取得します。 */
  Optional<WikiPage> findByIdAndProjectId(Long id, Long projectId);

  /** 指定プロジェクト内に同一タイトルの Wiki ページが存在するかを判定します。 */
  boolean existsByProjectIdAndTitle(Long projectId, String title);

  /** 指定プロジェクト内で対象ページ以外に同一タイトルの Wiki ページが存在するかを判定します。 */
  boolean existsByProjectIdAndTitleAndIdNot(Long projectId, String title, Long id);

  /** 指定親ページ直下の子ページ一覧をタイトル昇順で取得します。 */
  List<WikiPage> findByParentIdOrderByTitleAsc(Long parentId);

  /** 親ページ削除時に子ページの親参照を解除してルート階層へ移行します。 */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE WikiPage w SET w.parent = null WHERE w.parent.id = :parentId")
  void clearParentReference(@Param("parentId") Long parentId);
}
