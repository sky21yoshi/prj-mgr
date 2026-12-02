package org.parfait.prjmgr.frontend.client;

/** バックエンド API 呼び出し時のエラーを表す例外。 */
public class BackendApiException extends RuntimeException {

  private final int statusCode;

  public BackendApiException(int statusCode, String message) {
    super(message);
    this.statusCode = statusCode;
  }

  public int getStatusCode() {
    return statusCode;
  }
}
