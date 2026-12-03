package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotNull;

/**
 * テンプレートを用いた一括チケット登録リクエスト DTO。
 *
 * @param projectId 対象プロジェクト ID
 * @param versionId 対象バージョン ID（任意）
 * @param assigneeId 共通担当者ユーザー ID（任意）
 * @param assigneeGroupId 共通担当グループ ID（任意）
 * @param parentId 親チケット ID（任意）
 */
public record BulkIssueCreateRequest(
    @NotNull(message = "対象プロジェクトは必須です") Long projectId,
    Long versionId,
    Long assigneeId,
    Long assigneeGroupId,
    Long parentId) {}
