package org.parfait.prjmgr.frontend.web;

/** セッションに有効な認証トークンが存在しない場合に送出される例外。 */
public class UnauthorizedSessionException extends RuntimeException {

  public UnauthorizedSessionException() {
    super("ログインが必要です");
  }
}
