package org.parfait.prjmgr.frontend.web;

import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** フロントエンド全体の認証切れ・API エラーハンドリングを行うアドバイス。 */
@ControllerAdvice
public class FrontendExceptionHandler {

  private final SessionAuthHelper sessionAuthHelper;

  public FrontendExceptionHandler(SessionAuthHelper sessionAuthHelper) {
    this.sessionAuthHelper = sessionAuthHelper;
  }

  @ExceptionHandler(UnauthorizedSessionException.class)
  public String handleUnauthorized(HttpSession session, RedirectAttributes redirectAttributes) {
    sessionAuthHelper.clear(session);
    redirectAttributes.addFlashAttribute("errorMessage", "ログインしてください。");
    return "redirect:/login";
  }

  @ExceptionHandler(BackendApiException.class)
  public String handleBackendError(
      BackendApiException ex, HttpSession session, RedirectAttributes redirectAttributes) {
    if (ex.getStatusCode() == 401) {
      sessionAuthHelper.clear(session);
      redirectAttributes.addFlashAttribute("errorMessage", "セッションが切れました。再度ログインしてください。");
      return "redirect:/login";
    }
    redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    return "redirect:/";
  }
}
