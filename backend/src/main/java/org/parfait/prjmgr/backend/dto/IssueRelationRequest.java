package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 関連チケット登録リクエスト DTO。 */
public record IssueRelationRequest(
    @NotNull(message = "{validation.relation.issueToId.required}") Long issueToId,
    @NotBlank(message = "{validation.relation.type.required}") @Size(max = 32)
        String relationType) {}
