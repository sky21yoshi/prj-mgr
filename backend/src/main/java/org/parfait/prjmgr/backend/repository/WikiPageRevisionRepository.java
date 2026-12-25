package org.parfait.prjmgr.backend.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.entity.WikiPageRevision;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link WikiPageRevision} エンティティのデータアクセスを提供するリポジトリ。 */
public interface WikiPageRevisionRepository extends JpaRepository<WikiPageRevision, Long> {

  /** 指定 Wiki ページの全リビジョンを版番号降順で取得します。 */
  List<WikiPageRevision> findByWikiPageIdOrderByVersionDesc(Long wikiPageId);

  /** 指定 Wiki ページの特定版リビジョンを取得します。 */
  Optional<WikiPageRevision> findByWikiPageIdAndVersion(Long wikiPageId, int version);

  /** 指定 Wiki ページの全リビジョンを単一バルク DELETE で削除します。 */
  @Modifying(flushAutomatically = true)
  @Query("DELETE FROM WikiPageRevision r WHERE r.wikiPage.id = :wikiPageId")
  void deleteByWikiPageId(@Param("wikiPageId") Long wikiPageId);

  /** 活動タイムライン向けに指定プロジェクト群・期間内の Wiki リビジョンを取得します。 */
  @Query(
      "SELECT r FROM WikiPageRevision r "
          + "JOIN FETCH r.wikiPage p "
          + "JOIN FETCH p.project "
          + "JOIN FETCH r.author "
          + "WHERE p.project.id IN :projectIds "
          + "AND r.createdAt >= :from AND r.createdAt < :to "
          + "ORDER BY r.createdAt DESC, r.id DESC")
  List<WikiPageRevision> findForActivity(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      Pageable pageable);
}
