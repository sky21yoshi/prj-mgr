package org.parfait.prjmgr.frontend.controller;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.client.BackendApiClient;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.AuthResponse;
import org.parfait.prjmgr.frontend.dto.ApiDtos.LoginRequest;
import org.parfait.prjmgr.frontend.dto.ApiDtos.RegisterRequest;
import org.parfait.prjmgr.frontend.web.SessionAuthHelper;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** ログイン・新規登録・ログアウト画面を担当するコントローラ。 */
@Controller
public class AuthController {

  private final BackendApiClient apiClient;
  private final SessionAuthHelper sessionAuthHelper;

  public AuthController(BackendApiClient apiClient, SessionAuthHelper sessionAuthHelper) {
    this.apiClient = apiClient;
    this.sessionAuthHelper = sessionAuthHelper;
  }

  @GetMapping("/login")
  public String loginForm(HttpSession session, Model model) {
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    return "auth/login";
  }

  @PostMapping("/login")
  public String login(
      @RequestParam String username,
      @RequestParam String password,
      HttpSession session,
      Model model,
      RedirectAttributes redirectAttributes) {
    try {
      AuthResponse auth = apiClient.login(new LoginRequest(username, password));
      sessionAuthHelper.saveAuth(session, auth);
      redirectAttributes.addFlashAttribute("successMessage", "ログインしました。");
      return "redirect:/";
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      model.addAttribute("username", username);
      return "auth/login";
    }
  }

  @GetMapping("/register")
  public String registerForm(HttpSession session, Model model) {
    model.addAttribute("currentUser", sessionAuthHelper.getCurrentUser(session));
    return "auth/register";
  }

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
      redirectAttributes.addFlashAttribute("successMessage", "ユーザー登録が完了しました。");
      return "redirect:/";
    } catch (BackendApiException ex) {
      model.addAttribute("errorMessage", ex.getMessage());
      model.addAttribute("username", username);
      model.addAttribute("email", email);
      model.addAttribute("displayName", displayName);
      return "auth/register";
    }
  }

  @PostMapping("/logout")
  public String logout(HttpSession session, RedirectAttributes redirectAttributes) {
    sessionAuthHelper.clear(session);
    redirectAttributes.addFlashAttribute("successMessage", "ログアウトしました。");
    return "redirect:/login";
  }
}
