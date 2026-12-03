package org.parfait.prjmgr.backend.dto;

/**
 * 管理者によるパスワード初期化結果を表すレスポンス DTO。
 *
 * @param userId 初期化対象ユーザーの ID
 * @param username 初期化対象ユーザーのユーザー名
 * @param temporaryPassword 自動生成された一時パスワード（1回限りの表示用）
 */
public record PasswordResetResponse(Long userId, String username, String temporaryPassword) {}
