package org.parfait.prjmgr.backend.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.parfait.prjmgr.backend.entity.News;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** ニュース（お知らせ）リポジトリ。 */
public interface NewsRepository extends JpaRepository<News, Long>, JpaSpecificationExecutor<News> {

  /** 特定プロジェクト群に属するニュースを指定期間で新しい順に取得します（活動タイムライン用）。 */
  @Query(
      "SELECT n FROM News n LEFT JOIN FETCH n.project JOIN FETCH n.author "
          + "WHERE n.project.id IN :projectIds "
          + "AND n.createdAt >= :from AND n.createdAt < :to "
          + "ORDER BY n.createdAt DESC, n.id DESC")
  List<News> findProjectNewsForActivity(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      Pageable pageable);

  /** 閲覧可能プロジェクトのニュースおよびシステム全体のお知らせを指定期間で新しい順に取得します（横断活動タイムライン用）。 */
  @Query(
      "SELECT n FROM News n LEFT JOIN FETCH n.project JOIN FETCH n.author "
          + "WHERE (n.project IS NULL OR n.project.id IN :projectIds) "
          + "AND n.createdAt >= :from AND n.createdAt < :to "
          + "ORDER BY n.createdAt DESC, n.id DESC")
  List<News> findAccessibleAndGlobalNewsForActivity(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      Pageable pageable);

  /** システム全体のお知らせのみを指定期間で新しい順に取得します（閲覧可能プロジェクト 0 件時の横断活動タイムライン用）。 */
  @Query(
      "SELECT n FROM News n JOIN FETCH n.author "
          + "WHERE n.project IS NULL "
          + "AND n.createdAt >= :from AND n.createdAt < :to "
          + "ORDER BY n.createdAt DESC, n.id DESC")
  List<News> findGlobalNewsForActivity(
      @Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to, Pageable pageable);
}
