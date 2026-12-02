package org.parfait.prjmgr.backend.exception;

/** 指定されたリソースが見つからない場合に送出される例外。 */
public class ResourceNotFoundException extends RuntimeException {

  /**
   * 指定されたエラーメッセージで {@code ResourceNotFoundException} を生成します。
   *
   * @param message エラーメッセージ
   */
  public ResourceNotFoundException(String message) {
    super(message);
  }
}
