package org.parfait.prjmgr.frontend.web;

/** セッションに有効な認証トークンが存在しない場合に送出される例外。 */
public class UnauthorizedSessionException extends RuntimeException {

  /** デフォルトの認証要求メッセージで例外を生成します。 */
  public UnauthorizedSessionException() {
    super(MessageResolver.msg("auth.msg.loginRequired"));
  }
}
