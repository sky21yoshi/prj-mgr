package org.parfait.prjmgr.backend.exception;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * API エラーレスポンスの共通形式。
 *
 * @param status HTTP ステータスコード
 * @param error HTTP ステータスの理由句
 * @param message クライアント向けエラーメッセージ
 * @param details 入力検証エラーなどの詳細メッセージ一覧
 * @param timestamp エラー発生日時
 */
public record ErrorResponse(
    int status, String error, String message, List<String> details, OffsetDateTime timestamp) {}
