package org.parfait.prjmgr.backend.controller;

import jakarta.validation.Valid;
import org.parfait.prjmgr.backend.dto.AuthResponse;
import org.parfait.prjmgr.backend.dto.LoginRequest;
import org.parfait.prjmgr.backend.dto.RegisterRequest;
import org.parfait.prjmgr.backend.dto.UserResponse;
import org.parfait.prjmgr.backend.security.UserPrincipal;
import org.parfait.prjmgr.backend.service.AuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** ユーザー認証・登録・ログインユーザー情報取得用エンドポイント。 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  /**
   * 新規ユーザーを登録し、認証トークンを返却します。
   *
   * @param request ユーザー登録リクエスト
   * @return 発行された認証情報を含むレスポンス
   */
  @PostMapping("/register")
  public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
  }

  /**
   * ユーザー認証を行い、認証トークンを返却します。
   *
   * @param request ログインリクエスト
   * @return 発行された認証情報を含むレスポンス
   */
  @PostMapping("/login")
  public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
    return ResponseEntity.ok(authService.login(request));
  }

  /**
   * ログイン中ユーザーの情報を取得します。
   *
   * @param principal 認証済みユーザー情報
   * @return ログインユーザー情報のレスポンス
   */
  @GetMapping("/me")
  public ResponseEntity<UserResponse> me(@AuthenticationPrincipal UserPrincipal principal) {
    return ResponseEntity.ok(authService.getUserById(principal.getId()));
  }
}
