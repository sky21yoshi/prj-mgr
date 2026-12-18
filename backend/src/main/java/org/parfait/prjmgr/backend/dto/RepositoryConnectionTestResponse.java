package org.parfait.prjmgr.backend.dto;

/**
 * GitHub リポジトリ接続テストレスポンス DTO。
 *
 * @param success 接続に成功した場合は {@code true}
 * @param message 判定結果メッセージ
 */
public record RepositoryConnectionTestResponse(boolean success, String message) {}
