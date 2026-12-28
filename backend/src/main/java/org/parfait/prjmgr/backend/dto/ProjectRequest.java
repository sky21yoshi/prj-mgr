package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** プロジェクト作成・更新リクエスト DTO。 */
public record ProjectRequest(
    Long parentId,
    @NotBlank(message = "{validation.project.identifier.required}")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "{validation.project.identifier.pattern}")
        @Size(max = 64)
        String identifier,
    @NotBlank(message = "{validation.project.name.required}") @Size(max = 255) String name,
    String description,
    @Size(max = 32) String status,
    Boolean publicProject) {}
