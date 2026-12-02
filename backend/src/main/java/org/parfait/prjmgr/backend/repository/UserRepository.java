package org.parfait.prjmgr.backend.repository;

import java.util.Optional;
import org.parfait.prjmgr.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link User} エンティティ用リポジトリ。 */
public interface UserRepository extends JpaRepository<User, Long> {

  Optional<User> findByUsername(String username);

  Optional<User> findByEmail(String email);

  boolean existsByUsername(String username);

  boolean existsByEmail(String email);
}
