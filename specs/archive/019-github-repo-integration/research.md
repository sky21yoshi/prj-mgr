# Phase 0 Research: GitHub リポジトリ連携機能

**Feature**: `019-github-repo-integration` | **Date**: 2026-12-18

## 1. Webhook エンドポイント配置と憲法 I（JWT 認証境界）への適合

- **Decision**: GitHub Webhook 受信エンドポイントを `/api/**` 配下ではなく `POST /webhooks/github/{webhookToken}` として公開し、`SecurityConfig` で `/webhooks/github/**` のみ JWT 認証フィルタの対象外とする。代わりにランダム UUID の `webhookToken` と `X-Hub-Signature-256` ヘッダの HMAC-SHA256 署名検証（`MessageDigest.isEqual` による定数時間比較）を必須とする。
- **Rationale**:
  - 憲法 I「認証不要として明示された公開エンドポイントを除き、すべての `/api/**` エンドポイントは Bearer JWT 認証を必須としなければならない」に 100% 適合できる。
  - 連番の `projectId` ではなくランダム UUID の `webhookToken` を URL パスに使用することで、プロジェクト ID の推測・列挙攻撃を防げる。
  - 生リクエストボディ（`byte[]`）に対して `HMAC-SHA256` を検証することで、改ざんやなりすましプッシュを確実に遮断できる。
- **Alternatives considered**:
  - `/api/webhooks/github/{projectId}` を公開化する案: `/api/**` 全 JWT 必須という憲法 I に抵触する恐れがあり、また `projectId` 露出のリスクもあるため不採用。

## 2. PAT および Webhook シークレットの暗号化保存（AES-256-GCM）

- **Decision**: Java 標準暗号 API（`AES/GCM/NoPadding`、ランダム 12 バイト IV、128 ビット認証タグ）を用いた `SecretCryptoService` をバックエンドに新設し、Personal Access Token（PAT）および Webhook シークレットを暗号化して DB へ保存する。鍵は環境変数 `APP_CRYPTO_SECRET`（未設定時は `app.jwt.secret` の SHA-256 ダイジェスト）から 256-bit 鍵を導出する。
- **Rationale**:
  - 追加依存ライブラリ不要で、認証付き暗号（AEAD）により改ざん検知と機密保護を両立できる。
  - 既存の開発環境・Docker Compose・H2 テスト環境で追加設定なしにそのまま動作し、本番環境では独立した `APP_CRYPTO_SECRET` を設定できる。
  - レスポンス DTO は `hasAccessToken` / `hasWebhookSecret` の真偽値のみを返却し、平文および暗号文の露出を構造的に防止できる。
- **Alternatives considered**:
  - 平文保存や Base64 エンコード: 機密情報保護要件（FR-004・憲法 V）を満たさないため不採用。
  - 一方向ハッシュ（BCrypt 等）: PAT は GitHub API 接続テスト時に、Webhook シークレットは HMAC-SHA256 計算時に元の値が必要なため不可。

## 3. GitHub API 接続テストクライアントの抽象化

- **Decision**: `GitHubApiClient` インターフェースと `RestClientGitHubApiClient` 実装（Spring 標準 `RestClient` 使用）を分離し、接続テスト時に `GET https://api.github.com/repos/{owner}/{repo}` および `GET https://api.github.com/repos/{owner}/{repo}/branches/{branch}` を呼び出す（PAT 登録済みなら `Authorization: Bearer <pat>` 付与、未登録なら無認証）。
- **Rationale**:
  - 外部ネットワークに依存しないモックテスト（200 成功・404 リポジトリ/ブランチ不存在・401/403 認証エラー・429 レート制限・タイムアウト）を JUnit で完全に自動化できる。
  - タイムアウト設定（接続 5 秒・読み取り 10 秒）を明示することで、GitHub 障害時のスレッド占有を防げる。
- **Alternatives considered**:
  - サードパーティ GitHub SDK（`github-api` 等）の導入: 今回のスコープは接続テスト（GET 2 エンドポイント）と Webhook JSON パースのみであり、重量級 SDK の追加は過剰なため不採用。

## 4. コミットメッセージ解析と自動完了化・履歴記録

- **Decision**:
  - `#ID` 参照抽出: `(?<![A-Za-z0-9_])#([1-9][0-9]*)`
  - クローズキーワード抽出（大文字小文字非区別）: `(?i)\b(?:fix|fixes|fixed|close|closes|closed|resolve|resolves|resolved)\s*:?\s*#([1-9][0-9]*)`
  - 同一プロジェクト所属の未完了・非却下かつ子チケットを持たないチケットに対して、ステータスを「完了」、進捗率を `100` へ更新し、既存の `IssueActualDateService`（開始日・完了日の JST 当日自動入力）と `IssueRollupService`（親・祖先チケット自動集計）を適用する。
  - 変更履歴（`issue_journals`）の操作ユーザーは、コミット作成者メールが `users.email` に一致すれば該当ユーザー、一致しなければ連携設定登録者（`project_repositories.created_by`）を使用する。
- **Rationale**:
  - 既存の `IssueActualDateService`・`IssueRollupService`・`IssueJournalFormatterService` をそのまま再利用できる（憲法 V）。
  - 1 コミットに複数チケット（参照とクローズの混在含む）があっても決定的に処理でき、再送時は `UNIQUE (repository_id, commit_sha)` で早期スキップすることで重複履歴・重複ステータス更新を 0 件にできる。

## 5. フロントエンド画面構成

- **Decision**:
  - プロジェクト詳細画面（`/projects/{id}`）の操作ボタン群に「リポジトリ」ボタン（`/projects/{id}/repository`）を追加する。
  - 専用画面 `projects/repository.html`（`/projects/{id}/repository`）に、プロジェクト管理者向けの連携設定フォーム（オーナー・リポジトリ名・対象ブランチ・PAT・Webhook シークレット・Webhook 受信先 URL 表示・接続テスト・削除ボタン）と、全閲覧者向けのコミット一覧テーブル（ページング付き、20 件/ページ）を配置する。
  - チケット詳細画面（`/issues/{id}`）に「関連コミット」カードを追加表示する。
- **Rationale**:
  - 明確化セッション（Q3: A）で確定した画面構成に合致し、既存のプロジェクト詳細・チケット詳細のレイアウトバランスを崩さない。
