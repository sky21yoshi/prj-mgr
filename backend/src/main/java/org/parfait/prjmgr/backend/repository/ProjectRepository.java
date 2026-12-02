package org.parfait.prjmgr.backend.repository;

import java.util.Optional;
import org.parfait.prjmgr.backend.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Project} エンティティ用リポジトリ。 */
public interface ProjectRepository extends JpaRepository<Project, Long> {

  /** 識別子に一致するプロジェクトを取得します。 */
  Optional<Project> findByIdentifier(String identifier);

  /** 指定された識別子のプロジェクトが存在するか判定します。 */
  boolean existsByIdentifier(String identifier);
}
