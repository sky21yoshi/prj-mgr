package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AddProjectRoleRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ChangePasswordRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UpdateProfileRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserProfileResponseDto;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** ログイン中ユーザー自身のユーザー情報変更画面を担当するコントローラ。 */
@Controller
@RequestMapping("/profile")
public class ProfileController {

  private static final Logger log = LoggerFactory.getLogger(ProfileController.class);

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param apiClient バックエンド API クライアント
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public ProfileController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * ユーザー情報変更画面を表示します。
   *
   * @param session HTTP セッション
   * @param model 画面テンプレートへ渡すモデル
   * @return ユーザー情報変更画面テンプレート名
   */
  @GetMapping
  public String editForm(HttpSession session, Model model) {
    String token = sessionAuthHelper.requireToken(session);
    UserProfileResponseDto profile = apiClient.getUserProfile(token);
    // 最新のユーザー情報でセッション上の表示情報も同期する
    sessionAuthHelper.updateCurrentUser(session, profile.user());
    model.addAttribute("currentUser", profile.user());
    model.addAttribute("profile", profile);
    return "profile/edit";
  }

  /**
   * ユーザー自身の基本情報およびシステム権限（降格のみ）を更新します。
   *
   * @param displayName 表示名
   * @param email メールアドレス
   * @param language 言語設定
   * @param admin システム管理者フラグ（任意）
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return ユーザー情報変更画面へのリダイレクト先
   */
  @PostMapping
  public String updateProfile(
      @RequestParam String displayName,
      @RequestParam String email,
      @RequestParam String language,
      @RequestParam(required = false) Boolean admin,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      UserDto updated =
          apiClient.updateProfile(
              token, new UpdateProfileRequest(displayName, email, language, admin));
      sessionAuthHelper.updateCurrentUser(session, updated);
      String resolvedLang = updated != null ? updated.language() : language;
      LocaleContextHolder.setLocale(MessageResolver.localeForLanguage(resolvedLang));
      log.info("ユーザー情報を更新しました: userId={}", updated != null ? updated.id() : null);
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msgForLanguage(resolvedLang, "profile.msg.updated"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/profile";
  }

  /**
   * ユーザー自身のパスワードを変更します。変更後も現在のセッションを維持します。
   *
   * @param currentPassword 現在のパスワード
   * @param newPassword 新しいパスワード
   * @param confirmPassword 確認用パスワード
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return ユーザー情報変更画面へのリダイレクト先
   */
  @PostMapping("/password")
  public String changePassword(
      @RequestParam String currentPassword,
      @RequestParam String newPassword,
      @RequestParam String confirmPassword,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.changePassword(
          token, new ChangePasswordRequest(currentPassword, newPassword, confirmPassword));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("profile.msg.passwordChanged"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/profile";
  }

  /**
   * 参加プロジェクトに対して下位または同等のロールを追加します。
   *
   * @param projectId 対象プロジェクト ID
   * @param roleId 追加するロール ID
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return ユーザー情報変更画面へのリダイレクト先
   */
  @PostMapping("/projects/{projectId}/roles")
  public String addProjectRole(
      @PathVariable Long projectId,
      @RequestParam Long roleId,
      HttpSession session,
      RedirectAttributes redirectAttributes) {
    String token = sessionAuthHelper.requireToken(session);
    try {
      apiClient.addMyProjectRole(token, projectId, new AddProjectRoleRequest(roleId));
      redirectAttributes.addFlashAttribute(
          "successMessage", MessageResolver.msg("profile.msg.roleAdded"));
    } catch (BackendApiException ex) {
      redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    }
    return "redirect:/profile";
  }
}
