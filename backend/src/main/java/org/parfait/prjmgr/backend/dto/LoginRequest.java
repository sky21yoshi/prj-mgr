package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** ログインリクエスト DTO。 */
public record LoginRequest(
    @NotBlank(message = "{validation.username.required}") String username,
    @NotBlank(message = "{validation.password.required}") String password) {}
