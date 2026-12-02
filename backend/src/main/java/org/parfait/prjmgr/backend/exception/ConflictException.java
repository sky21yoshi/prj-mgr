package org.parfait.prjmgr.backend.exception;

/** 一意制約違反などリソースの競合が発生した場合に送出される例外。 */
public class ConflictException extends RuntimeException {

  /**
   * 指定されたエラーメッセージで {@code ConflictException} を生成します。
   *
   * @param message エラーメッセージ
   */
  public ConflictException(String message) {
    super(message);
  }
}
