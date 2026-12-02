package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** ログインリクエスト DTO。 */
public record LoginRequest(
    @NotBlank(message = "ユーザー名は必須です") String username,
    @NotBlank(message = "パスワードは必須です") String password) {}
