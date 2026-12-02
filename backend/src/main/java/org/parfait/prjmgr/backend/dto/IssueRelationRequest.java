package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 関連チケット登録リクエスト DTO。 */
public record IssueRelationRequest(
    @NotNull(message = "関連先チケットIDは必須です") Long issueToId,
    @NotBlank(message = "関連種別は必須です") @Size(max = 32) String relationType) {}
