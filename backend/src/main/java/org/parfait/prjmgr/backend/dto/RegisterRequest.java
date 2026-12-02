package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 新規ユーザー登録リクエスト DTO。 */
public record RegisterRequest(
    @NotBlank(message = "ユーザー名は必須です") @Size(min = 3, max = 64, message = "ユーザー名は3〜64文字で指定してください")
        String username,
    @NotBlank(message = "メールアドレスは必須です") @Email(message = "メールアドレスの形式が不正です") @Size(max = 255)
        String email,
    @NotBlank(message = "パスワードは必須です") @Size(min = 8, max = 128, message = "パスワードは8〜128文字で指定してください")
        String password,
    @NotBlank(message = "表示名は必須です") @Size(max = 128) String displayName,
    @Size(max = 16) String language) {}
