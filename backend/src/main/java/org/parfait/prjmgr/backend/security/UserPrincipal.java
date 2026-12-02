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

  public UserPrincipal(User user) {
    this.id = user.getId();
    this.username = user.getUsername();
    this.passwordHash = user.getPasswordHash();
    this.admin = user.isAdmin();
    this.active = user.isActive();
    this.authorities =
        user.isAdmin()
            ? List.of(
                new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("ROLE_USER"))
            : List.of(new SimpleGrantedAuthority("ROLE_USER"));
  }

  public Long getId() {
    return id;
  }

  public boolean isAdmin() {
    return admin;
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return authorities;
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public String getUsername() {
    return username;
  }

  @Override
  public boolean isEnabled() {
    return active;
  }
}
