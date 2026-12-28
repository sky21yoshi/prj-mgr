package org.parfait.prjmgr.backend.repository;

import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.dto.WikiPageListItemResponse;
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

  /**
   * 一覧画面向けに本文（{@code content}）を除外し更新者情報を結合した軽量 DTO 一覧を取得します（N+1・巨大本文ロード回避）。
   *
   * @param projectId プロジェクト ID
   * @return タイトル昇順の軽量一覧 DTO（{@code depth} は初期値 0）
   */
  @Query(
      "SELECT new org.parfait.prjmgr.backend.dto.WikiPageListItemResponse("
          + "w.id, w.project.id, p.id, w.title, w.version, u.id, u.displayName, w.updatedAt, 0)"
          + " FROM WikiPage w"
          + " LEFT JOIN w.parent p"
          + " JOIN w.updatedBy u"
          + " WHERE w.project.id = :projectId"
          + " ORDER BY w.title ASC")
  List<WikiPageListItemResponse> findListItemsByProjectId(@Param("projectId") Long projectId);

  /**
   * キーワード検索時にも本文（{@code content}）を返却せず更新者情報を結合した軽量 DTO 一覧を取得します（PERF-M3）。
   *
   * @param projectId プロジェクト ID
   * @param pattern エスケープ・小文字化済みの LIKE パターン（{@code %keyword%}）
   * @return タイトル昇順の軽量一覧 DTO（{@code depth} は 0）
   */
  @Query(
      "SELECT new org.parfait.prjmgr.backend.dto.WikiPageListItemResponse("
          + "w.id, w.project.id, p.id, w.title, w.version, u.id, u.displayName, w.updatedAt, 0)"
          + " FROM WikiPage w"
          + " LEFT JOIN w.parent p"
          + " JOIN w.updatedBy u"
          + " WHERE w.project.id = :projectId"
          + " AND (LOWER(w.title) LIKE :pattern ESCAPE '\\'"
          + " OR LOWER(w.content) LIKE :pattern ESCAPE '\\')"
          + " ORDER BY w.title ASC")
  List<WikiPageListItemResponse> searchListItemsByProjectId(
      @Param("projectId") Long projectId, @Param("pattern") String pattern);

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
