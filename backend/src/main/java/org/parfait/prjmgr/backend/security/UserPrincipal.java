package org.parfait.prjmgr.backend.security;

import java.util.Collection;
import java.util.List;
import org.parfait.prjmgr.backend.entity.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** Spring Security 用の認証ユーザー情報。 */
public class UserPrincipal implements UserDetails {

  private final Long id;
  private final String username;
  private final String passwordHash;
  private final boolean admin;
  private final boolean active;
  private final Collection<? extends GrantedAuthority> authorities;

  /**
   * ユーザーエンティティから認証用プリンシパルを生成します。
   *
   * @param user ユーザーエンティティ
   */
  public UserPrincipal(User user) {
    this.id = user.getId();
    this.username = user.getUsername();
    this.passwordHash = user.getPasswordHash();
    this.admin = user.isAdmin();
    this.active = user.isActive();
    // RoleHierarchy を定義しない代わりに、管理者には ROLE_ADMIN と一般権限 ROLE_USER の両方を付与する
    this.authorities =
        user.isAdmin()
            ? List.of(
                new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_USER"))
            : List.of(new SimpleGrantedAuthority("ROLE_USER"));
  }

  /**
   * ユーザー ID を返します。
   *
   * @return ユーザー ID
   */
  public Long getId() {
    return id;
  }

  /**
   * 管理者権限を持つかどうかを返します。
   *
   * @return 管理者の場合は {@code true}
   */
  public boolean isAdmin() {
    return admin;
  }

  /**
   * ユーザーに付与された権限一覧を返します。
   *
   * @return 権限コレクション
   */
  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return authorities;
  }

  /**
   * BCrypt でハッシュ化されたパスワードを返します。
   *
   * @return ハッシュ済みパスワード
   */
  @Override
  public String getPassword() {
    return passwordHash;
  }

  /**
   * 認証に使用するユーザー名を返します。
   *
   * @return ユーザー名
   */
  @Override
  public String getUsername() {
    return username;
  }

  /**
   * アカウントが有効かどうかを返します。
   *
   * @return 有効な場合は {@code true}
   */
  @Override
  public boolean isEnabled() {
    return active;
  }
}
