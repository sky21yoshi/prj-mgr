package org.parfait.prjmgr.backend.repository;

import java.util.List;
import org.parfait.prjmgr.backend.entity.Role;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link Role} エンティティ用リポジトリ。 */
public interface RoleRepository extends JpaRepository<Role, Long> {

  List<Role> findAllByOrderByDisplayOrderAsc();
}
