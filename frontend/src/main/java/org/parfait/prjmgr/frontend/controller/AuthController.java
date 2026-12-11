package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.HealthStatusDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.LoginRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RegisterRequest;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** ログイン・新規登録・ログアウト画面を担当するコントローラ。 */
@Controller
public class AuthController {

  private static final Logger log = LoggerFactory.getLogger(AuthController.class);

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public AuthController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * ログイン画面を表示します。
   *
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return ログイン画面テンプレート名
   */
  @GetMapping("/login")
  public String loginForm(HttpSession session, Model model) {
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("hasUsers", resolveHasUsers());
    return "auth/login";
  }

  /**
   * バックエンドへログイン認証を要求し、成功時はセッションへ認証情報を保存してトップページへ遷移します。
   *
   * @param username ユーザー名
   * @param password パスワード
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return 遷移先ビューまたはリダイレクト先
   */
  @PostMapping("/login")
  public String login(
      @RequestParam String username,
      @RequestParam String password,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    try {
      AuthResponse auth = apiClient.login(new LoginRequest(username, password));
      // 発行された JWT とユーザー情報をサーバー側 HttpSession に保持する
      sessionAuthHelper.saveAuth(session, auth);
      log.info("ログイン成功: username={}", username);
      redirectAttributes.addFlashAttribute("successMessage", "ログインしました。");
      return "redirect:/";
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      // パスワードは保持せず、ユーザー名のみ再表示用に引き継ぐ
      model.addAttribute("username", username);
      model.addAttribute("hasUsers", resolveHasUsers());
      return "auth/login";
    }
  }

  /**
   * 新規ユーザー登録画面を表示します。
   *
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return 新規登録画面テンプレート名
   */
  @GetMapping("/register")
  public String registerForm(HttpSession session, Model model) {
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    model.addAttribute("hasUsers", resolveHasUsers());
    return "auth/register";
  }

  /**
   * 新規ユーザー登録を行い、自動ログイン状態でトップページへ遷移します。
   *
   * @param username ユーザー名
   * @param email メールアドレス
   * @param password パスワード
   * @param displayName 表示名
   * @param language 表示言語（既定値: {@code ja}）
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return 遷移先ビューまたはリダイレクト先
   */
  @PostMapping("/register")
  public String register(
      @RequestParam String username,
      @RequestParam String email,
      @RequestParam String password,
      @RequestParam String displayName,
      @RequestParam(defaultValue = "ja") String language,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    try {
      AuthResponse auth =
          apiClient.register(new RegisterRequest(username, email, password, displayName, language));
      sessionAuthHelper.saveAuth(session, auth);
      boolean isAdmin = auth.user() != null && auth.user().admin();
      log.info("新規ユーザー登録完了: username={}, admin={}", username, isAdmin);
      redirectAttributes.addFlashAttribute(
          "successMessage", isAdmin ? "システム管理者としてユーザー登録が完了しました。" : "ユーザー登録が完了しました。");
      return "redirect:/";
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      model.addAttribute("username", username);
      model.addAttribute("email", email);
      model.addAttribute("displayName", displayName);
      model.addAttribute("hasUsers", resolveHasUsers());
      return "auth/register";
    }
  }

  private boolean resolveHasUsers() {
    HealthStatusDto health = apiClient.getHealthStatus();
    return health == null || health.hasUsers();
  }

  /**
   * セッション内の認証情報を破棄してログアウトし、ログイン画面へリダイレクトします。
   *
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return ログイン画面へのリダイレクト先
   */
  @PostMapping("/logout")
  public String logout(HttpSession session, RedirectAttributes redirectAttributes) {
    var user = sessionAuthHelper.getCurrentUser(session);
    // バックエンドはステートレス JWT のため、フロントエンドのセッション破棄のみでログアウトが完結する
    sessionAuthHelper.clear(session);
    if (user != null) {
      log.info("ログアウト: username={}", user.username());
    }
    redirectAttributes.addFlashAttribute("successMessage", "ログアウトしました。");
    return "redirect:/login";
  }
}
