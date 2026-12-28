package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * ユーザー自身の基本情報およびシステム権限（降格のみ）更新リクエスト DTO。
 *
 * @param displayName 表示名
 * @param email メールアドレス
 * @param language 言語設定
 * @param admin システム管理者フラグ（降格または維持のみ許可）
 */
public record UpdateProfileRequest(
    @NotBlank(message = "{validation.user.displayName.required}")
        @Size(max = 128, message = "{validation.user.displayName.size}")
        String displayName,
    @NotBlank(message = "{validation.email.required}")
        @Email(message = "{validation.email.format}")
        @Size(max = 255, message = "{validation.email.size}")
        String email,
    @NotBlank(message = "{validation.language.required}")
        @Size(max = 16, message = "{validation.language.size}")
        String language,
    Boolean admin) {}
