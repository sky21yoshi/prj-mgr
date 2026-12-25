package org.parfait.prjmgr.frontend.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.parfait.prjmgr.frontend.client.BackendApiException;
import org.parfait.prjmgr.frontend.dto.ApiDtos.UserDto;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** フロントエンド全体の認証切れ・API エラーハンドリングを行うアドバイス。 */
@ControllerAdvice
public class FrontendExceptionHandler {

  private final SessionAuthHelper sessionAuthHelper;

  /**
   * コンストラクタ。
   *
   * @param sessionAuthHelper セッション認証ヘルパー
   */
  public FrontendExceptionHandler(SessionAuthHelper sessionAuthHelper) {
    this.sessionAuthHelper = sessionAuthHelper;
  }

  /**
   * 全画面共通ヘッダー表示向けに、セッションからログイン中ユーザー情報をモデルへ自動注入します。
   *
   * @param request HTTP リクエスト
   * @return ログイン中ユーザー情報、未ログイン時は {@code null}
   */
  @ModelAttribute("currentUser")
  public UserDto currentUser(HttpServletRequest request) {
    HttpSession session = request != null ? request.getSession(false) : null;
    return session != null ? sessionAuthHelper.getCurrentUser(session) : null;
  }

  /**
   * セッション未認証エラー発生時にセッション情報をクリアし、ログイン画面へリダイレクトします。
   *
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return ログイン画面へのリダイレクト先
   */
  @ExceptionHandler(UnauthorizedSessionException.class)
  public String handleUnauthorized(
      HttpServletRequest request, RedirectAttributes redirectAttributes) {
    // 残存している不完全なセッション属性とセッション自体を確実に破棄してからログインを促す
    clearAndInvalidateSession(request);
    redirectAttributes.addFlashAttribute("errorMessage", "ログインしてください。");
    return "redirect:/login";
  }

  /**
   * アップロードファイルサイズ超過エラー発生時に元の機能画面へエラー付きでリダイレクトします。
   *
   * @param ex ファイルサイズ超過例外
   * @param request HTTP リクエスト
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return リダイレクト先
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public String handleMaxUploadSize(
      MaxUploadSizeExceededException ex,
      HttpServletRequest request,
      RedirectAttributes redirectAttributes) {
    String uri = request != null ? request.getRequestURI() : "";
    if (uri.matches("^/issues/\\d+/attachments.*")) {
      String issueId = uri.split("/")[2];
      redirectAttributes.addFlashAttribute("errorMessage", "添付ファイルサイズは 10MB 以内にしてください。");
      return "redirect:/issues/" + issueId;
    }
    redirectAttributes.addFlashAttribute("errorMessage", "アップロード可能なファイルサイズ上限（5MB）を超えています。");
    return "redirect:/issues/import";
  }

  /**
   * バックエンド API からエラー応答が返された場合の共通ハンドリングを行います。
   *
   * @param ex バックエンド API 例外
   * @param session HTTP セッション
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return エラー種別に応じたリダイレクト先
   */
  @ExceptionHandler(BackendApiException.class)
  public String handleBackendError(
      BackendApiException ex, HttpServletRequest request, RedirectAttributes redirectAttributes) {
    if (ex.getStatusCode() == 401) {
      // JWT の有効期限切れや署名無効などで 401 が返った場合はセッションを破棄し、再ログインを促す
      clearAndInvalidateSession(request);
      redirectAttributes.addFlashAttribute("errorMessage", "セッションが切れました。再度ログインしてください。");
      return "redirect:/login";
    }
    redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
    return "redirect:/";
  }

  private void clearAndInvalidateSession(HttpServletRequest request) {
    HttpSession session = request != null ? request.getSession(false) : null;
    if (session == null) {
      return;
    }
    sessionAuthHelper.clear(session);
    try {
      session.invalidate();
    } catch (IllegalStateException ignored) {
      // すでに無効化済みの場合はそのまま続行する
    }
  }

  /**
   * バックエンドへの接続失敗・タイムアウト発生時にエラーメッセージ付きでトップページへリダイレクトします。
   *
   * @param ex リソースアクセス例外
   * @param redirectAttributes リダイレクト先へ引き継ぐフラッシュ属性
   * @return トップページへのリダイレクト先
   */
  @ExceptionHandler(ResourceAccessException.class)
  public String handleResourceAccess(
      ResourceAccessException ex, RedirectAttributes redirectAttributes) {
    redirectAttributes.addFlashAttribute(
        "errorMessage", "バックエンドサーバーに接続できませんでした。しばらくしてから再度お試しください。");
    return "redirect:/";
  }
}
