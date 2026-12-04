package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 参加プロジェクトへの下位ロール追加リクエスト DTO。
 *
 * @param roleId 追加するロールID
 */
public record AddProjectRoleRequest(@NotNull(message = "ロールIDは必須です") Long roleId) {}
