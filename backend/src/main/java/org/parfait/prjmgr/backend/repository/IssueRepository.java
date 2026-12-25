package org.parfait.prjmgr.backend.repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.parfait.prjmgr.backend.entity.Issue;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

  /**
   * 指定されたチケット ID 群のうち、1 件以上の子チケットを持つ親チケット ID 一覧を一括取得します。
   *
   * @param parentIds 判定対象のチケット ID 群
   * @return 子チケットを持つ親チケット ID 一覧
   */
  @Query("SELECT DISTINCT i.parent.id FROM Issue i WHERE i.parent.id IN :parentIds")
  List<Long> findParentIdsWithChildren(@Param("parentIds") Collection<Long> parentIds);

  /**
   * 指定された担当グループ ID を参照する全チケットの担当グループを解除（{@code null} 化）します。
   *
   * @param groupId 解除対象のグループ ID
   */
  @Modifying(clearAutomatically = true, flushAutomatically = true)
  @Query("UPDATE Issue i SET i.assigneeGroup = null WHERE i.assigneeGroup.id = :groupId")
  void clearAssigneeGroupByGroupId(@Param("groupId") Long groupId);

  /**
   * 指定プロジェクト群・期間内で起票されたチケットを作成日時降順で取得します。
   *
   * @param projectIds 対象プロジェクト ID 群
   * @param from 開始日時（以上）
   * @param to 終了日時（未満）
   * @param pageable 取得件数制限
   * @return チケット一覧
   */
  @Query(
      "SELECT i FROM Issue i"
          + " JOIN FETCH i.project"
          + " JOIN FETCH i.author"
          + " WHERE i.project.id IN :projectIds"
          + " AND i.createdAt >= :from AND i.createdAt < :to"
          + " ORDER BY i.createdAt DESC, i.id DESC")
  List<Issue> findRecentCreatedByProjectIds(
      @Param("projectIds") Collection<Long> projectIds,
      @Param("from") OffsetDateTime from,
      @Param("to") OffsetDateTime to,
      Pageable pageable);

  /**
   * 予実比較レポート向けに、対象プロジェクト群のチケットを関連エンティティごと一括取得します（N+1 回避）。
   *
   * @param projectIds 対象プロジェクト ID 群
   * @return 関連エンティティ読み込み済みのチケット一覧
   */
  @Query(
      "SELECT i FROM Issue i"
          + " JOIN FETCH i.project"
          + " JOIN FETCH i.tracker"
          + " JOIN FETCH i.status"
          + " LEFT JOIN FETCH i.version"
          + " LEFT JOIN FETCH i.parent"
          + " WHERE i.project.id IN :projectIds")
  List<Issue> findByProjectIdsForBudgetReport(@Param("projectIds") Collection<Long> projectIds);

  /**
   * 一括編集画面向けに、指定チケット ID 群を関連エンティティごと一括取得します。
   *
   * @param ids 取得対象のチケット ID 群
   * @return チケット一覧
   */
  @Query(
      "SELECT i FROM Issue i"
          + " JOIN FETCH i.project"
          + " JOIN FETCH i.tracker"
          + " JOIN FETCH i.status"
          + " JOIN FETCH i.priority"
          + " JOIN FETCH i.author"
          + " LEFT JOIN FETCH i.assignee"
          + " LEFT JOIN FETCH i.assigneeGroup"
          + " LEFT JOIN FETCH i.version"
          + " LEFT JOIN FETCH i.parent"
          + " WHERE i.id IN :ids")
  List<Issue> findAllByIdInWithDetails(@Param("ids") Collection<Long> ids);
}
