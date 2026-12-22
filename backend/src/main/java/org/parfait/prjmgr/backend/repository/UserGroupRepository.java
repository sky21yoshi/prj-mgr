package org.parfait.prjmgr.backend.repository;

import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.entity.UserGroup;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link UserGroup} エンティティ用リポジトリ。 */
public interface UserGroupRepository extends JpaRepository<UserGroup, Long> {

  /** 指定されたグループ名のユーザーグループが存在するか判定します。 */
  boolean existsByName(String name);

  /** 全ユーザーグループを名称昇順・ID 昇順で取得します。 */
  List<UserGroup> findAllByOrderByNameAscIdAsc();

  /** 指定されたグループ名のユーザーグループを検索します。 */
  Optional<UserGroup> findByName(String name);
}
