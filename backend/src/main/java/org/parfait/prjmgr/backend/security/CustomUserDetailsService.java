package org.parfait.prjmgr.backend.security;

import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** ユーザー名から認証ユーザー情報を読み込むサービス。 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

  private final UserRepository userRepository;
  private final MessageResolver messages;

  /**
   * 依存するリポジトリを受け取ってサービスを生成します（既存テスト互換）。
   *
   * @param userRepository ユーザーリポジトリ
   */
  public CustomUserDetailsService(UserRepository userRepository) {
    this(userRepository, MessageResolver.defaultInstance());
  }

  /**
   * 依存コンポーネントを受け取ってサービスを生成します。
   *
   * @param userRepository ユーザーリポジトリ
   * @param messages メッセージ解決ヘルパー
   */
  @Autowired
  public CustomUserDetailsService(UserRepository userRepository, MessageResolver messages) {
    this.userRepository = userRepository;
    this.messages = messages;
  }

  /**
   * ユーザー名に一致するユーザーを検索し、Spring Security 用の {@link UserPrincipal} として返します。
   *
   * @param username 検索対象のユーザー名
   * @return 認証ユーザー情報
   * @throws UsernameNotFoundException 該当ユーザーが存在しない場合
   */
  @Override
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    User user =
        userRepository
            .findByUsername(username)
            .orElseThrow(
                () ->
                    new UsernameNotFoundException(
                        messages.get("user.error.notFoundWithName", username)));
    // ドメインエンティティをそのまま認証オブジェクトにせず、UserPrincipal でラップして責務を分離する
    return new UserPrincipal(user);
  }
}
