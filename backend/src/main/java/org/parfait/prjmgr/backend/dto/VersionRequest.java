package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** バージョン作成・更新リクエスト DTO。 */
public record VersionRequest(
    @NotBlank(message = "バージョン名は必須です") @Size(max = 128) String name,
    String description,
    LocalDate dueDate,
    @Size(max = 32) String status) {}
