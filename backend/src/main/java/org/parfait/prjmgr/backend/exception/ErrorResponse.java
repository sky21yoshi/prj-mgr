package org.parfait.prjmgr.backend.exception;

import java.time.OffsetDateTime;
import java.util.List;

/** API エラーレスポンスの共通形式。 */
public record ErrorResponse(
    int status, String error, String message, List<String> details, OffsetDateTime timestamp) {}
