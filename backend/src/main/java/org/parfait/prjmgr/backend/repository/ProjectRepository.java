package org.parfait.prjmgr.backend.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** {@link Project} エンティティ用リポジトリ。 */
public interface ProjectRepository extends JpaRepository<Project, Long> {

  /** 識別子に一致するプロジェクトを取得します。 */
  Optional<Project> findByIdentifier(String identifier);

  /** 指定された識別子のプロジェクトが存在するか判定します。 */
  boolean existsByIdentifier(String identifier);

  /** 全プロジェクト ID を昇順で軽量取得します（管理者向け権限解決用）。 */
  @Query("SELECT p.id FROM Project p ORDER BY p.id ASC")
  List<Long> findAllIds();

  /** 公開プロジェクトのみを ID 昇順で取得します（非メンバー向け閲覧可能プロジェクト解決用）。 */
  List<Project> findByPublicProjectTrueOrderByIdAsc();

  /** 公開プロジェクトまたは指定メンバー所属プロジェクトを ID 昇順で取得します。 */
  @Query(
      "SELECT p FROM Project p WHERE p.publicProject = true OR p.id IN :memberProjectIds"
          + " ORDER BY p.id ASC")
  List<Project> findAccessibleProjects(
      @Param("memberProjectIds") Collection<Long> memberProjectIds);
}
