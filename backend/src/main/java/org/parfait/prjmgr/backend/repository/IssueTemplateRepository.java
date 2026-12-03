package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.IssueTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** チケットテンプレートのリポジトリ。 */
public interface IssueTemplateRepository extends JpaRepository<IssueTemplate, Long> {

  /**
   * 指定プロジェクトで利用可能なテンプレート（グローバルまたは当該プロジェクト専用）を取得します。
   *
   * @param projectId 対象プロジェクト ID
   * @param activeOnly 有効なもののみ取得する場合は {@code true}
   * @return テンプレート一覧
   */
  @Query(
      "SELECT t FROM IssueTemplate t WHERE (t.project IS NULL OR t.project.id = :projectId) "
          + "AND (:activeOnly = false OR t.active = true) ORDER BY t.id DESC")
  List<IssueTemplate> findForProject(
      @Param("projectId") Long projectId, @Param("activeOnly") boolean activeOnly);

  /**
   * 全テンプレート（システム管理者向け）を取得します。
   *
   * @param activeOnly 有効なもののみ取得する場合は {@code true}
   * @return テンプレート一覧
   */
  @Query(
      "SELECT t FROM IssueTemplate t WHERE (:activeOnly = false OR t.active = true) "
          + "ORDER BY t.id DESC")
  List<IssueTemplate> findAllFiltered(@Param("activeOnly") boolean activeOnly);

  /**
   * 非管理者ユーザーが参照可能なテンプレート（グローバル、公開プロジェクト、または所属プロジェクト）を取得します。
   *
   * @param memberProjectIds 所属プロジェクト ID 一覧
   * @param activeOnly 有効なもののみ取得する場合は {@code true}
   * @return テンプレート一覧
   */
  @Query(
      "SELECT t FROM IssueTemplate t WHERE (t.project IS NULL OR t.project.publicProject = true "
          + "OR t.project.id IN :memberProjectIds) "
          + "AND (:activeOnly = false OR t.active = true) ORDER BY t.id DESC")
  List<IssueTemplate> findVisibleForUser(
      @Param("memberProjectIds") List<Long> memberProjectIds,
      @Param("activeOnly") boolean activeOnly);

  /**
   * 非管理者（所属プロジェクトが 0 件の場合）が参照可能なテンプレートを取得します。
   *
   * @param activeOnly 有効なもののみ取得する場合は {@code true}
   * @return テンプレート一覧
   */
  @Query(
      "SELECT t FROM IssueTemplate t WHERE (t.project IS NULL OR t.project.publicProject = true) "
          + "AND (:activeOnly = false OR t.active = true) ORDER BY t.id DESC")
  List<IssueTemplate> findPublicOrGlobal(@Param("activeOnly") boolean activeOnly);
}
