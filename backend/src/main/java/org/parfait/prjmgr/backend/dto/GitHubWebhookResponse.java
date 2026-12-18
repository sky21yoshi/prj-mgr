package org.parfait.prjmgr.backend.dto;

/**
 * GitHub Webhook 受信処理レスポンス DTO。
 *
 * @param status 処理ステータス（{@code PROCESSED} / {@code PING_OK} / {@code SKIPPED_BRANCH} / {@code
 *     IGNORED_EVENT}）
 * @param importedCount 新規取り込みコミット件数
 * @param closedIssueCount クローズキーワードにより自動完了化したチケット件数
 * @param message 処理結果メッセージ
 */
public record GitHubWebhookResponse(
    String status, int importedCount, int closedIssueCount, String message) {}
