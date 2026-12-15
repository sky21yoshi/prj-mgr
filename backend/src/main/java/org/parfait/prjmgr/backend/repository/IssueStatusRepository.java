package org.parfait.prjmgr.backend.repository;

import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.entity.IssueStatus;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link IssueStatus} エンティティ用リポジトリ。 */
public interface IssueStatusRepository extends JpaRepository<IssueStatus, Long> {

  /** すべてのチケットステータスを表示順の昇順で取得します。 */
  List<IssueStatus> findAllByOrderByDisplayOrderAsc();

  /**
   * ステータス名称でチケットステータスを取得します。
   *
   * @param name ステータス名称（例: {@code "新規"}, {@code "進行中"}, {@code "完了"}）
   * @return 該当するチケットステータス
   */
  Optional<IssueStatus> findByName(String name);
}
