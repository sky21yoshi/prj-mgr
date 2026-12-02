package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.Priority;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Priority} エンティティ用リポジトリ。 */
public interface PriorityRepository extends JpaRepository<Priority, Long> {

  /** すべての優先度を表示順の昇順で取得します。 */
  List<Priority> findAllByOrderByDisplayOrderAsc();
}
