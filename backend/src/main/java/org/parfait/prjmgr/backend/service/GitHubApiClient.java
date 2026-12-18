package org.parfait.prjmgr.backend.service;

/** GitHub REST API への接続確認を行うクライアントインターフェース。 */
public interface GitHubApiClient {

  /**
   * 接続テスト結果。
   *
   * @param success 接続に成功した場合は {@code true}
   * @param message 利用者向けの判定結果メッセージ
   */
  record ConnectionResult(boolean success, String message) {}

  /**
   * 指定された GitHub リポジトリおよび対象ブランチへの到達・認証可否を検証します。
   *
   * @param owner GitHub オーナー名
   * @param repoName GitHub リポジトリ名
   * @param targetBranch 対象ブランチ名
   * @param accessToken プライベートリポジトリ用 PAT（パブリック時は {@code null}）
   * @return 接続テスト結果
   */
  ConnectionResult testConnection(
      String owner, String repoName, String targetBranch, String accessToken);
}
