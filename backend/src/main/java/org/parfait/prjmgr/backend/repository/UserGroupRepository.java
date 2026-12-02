package org.parfait.prjmgr.backend.repository;

import org.parfait.prjmgr.backend.entity.UserGroup;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link UserGroup} エンティティ用リポジトリ。 */
public interface UserGroupRepository extends JpaRepository<UserGroup, Long> {

  /** 指定されたグループ名のユーザーグループが存在するか判定します。 */
  boolean existsByName(String name);
}
