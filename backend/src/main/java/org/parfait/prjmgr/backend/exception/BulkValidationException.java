package org.parfait.prjmgr.backend.exception;

import java.util.List;

/** 一括編集・CSV インポート等の全件検証で複数エラー詳細を返却するための例外。 */
public class BulkValidationException extends RuntimeException {

  private final List<String> details;

  /**
   * メッセージとエラー詳細一覧を指定して例外を生成します。
   *
   * @param message 要約エラーメッセージ
   * @param details 個別のエラー詳細一覧
   */
  public BulkValidationException(String message, List<String> details) {
    super(message);
    this.details = details != null ? List.copyOf(details) : List.of();
  }

  /**
   * 個別のエラー詳細一覧を取得します。
   *
   * @return 不変のエラー詳細リスト
   */
  public List<String> getDetails() {
    return details;
  }
}
