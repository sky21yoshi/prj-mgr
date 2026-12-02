package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** プロジェクト作成・更新リクエスト DTO。 */
public record ProjectRequest(
    Long parentId,
    @NotBlank(message = "識別子は必須です")
        @Pattern(regexp = "^[a-z0-9-]+$", message = "識別子は半角英小文字・数字・ハイフンのみ使用できます")
        @Size(max = 64)
        String identifier,
    @NotBlank(message = "プロジェクト名は必須です") @Size(max = 255) String name,
    String description,
    @Size(max = 32) String status,
    Boolean publicProject) {}
