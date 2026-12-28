package org.parfait.prjmgr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * プロジェクト連携 GitHub リポジトリ登録・更新リクエスト DTO。
 *
 * @param owner GitHub オーナー名
 * @param repoName GitHub リポジトリ名
 * @param targetBranch 取り込み対象の単一ブランチ名
 * @param accessToken プライベートリポジトリ用 PAT（任意、更新時空欄は既存値維持）
 * @param clearAccessToken 既存 PAT をクリアする場合は {@code true}
 * @param webhookSecret Webhook 署名検証シークレット（新規登録時必須、更新時空欄は既存値維持）
 */
public record ProjectRepositoryRequest(
    @NotBlank(message = "{validation.repository.owner.required}")
        @Size(max = 100, message = "{validation.repository.owner.size}")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "{validation.repository.owner.pattern}")
        String owner,
    @NotBlank(message = "{validation.repository.name.required}")
        @Size(max = 100, message = "{validation.repository.name.size}")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "{validation.repository.name.pattern}")
        String repoName,
    @NotBlank(message = "{validation.repository.branch.required}")
        @Size(max = 255, message = "{validation.repository.branch.size}")
        String targetBranch,
    @Size(max = 500, message = "{validation.repository.token.size}") String accessToken,
    boolean clearAccessToken,
    @Size(max = 255, message = "{validation.repository.webhookSecret.size}")
        String webhookSecret) {}
