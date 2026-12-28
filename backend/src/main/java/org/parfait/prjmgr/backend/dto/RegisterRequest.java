package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 新規ユーザー登録リクエスト DTO。 */
public record RegisterRequest(
    @NotBlank(message = "{validation.username.required}")
        @Size(min = 3, max = 64, message = "{validation.username.size}")
        String username,
    @NotBlank(message = "{validation.email.required}")
        @Email(message = "{validation.email.format}")
        @Size(max = 255)
        String email,
    @NotBlank(message = "{validation.password.required}")
        @Size(min = 8, max = 128, message = "{validation.password.size}")
        String password,
    @NotBlank(message = "{validation.user.displayName.required}") @Size(max = 128)
        String displayName,
    @Size(max = 16) String language) {}
