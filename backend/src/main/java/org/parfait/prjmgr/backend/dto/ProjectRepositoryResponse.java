package org.parfait.prjmgr.backend.dto;

import java.time.OffsetDateTime;
import org.parfait.prjmgr.backend.entity.ProjectRepository;

/**
 * プロジェクト連携 GitHub リポジトリ設定レスポンス DTO（PAT および Webhook シークレットの平文・暗号文は一切含まない）。
 *
 * @param id 連携設定 ID
 * @param projectId プロジェクト ID
 * @param owner GitHub オーナー名
 * @param repoName GitHub リポジトリ名
 * @param targetBranch 対象ブランチ名
 * @param hasAccessToken PAT が設定済みの場合は {@code true}
 * @param hasWebhookSecret Webhook シークレットが設定済みの場合は {@code true}
 * @param webhookPath Webhook 受信相対パス
 * @param lastWebhookAt 最終 Webhook 受信日時
 * @param lastWebhookStatus 最終 Webhook 処理ステータス
 * @param lastWebhookMessage 最終 Webhook 処理メッセージ
 * @param createdAt 作成日時
 * @param updatedAt 更新日時
 */
public record ProjectRepositoryResponse(
    Long id,
    Long projectId,
    String owner,
    String repoName,
    String targetBranch,
    boolean hasAccessToken,
    boolean hasWebhookSecret,
    String webhookPath,
    OffsetDateTime lastWebhookAt,
    String lastWebhookStatus,
    String lastWebhookMessage,
    OffsetDateTime createdAt,
    OffsetDateTime updatedAt) {

  /** {@link ProjectRepository} エンティティから管理詳細を含むレスポンス DTO を生成します。 */
  public static ProjectRepositoryResponse from(ProjectRepository entity) {
    return from(entity, true);
  }

  /**
   * {@link ProjectRepository} エンティティから権限に応じたレスポンス DTO を生成します。
   *
   * @param entity リポジトリ連携エンティティ
   * @param includeManagementDetails {@code PROJECT_MANAGE} 権限を持つ場合は {@code true}（{@code false} の場合は
   *     {@code webhookPath} と {@code lastWebhookMessage} をマスク）
   * @return レスポンス DTO
   */
  public static ProjectRepositoryResponse from(
      ProjectRepository entity, boolean includeManagementDetails) {
    return new ProjectRepositoryResponse(
        entity.getId(),
        entity.getProject().getId(),
        entity.getOwner(),
        entity.getRepoName(),
        entity.getTargetBranch(),
        entity.getEncryptedAccessToken() != null && !entity.getEncryptedAccessToken().isBlank(),
        entity.getEncryptedWebhookSecret() != null && !entity.getEncryptedWebhookSecret().isBlank(),
        includeManagementDetails ? "/webhooks/github/" + entity.getWebhookToken() : null,
        entity.getLastWebhookAt(),
        entity.getLastWebhookStatus(),
        includeManagementDetails ? entity.getLastWebhookMessage() : null,
        entity.getCreatedAt(),
        entity.getUpdatedAt());
  }
}
