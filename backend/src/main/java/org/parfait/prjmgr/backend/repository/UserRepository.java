package org.parfait.prjmgr.backend.repository;

import java.util.Optional;
import org.parfait.prjmgr.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

/** {@link User} エンティティ用リポジトリ。 */
public interface UserRepository extends JpaRepository<User, Long> {

  /** ユーザー名に一致するユーザーを取得します。 */
  Optional<User> findByUsername(String username);

  /** メールアドレスに一致するユーザーを取得します。 */
  Optional<User> findByEmail(String email);

  /** 指定されたユーザー名のユーザーが存在するか判定します。 */
  boolean existsByUsername(String username);

  /** 指定されたメールアドレスのユーザーが存在するか判定します。 */
  boolean existsByEmail(String email);

  /** 有効なシステム管理者の件数を返します。 */
  long countByAdminTrueAndActiveTrue();
}
