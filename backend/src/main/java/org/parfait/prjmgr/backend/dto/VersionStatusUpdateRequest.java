package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * バージョン（マイルストーン）のステータス専用更新リクエスト DTO。
 *
 * @param status 変更後ステータス（{@code OPEN} / {@code LOCKED} / {@code CLOSED}）
 */
public record VersionStatusUpdateRequest(
    @NotBlank(message = "ステータスは必須です")
        @Pattern(
            regexp = "OPEN|LOCKED|CLOSED",
            message = "バージョンのステータスは OPEN / LOCKED / CLOSED のいずれかを指定してください")
        String status) {}
