package org.parfait.prjmgr.frontend.client;

import java.util.List;

/** バックエンド API 呼び出し時のエラーを表す例外。 */
public class BackendApiException extends RuntimeException {

  private final int statusCode;
  private final List<String> details;

  /** HTTP ステータスコードとエラーメッセージを指定して例外を生成します。 */
  public BackendApiException(int statusCode, String message) {
    this(statusCode, message, List.of());
  }

  /** HTTP ステータスコード・エラーメッセージ・詳細リストを指定して例外を生成します。 */
  public BackendApiException(int statusCode, String message, List<String> details) {
    super(message);
    this.statusCode = statusCode;
    this.details = details != null ? List.copyOf(details) : List.of();
  }

  /**
   * バックエンドから返却された HTTP ステータスコードを取得します。
   *
   * @return HTTP ステータスコード
   */
  public int getStatusCode() {
    return statusCode;
  }

  /**
   * バックエンドから返却された個別エラー詳細一覧を取得します。
   *
   * @return エラー詳細リスト（ない場合は空リスト）
   */
  public List<String> getDetails() {
    return details;
  }
}
