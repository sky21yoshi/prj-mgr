package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** プロジェクトメンバー追加・ロール更新リクエスト DTO。 */
public record ProjectMemberRequest(
    @NotNull(message = "ユーザーIDは必須です") Long userId,
    @NotEmpty(message = "ロールIDは1つ以上指定してください") Set<Long> roleIds) {}
