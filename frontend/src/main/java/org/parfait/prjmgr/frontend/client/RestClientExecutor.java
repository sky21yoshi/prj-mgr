package org.parfait.prjmgr.frontend.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.parfait.prjmgr.frontend.dto.ApiDtos.ErrorResponse;
import org.parfait.prjmgr.frontend.web.MessageResolver;
import org.parfait.prjmgr.frontend.web.UnauthorizedSessionException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

/**
 * バックエンド REST API 呼び出しの共通実行・例外変換（401 → {@link UnauthorizedSessionException}、通信断 → 503 {@link
 * BackendApiException}、エラー JSON 解析）を担うヘルパー。
 */
final class RestClientExecutor {

  private final ObjectMapper objectMapper;

  RestClientExecutor(ObjectMapper objectMapper) {
    this.objectMapper = objectMapper;
  }

  /**
   * 戻り値のある API 呼び出しを実行し、401 は {@link UnauthorizedSessionException}、その他 HTTP エラーは {@link
   * BackendApiException} へ変換します。
   */
  <T> T execute(ApiCall<T> call) {
    return executeInternal(call, true);
  }

  /** ログイン認証など 401 を業務エラーメッセージとして画面表示したい API 呼び出しを実行します。 */
  <T> T executeAllowing401(ApiCall<T> call) {
    return executeInternal(call, false);
  }

  /**
   * 戻り値のない API 呼び出しを実行し、401 は {@link UnauthorizedSessionException}、その他 HTTP エラーは {@link
   * BackendApiException} へ変換します。
   */
  void executeVoid(Runnable call) {
    try {
      call.run();
    } catch (RestClientResponseException ex) {
      if (ex.getStatusCode().value() == 401) {
        throw new UnauthorizedSessionException();
      }
      throw toBackendApiException(ex);
    } catch (ResourceAccessException ex) {
      throw new BackendApiException(503, MessageResolver.msg("common.error.backendUnavailable"));
    }
  }

  private <T> T executeInternal(ApiCall<T> call, boolean convert401ToUnauthorized) {
    try {
      return call.run();
    } catch (RestClientResponseException ex) {
      if (convert401ToUnauthorized && ex.getStatusCode().value() == 401) {
        throw new UnauthorizedSessionException();
      }
      throw toBackendApiException(ex);
    } catch (ResourceAccessException ex) {
      throw new BackendApiException(503, MessageResolver.msg("common.error.backendUnavailable"));
    }
  }

  /** RestClient の HTTP エラーレスポンスを解析し、画面表示用の {@link BackendApiException} へ変換します。 */
  BackendApiException toBackendApiException(RestClientResponseException ex) {
    String message = MessageResolver.msg("common.error.backendApi", ex.getStatusCode().value());
    List<String> details = List.of();
    try {
      ErrorResponse errorResponse =
          objectMapper.readValue(ex.getResponseBodyAsString(), ErrorResponse.class);
      if (errorResponse != null && errorResponse.message() != null) {
        if (errorResponse.details() != null && !errorResponse.details().isEmpty()) {
          details = errorResponse.details();
          message =
              errorResponse.message() + " (" + String.join(", ", errorResponse.details()) + ")";
        } else {
          message = errorResponse.message();
        }
      }
    } catch (JsonProcessingException | IllegalArgumentException ignored) {
      // JSON パースに失敗した場合はデフォルトメッセージを使用
    }
    return new BackendApiException(ex.getStatusCode().value(), message, details);
  }

  /** 例外を変換しつつ実行する API 呼び出し用関数型インタフェース。 */
  @FunctionalInterface
  interface ApiCall<T> {
    T run();
  }
}
