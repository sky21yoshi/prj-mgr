package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** プロジェクトメンバー追加・ロール更新リクエスト DTO。 */
public record ProjectMemberRequest(
    @NotNull(message = "{validation.user.id.required}") Long userId,
    @NotEmpty(message = "{validation.project.roleIds.required}") Set<Long> roleIds) {}
