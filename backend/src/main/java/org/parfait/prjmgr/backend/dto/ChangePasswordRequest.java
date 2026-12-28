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
    @NotBlank(message = "{validation.password.current.required}") String currentPassword,
    @NotBlank(message = "{validation.password.new.required}")
        @Size(min = 8, max = 128, message = "{validation.password.new.size}")
        String newPassword,
    @NotBlank(message = "{validation.password.confirm.required}") String confirmPassword) {}
