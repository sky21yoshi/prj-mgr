package org.parfait.prjmgr.backend.exception;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/** アプリケーション全体の例外を統一的な JSON レスポンスへ変換するハンドラ。 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  /**
   * リソース未検出例外を HTTP 404 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return 404 エラーレスポンス
   */
  @ExceptionHandler(ResourceNotFoundException.class)
  public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
    return build(HttpStatus.NOT_FOUND, ex.getMessage(), List.of());
  }

  /**
   * リソース競合例外を HTTP 409 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return 409 エラーレスポンス
   */
  @ExceptionHandler(ConflictException.class)
  public ResponseEntity<ErrorResponse> handleConflict(ConflictException ex) {
    return build(HttpStatus.CONFLICT, ex.getMessage(), List.of());
  }

  /**
   * 一括検証エラー例外を HTTP 400 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return エラー詳細一覧を含む 400 エラーレスポンス
   */
  @ExceptionHandler(BulkValidationException.class)
  public ResponseEntity<ErrorResponse> handleBulkValidation(BulkValidationException ex) {
    return build(HttpStatus.BAD_REQUEST, ex.getMessage(), ex.getDetails());
  }

  /**
   * 不正引数例外を HTTP 400 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return 400 エラーレスポンス
   */
  @ExceptionHandler(IllegalArgumentException.class)
  public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException ex) {
    return build(HttpStatus.BAD_REQUEST, ex.getMessage(), List.of());
  }

  /**
   * 認証情報不一致例外を HTTP 401 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return 401 エラーレスポンス
   */
  @ExceptionHandler(BadCredentialsException.class)
  public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex) {
    // ユーザーの存在有無を推測されないよう、ユーザー名・パスワードどちらの誤りでも同一メッセージを返す
    return build(HttpStatus.UNAUTHORIZED, "ユーザー名またはパスワードが違います。", List.of());
  }

  /**
   * アクセス拒否例外を HTTP 403 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return 403 エラーレスポンス
   */
  @ExceptionHandler(AccessDeniedException.class)
  public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
    // 認証済みユーザーの権限不足（@PreAuthorize 等）を 403 として返却する（未認証の 401 は SecurityConfig 側で処理）
    return build(HttpStatus.FORBIDDEN, "アクセス権限がありません", List.of());
  }

  /**
   * リクエストボディのバリデーション例外を HTTP 400 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return フィールドごとのエラー詳細を含む 400 エラーレスポンス
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
    List<String> details =
        ex.getBindingResult().getFieldErrors().stream()
            .map(err -> err.getField() + ": " + err.getDefaultMessage())
            .toList();
    return build(HttpStatus.BAD_REQUEST, "入力内容に誤りがあります", details);
  }

  /**
   * マルチパートファイルサイズ上限超過例外を HTTP 400 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return 400 エラーレスポンス
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
    return build(HttpStatus.BAD_REQUEST, "アップロード可能なファイルサイズ上限（10MB）を超えています", List.of());
  }

  /**
   * 指定されたステータスとメッセージから共通エラーレスポンスを構築します。
   *
   * @param status HTTP ステータス
   * @param message エラーメッセージ
   * @param details 詳細メッセージ一覧
   * @return 構築された {@link ResponseEntity}
   */
  private ResponseEntity<ErrorResponse> build(
      HttpStatus status, String message, List<String> details) {
    ErrorResponse body =
        new ErrorResponse(
            status.value(), status.getReasonPhrase(), message, details, OffsetDateTime.now());
    return ResponseEntity.status(status).body(body);
  }
}
