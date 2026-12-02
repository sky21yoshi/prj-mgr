package org.parfait.prjmgr.backend.repository;

import java.util.Optional;
import org.parfait.prjmgr.backend.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Project} エンティティ用リポジトリ。 */
public interface ProjectRepository extends JpaRepository<Project, Long> {

  Optional<Project> findByIdentifier(String identifier);

  boolean existsByIdentifier(String identifier);
}
