package org.parfait.prjmgr.backend.dto;

/** プロジェクト内における実行ユーザーの Wiki 操作権限レスポンス DTO。 */
public record WikiPermissionsResponse(boolean canEdit, boolean canDelete) {}
