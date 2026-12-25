package org.parfait.prjmgr.backend.repository;

import java.util.Collection;
import java.util.List;
import org.parfait.prjmgr.backend.entity.NewsComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** ニュースコメントリポジトリ。 */
public interface NewsCommentRepository
    extends JpaRepository<NewsComment, Long>, JpaSpecificationExecutor<NewsComment> {

  /** 指定ニュースのコメントを作成日時昇順で取得します。 */
  @Query(
      "SELECT c FROM NewsComment c JOIN FETCH c.user "
          + "WHERE c.news.id = :newsId ORDER BY c.createdAt ASC, c.id ASC")
  List<NewsComment> findByNewsIdOrderByCreatedAtAsc(@Param("newsId") Long newsId);

  /** 指定ニュース ID 群ごとのコメント件数を一括集計します。 */
  @Query(
      "SELECT c.news.id, COUNT(c.id) FROM NewsComment c "
          + "WHERE c.news.id IN :newsIds GROUP BY c.news.id")
  List<Object[]> countByNewsIds(@Param("newsIds") Collection<Long> newsIds);

  /** 指定ニュースのコメント件数を返します。 */
  long countByNewsId(Long newsId);

  /** 指定ニュースに紐づくコメントを単一バルク DELETE で削除します。 */
  @Modifying(flushAutomatically = true)
  @Query("DELETE FROM NewsComment c WHERE c.news.id = :newsId")
  void deleteByNewsId(@Param("newsId") Long newsId);
}
