package org.parfait.prjmgr.backend.service;

import org.parfait.prjmgr.backend.dto.AuthResponse;
import org.parfait.prjmgr.backend.dto.LoginRequest;
import org.parfait.prjmgr.backend.dto.RegisterRequest;
import org.parfait.prjmgr.backend.dto.UserResponse;
import org.parfait.prjmgr.backend.entity.User;
import org.parfait.prjmgr.backend.exception.ConflictException;
import org.parfait.prjmgr.backend.exception.ResourceNotFoundException;
import org.parfait.prjmgr.backend.repository.UserRepository;
import org.parfait.prjmgr.backend.security.JwtTokenProvider;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 認証・ユーザー登録に関するビジネスロジックを提供するサービス。 */
@Service
public class AuthService {

  private static final Logger log = LoggerFactory.getLogger(AuthService.class);

  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final AuthenticationManager authenticationManager;
  private final JwtTokenProvider jwtTokenProvider;
  private final TransactionTemplate transactionTemplate;
  private final Object registrationLock = new Object();

  public AuthService(
      UserRepository userRepository,
      PasswordEncoder passwordEncoder,
      AuthenticationManager authenticationManager,
      JwtTokenProvider jwtTokenProvider,
      PlatformTransactionManager transactionManager) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.authenticationManager = authenticationManager;
    this.jwtTokenProvider = jwtTokenProvider;
    this.transactionTemplate = new TransactionTemplate(transactionManager);
  }

  /**
   * 新規ユーザーを登録し、認証トークンを発行します。
   *
   * <p>登録済みユーザー数が 0 件の状態で最初に確定した 1 名のみ自動的にシステム管理者として登録します。
   * 同時登録競合による複数管理者付与を防ぐため、排他ロックの内側でトランザクションを完結させます。
   *
   * @param request 登録リクエスト
   * @return 認証レスポンス
   */
  public AuthResponse register(RegisterRequest request) {
    synchronized (registrationLock) {
      return transactionTemplate.execute(status -> registerInternal(request));
    }
  }

  private AuthResponse registerInternal(RegisterRequest request) {
    // ユーザー名とメールアドレスの重複を事前に検証する
    if (userRepository.existsByUsername(request.username())) {
      throw new ConflictException(
          MessageResolver.msg("auth.error.usernameExists", request.username()));
    }
    if (userRepository.existsByEmail(request.email())) {
      throw new ConflictException(MessageResolver.msg("auth.error.emailExists", request.email()));
    }

    // 有効・無効を問わず登録済みユーザー数が 0 件の場合のみシステム管理者として登録する
    boolean initialAdmin = userRepository.count() == 0;

    User user = new User();
    user.setUsername(request.username());
    user.setEmail(request.email());
    user.setPasswordHash(passwordEncoder.encode(request.password()));
    user.setDisplayName(request.displayName());
    // 言語指定が未設定または空白の場合はデフォルトの日本語 ("ja") を設定する
    user.setLanguage(
        request.language() != null && !request.language().isBlank() ? request.language() : "ja");
    user.setAdmin(initialAdmin);
    User saved = userRepository.saveAndFlush(user);

    UserPrincipal principal = new UserPrincipal(saved);
    String token = jwtTokenProvider.generateToken(principal);
    log.info(
        "新規ユーザーを登録しました: userId={}, username={}, admin={}",
        saved.getId(),
        saved.getUsername(),
        saved.isAdmin());
    return new AuthResponse(token, "Bearer", UserResponse.from(saved));
  }

  /**
   * ユーザー名・パスワードで認証し、認証トークンを発行します。
   *
   * @param request ログインリクエスト
   * @return 認証レスポンス
   */
  @Transactional(readOnly = true)
  public AuthResponse login(LoginRequest request) {
    Authentication authentication =
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.username(), request.password()));
    UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
    User user =
        userRepository
            .findById(principal.getId())
            .orElseThrow(
                () -> new ResourceNotFoundException(MessageResolver.msg("user.error.notFound")));
    String token = jwtTokenProvider.generateToken(principal);
    log.info("ユーザーがログインしました: userId={}, username={}", user.getId(), user.getUsername());
    return new AuthResponse(token, "Bearer", UserResponse.from(user));
  }

  /**
   * ユーザーIDからユーザー情報を取得します。
   *
   * @param userId ユーザーID
   * @return ユーザー情報
   */
  @Transactional(readOnly = true)
  public UserResponse getUserById(Long userId) {
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(
                () ->
                    new ResourceNotFoundException(
                        MessageResolver.msg("user.error.notFoundById", userId)));
    return UserResponse.from(user);
  }
}
