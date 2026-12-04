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
    @NotBlank(message = "表示名は必須です") @Size(max = 128, message = "表示名は128文字以内で入力してください")
        String displayName,
    @NotBlank(message = "メールアドレスは必須です")
        @Email(message = "メールアドレスの形式が不正です")
        @Size(max = 255, message = "メールアドレスは255文字以内で入力してください")
        String email,
    @NotBlank(message = "言語設定は必須です") @Size(max = 16, message = "言語設定は16文字以内で入力してください")
        String language,
    Boolean admin) {}
