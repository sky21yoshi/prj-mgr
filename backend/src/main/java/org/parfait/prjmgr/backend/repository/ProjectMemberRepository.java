package org.parfait.prjmgr.backend.repository;

import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.entity.ProjectMember;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link ProjectMember} エンティティ用リポジトリ。 */
public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

  /** 指定プロジェクト ID のメンバー一覧を取得します。 */
  List<ProjectMember> findByProjectId(Long projectId);

  /** 指定プロジェクト ID とユーザー ID に一致するメンバーを取得します。 */
  Optional<ProjectMember> findByProjectIdAndUserId(Long projectId, Long userId);

  /** 指定ユーザーが指定プロジェクトのメンバーであるかを判定します。 */
  boolean existsByProjectIdAndUserId(Long projectId, Long userId);

  /** 指定ユーザー ID が所属するプロジェクトメンバー一覧を取得します。 */
  List<ProjectMember> findByUserId(Long userId);
}
