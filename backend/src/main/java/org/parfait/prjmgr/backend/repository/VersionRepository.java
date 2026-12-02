package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.Version;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Version} エンティティ用リポジトリ。 */
public interface VersionRepository extends JpaRepository<Version, Long> {

  /** 指定プロジェクト ID のバージョンを期限日・ID 昇順で取得します。 */
  List<Version> findByProjectIdOrderByDueDateAscIdAsc(Long projectId);

  /** 指定プロジェクト ID に同一名称のバージョンが存在するか判定します。 */
  boolean existsByProjectIdAndName(Long projectId, String name);
}
