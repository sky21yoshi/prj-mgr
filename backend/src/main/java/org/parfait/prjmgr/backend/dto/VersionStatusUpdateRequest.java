package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * バージョン（マイルストーン）のステータス専用更新リクエスト DTO。
 *
 * @param status 変更後ステータス（{@code OPEN} / {@code LOCKED} / {@code CLOSED}）
 */
public record VersionStatusUpdateRequest(
    @NotBlank(message = "{validation.status.required}")
        @Pattern(regexp = "OPEN|LOCKED|CLOSED", message = "{validation.version.status.invalid}")
        String status) {}
