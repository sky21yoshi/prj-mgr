package org.parfait.prjmgr.backend.repository;

import java.util.List;
import java.util.Optional;
import org.parfait.prjmgr.backend.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Role} エンティティ用リポジトリ。 */
public interface RoleRepository extends JpaRepository<Role, Long> {

  /** すべてのロールを表示順の昇順で取得します。 */
  List<Role> findAllByOrderByDisplayOrderAsc();

  /** ロール名に一致するロールを取得します。 */
  Optional<Role> findByName(String name);
}
