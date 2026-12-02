package org.parfait.prjmgr.frontend.client;

/** バックエンド API 呼び出し時のエラーを表す例外。 */
public class BackendApiException extends RuntimeException {

  private final int statusCode;

  /** HTTP ステータスコードとエラーメッセージを指定して例外を生成します。 */
  public BackendApiException(int statusCode, String message) {
    super(message);
    this.statusCode = statusCode;
  }

  /**
   * バックエンドから返却された HTTP ステータスコードを取得します。
   *
   * @return HTTP ステータスコード
   */
  public int getStatusCode() {
    return statusCode;
  }
}
