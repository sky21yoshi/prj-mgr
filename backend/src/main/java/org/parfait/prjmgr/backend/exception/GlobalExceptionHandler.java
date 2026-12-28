package org.parfait.prjmgr.backend.exception;

import java.time.OffsetDateTime;
import java.util.List;
import org.parfait.prjmgr.backend.util.MessageResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/** アプリケーション全体の例外を統一的な JSON レスポンスへ変換するハンドラ。 */
@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  private final MessageResolver messages;

  /**
   * コンストラクタ。
   *
   * @param messageSource Spring 管理の {@link MessageSource}
   */
  public GlobalExceptionHandler(MessageSource messageSource) {
    this.messages = MessageResolver.of(messageSource);
  }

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
    return build(HttpStatus.UNAUTHORIZED, messages.get("error.auth.badCredentials"), List.of());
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
    return build(HttpStatus.FORBIDDEN, messages.get("error.auth.accessDenied"), List.of());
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
    return build(HttpStatus.BAD_REQUEST, messages.get("error.validation.failed"), details);
  }

  /**
   * マルチパートファイルサイズ上限超過例外を HTTP 400 レスポンスへ変換します。
   *
   * @param ex 発生した例外
   * @return 400 エラーレスポンス
   */
  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException ex) {
    return build(HttpStatus.BAD_REQUEST, messages.get("error.upload.maxSize"), List.of());
  }

  /** リクエスト JSON の構文不正・型変換失敗を HTTP 400 レスポンスへ変換します。 */
  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException ex) {
    return build(HttpStatus.BAD_REQUEST, messages.get("error.request.notReadable"), List.of());
  }

  /** パス・クエリパラメータの型不一致を HTTP 400 レスポンスへ変換します。 */
  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
    return build(
        HttpStatus.BAD_REQUEST,
        messages.get("error.request.typeMismatch", ex.getName()),
        List.of());
  }

  /** 必須クエリパラメータの欠落を HTTP 400 レスポンスへ変換します。 */
  @ExceptionHandler(MissingServletRequestParameterException.class)
  public ResponseEntity<ErrorResponse> handleMissingParam(
      MissingServletRequestParameterException ex) {
    return build(
        HttpStatus.BAD_REQUEST,
        messages.get("error.request.missingParam", ex.getParameterName()),
        List.of());
  }

  /** 不正なソート項目指定を HTTP 400 レスポンスへ変換します。 */
  @ExceptionHandler(PropertyReferenceException.class)
  public ResponseEntity<ErrorResponse> handleInvalidSortProperty(PropertyReferenceException ex) {
    return build(
        HttpStatus.BAD_REQUEST,
        messages.get("error.request.invalidSort", ex.getPropertyName()),
        List.of());
  }

  /** 楽観ロック競合例外を HTTP 409 レスポンスへ変換します。 */
  @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
  public ResponseEntity<ErrorResponse> handleOptimisticLock(
      ObjectOptimisticLockingFailureException ex) {
    return build(HttpStatus.CONFLICT, messages.get("error.conflict.optimisticLock"), List.of());
  }

  /** DB 一意制約違反等の整合性エラーを HTTP 409 レスポンスへ変換します。 */
  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
    log.warn("データ整合性制約違反が発生しました: {}", ex.getMostSpecificCause().getMessage());
    return build(HttpStatus.CONFLICT, messages.get("error.conflict.dataIntegrity"), List.of());
  }

  /** 許可されていない HTTP メソッドを HTTP 405 レスポンスへ変換します。 */
  @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
  public ResponseEntity<ErrorResponse> handleMethodNotSupported(
      HttpRequestMethodNotSupportedException ex) {
    return build(
        HttpStatus.METHOD_NOT_ALLOWED, messages.get("error.request.methodNotAllowed"), List.of());
  }

  /** サポートされていない Content-Type を HTTP 415 レスポンスへ変換します。 */
  @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
  public ResponseEntity<ErrorResponse> handleMediaTypeNotSupported(
      HttpMediaTypeNotSupportedException ex) {
    return build(
        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
        messages.get("error.request.mediaTypeNotSupported"),
        List.of());
  }

  /** サポートされていない Accept ヘッダーを HTTP 406 レスポンスへ変換します。 */
  @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
  public ResponseEntity<ErrorResponse> handleMediaTypeNotAcceptable(
      HttpMediaTypeNotAcceptableException ex) {
    return build(
        HttpStatus.NOT_ACCEPTABLE, messages.get("error.request.mediaTypeNotAcceptable"), List.of());
  }

  /** 存在しないエンドポイント／静的リソース要求を HTTP 404 レスポンスへ変換します。 */
  @ExceptionHandler(NoResourceFoundException.class)
  public ResponseEntity<ErrorResponse> handleNoResourceFound(NoResourceFoundException ex) {
    return build(HttpStatus.NOT_FOUND, messages.get("error.resource.notFound"), List.of());
  }

  /** 必須マルチパートの欠落を HTTP 400 レスポンスへ変換します。 */
  @ExceptionHandler(MissingServletRequestPartException.class)
  public ResponseEntity<ErrorResponse> handleMissingPart(MissingServletRequestPartException ex) {
    return build(
        HttpStatus.BAD_REQUEST,
        messages.get("error.request.missingPart", ex.getRequestPartName()),
        List.of());
  }

  /** リクエストバインディングエラーを HTTP 400 レスポンスへ変換します。 */
  @ExceptionHandler(ServletRequestBindingException.class)
  public ResponseEntity<ErrorResponse> handleServletBinding(ServletRequestBindingException ex) {
    return build(HttpStatus.BAD_REQUEST, messages.get("error.request.binding"), List.of());
  }

  /** 想定外の例外を統一形式の HTTP 500 レスポンスへ変換します。 */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
    log.error("予期しないエラーが発生しました", ex);
    return build(
        HttpStatus.INTERNAL_SERVER_ERROR, messages.get("error.internal.unexpected"), List.of());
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
