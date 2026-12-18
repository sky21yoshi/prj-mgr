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
    @NotBlank(message = "オーナー名は必須です")
        @Size(max = 100, message = "オーナー名は100文字以内で指定してください")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "オーナー名は半角英数字・ドット・ハイフン・アンダースコアのみ使用できます")
        String owner,
    @NotBlank(message = "リポジトリ名は必須です")
        @Size(max = 100, message = "リポジトリ名は100文字以内で指定してください")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "リポジトリ名は半角英数字・ドット・ハイフン・アンダースコアのみ使用できます")
        String repoName,
    @NotBlank(message = "対象ブランチは必須です") @Size(max = 255, message = "対象ブランチは255文字以内で指定してください")
        String targetBranch,
    @Size(max = 500, message = "Personal Access Token が長すぎます") String accessToken,
    boolean clearAccessToken,
    @Size(max = 255, message = "Webhook シークレットは255文字以内で指定してください") String webhookSecret) {}
