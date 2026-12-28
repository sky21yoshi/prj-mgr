package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.PasswordResetResponseDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** システム管理者向けのユーザー管理およびパスワード初期化画面を担当するコントローラ。 */
@Controller
@RequestMapping("/admin/users")
public class AdminUserController {

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public AdminUserController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * 管理者向けのユーザー一覧画面を表示します。
   *
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return ユーザー管理画面テンプレート名、または非管理者時のリダイレクト先
   */
  @GetMapping
  public String list(HttpSession session, Model model, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
    if (currentUser == null || !currentUser.admin()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.error.required"));
      return "redirect:/";
    }
    model.addAttribute("currentUser", currentUser);
    model.addAttribute("users", apiClient.listUsers(token));
    return "admin/users";
  }

  /**
   * 指定ユーザーのパスワードを初期化し、一度限りの一時パスワードを Flash 属性で表示します。
   *
   * @param id 初期化対象ユーザー ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @PostMapping("/{id}/reset-password")
  public String resetPassword(
      @PathVariable Long id, HttpSession session, RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    UserDto currentUser = sessionAuthHelper.getCurrentUser(session);
    if (currentUser == null || !currentUser.admin()) {
      redirectAttributes.addFlashAttribute(
          "errorMessage", MessageResolver.msg("admin.error.required"));
      return "redirect:/";
    }
    try {
      PasswordResetResponseDto result = apiClient.resetUserPassword(token, id);
      // PRG パターンにより Flash 属性へ格納することで、リロードや画面遷移後の再表示を防ぐ
      redirectAttributes.addFlashAttribute("resetResult", result);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("admin.user.msg.passwordReset", result.username()));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/admin/users";
  }
}
