package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.Version;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Version} エンティティ用リポジトリ。 */
public interface VersionRepository extends JpaRepository<Version, Long> {

  List<Version> findByProjectIdOrderByDueDateAscIdAsc(Long projectId);

  boolean existsByProjectIdAndName(Long projectId, String name);
}
