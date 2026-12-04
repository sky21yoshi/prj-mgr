package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * ユーザー自身のパスワード変更リクエスト DTO。
 *
 * @param currentPassword 現在のパスワード
 * @param newPassword 新しいパスワード
 * @param confirmPassword 確認用パスワード
 */
public record ChangePasswordRequest(
    @NotBlank(message = "現在のパスワードは必須です") String currentPassword,
    @NotBlank(message = "新しいパスワードは必須です")
        @Size(min = 8, max = 128, message = "新しいパスワードは8〜128文字で入力してください")
        String newPassword,
    @NotBlank(message = "確認用パスワードは必須です") String confirmPassword) {}
