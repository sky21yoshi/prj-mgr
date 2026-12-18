# Data Model: GitHub リポジトリ連携機能

**Feature**: `019-github-repo-integration` | **Date**: 2026-12-18

## 1. 新規テーブル定義

`DDL/01_create_tables.sql` へ追加し、既存 PostgreSQL 18 環境向けに冪等マイグレーション `DDL/06_create_github_repositories.sql`（`CREATE TABLE IF NOT EXISTS` / `CREATE INDEX IF NOT EXISTS`）を作成する。

### 1.1 `project_repositories`（`ProjectRepository`）

プロジェクトと GitHub リポジトリの 1 対 1 連携設定。

| カラム名 | Java フィールド名 | 型 | NULL | デフォルト | 制約・キー | 説明 |
| -------- | ----------------- | -- | ---- | ---------- | ---------- | ---- |
| `id` | `id` | `BIGINT` | NO | IDENTITY | PK | 連携設定 ID |
| `project_id` | `project` | `BIGINT` | NO | - | FK → `projects(id)` (`ON DELETE CASCADE`), `UNIQUE` | 対象プロジェクト（1 プロジェクト 1 件） |
| `owner` | `owner` | `VARCHAR(100)` | NO | - | - | GitHub オーナー名（ユーザー／Organization） |
| `repo_name` | `repoName` | `VARCHAR(100)` | NO | - | - | GitHub リポジトリ名 |
| `target_branch` | `targetBranch` | `VARCHAR(255)` | NO | `'main'` | - | 取り込み対象の単一ブランチ名 |
| `encrypted_access_token` | `encryptedAccessToken` | `TEXT` | YES | `NULL` | - | AES-256-GCM 暗号化済み PAT（パブリック時は `NULL`） |
| `encrypted_webhook_secret` | `encryptedWebhookSecret` | `TEXT` | NO | - | - | AES-256-GCM 暗号化済み Webhook シークレット |
| `webhook_token` | `webhookToken` | `VARCHAR(64)` | NO | - | `UNIQUE` | Webhook 受信パス用ランダム UUID |
| `created_by` | `createdBy` | `BIGINT` | NO | - | FK → `users(id)` | 連携設定登録者（自動履歴記録時のフォールバックユーザー） |
| `last_webhook_at` | `lastWebhookAt` | `TIMESTAMPTZ` | YES | `NULL` | - | 最終 Webhook 受信日時 |
| `last_webhook_status` | `lastWebhookStatus` | `VARCHAR(64)` | YES | `NULL` | - | 最終受信結果（`SUCCESS` / `SKIPPED_BRANCH` / `PING_OK` / `ERROR` 等） |
| `last_webhook_message` | `lastWebhookMessage` | `VARCHAR(500)` | YES | `NULL` | - | 最終受信時の詳細メッセージ |
| `created_at` | `createdAt` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `updatedAt` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

### 1.2 `repository_commits`（`RepositoryCommit`）

GitHub Webhook で受信したコミット履歴。

| カラム名 | Java フィールド名 | 型 | NULL | デフォルト | 制約・キー | 説明 |
| -------- | ----------------- | -- | ---- | ---------- | ---------- | ---- |
| `id` | `id` | `BIGINT` | NO | IDENTITY | PK | コミットレコード ID |
| `repository_id` | `repository` | `BIGINT` | NO | - | FK → `project_repositories(id)` (`ON DELETE CASCADE`) | 連携リポジトリ ID |
| `commit_sha` | `commitSha` | `VARCHAR(64)` | NO | - | `UNIQUE (repository_id, commit_sha)` | Git コミットハッシュ（冪等性キー） |
| `message` | `message` | `TEXT` | NO | - | - | コミットメッセージ全文 |
| `author_name` | `authorName` | `VARCHAR(255)` | NO | - | - | コミット作成者名 |
| `author_email` | `authorEmail` | `VARCHAR(255)` | YES | `NULL` | - | コミット作成者メールアドレス |
| `committed_at` | `committedAt` | `TIMESTAMPTZ` | NO | - | - | コミット日時 |
| `html_url` | `htmlUrl` | `VARCHAR(500)` | NO | - | - | GitHub コミット詳細ページ URL |
| `created_at` | `createdAt` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 取り込み日時 |

- **インデックス**: `idx_repository_commits_repo_committed (repository_id, committed_at DESC, id DESC)`

### 1.3 `issue_commits`（`IssueCommit`）

チケットとコミットの多対多紐付けテーブル。

| カラム名 | Java フィールド名 | 型 | NULL | デフォルト | 制約・キー | 説明 |
| -------- | ----------------- | -- | ---- | ---------- | ---------- | ---- |
| `issue_id` | `id.issueId` | `BIGINT` | NO | - | PK (複合), FK → `issues(id)` (`ON DELETE CASCADE`) | チケット ID |
| `commit_id` | `id.commitId` | `BIGINT` | NO | - | PK (複合), FK → `repository_commits(id)` (`ON DELETE CASCADE`) | コミットレコード ID |
| `created_at` | `createdAt` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 紐付け日時 |

- **インデックス**: `idx_issue_commits_commit_id (commit_id)`

## 2. バリデーション制約

1. **`ProjectRepository.owner`**: 必須、1〜100 文字、正規表現 `^[A-Za-z0-9._-]+$`。
2. **`ProjectRepository.repoName`**: 必須、1〜100 文字、正規表現 `^[A-Za-z0-9._-]+$`。
3. **`ProjectRepository.targetBranch`**: 必須、1〜255 文字、空白不可（既定値 `main`）。
4. **`ProjectRepository.webhookSecret`**: 新規登録時は必須（8〜255 文字推奨、空文字不可）。更新時は空欄で既存値維持。
5. **`ProjectRepository.accessToken`**: 任意（パブリック時は空欄可）。更新時は空欄で既存値維持、`clearAccessToken=true` 指定で `NULL` へクリア。
6. **コミット紐付け境界**: `IssueCommit` 作成対象および自動完了化対象は、`issue.project.id == repository.project.id` を満たすチケットのみ。

## 3. Webhook 処理フロー（状態遷移）

1. `webhookToken` で `ProjectRepository` を検索（不在 → `401`）。
2. `X-Hub-Signature-256` を `HMAC-SHA256(decrypt(encryptedWebhookSecret), rawBody)` と定数時間比較（不一致 → `401`）。
3. `X-GitHub-Event == "ping"` → `lastWebhookAt`・`lastWebhookStatus="PING_OK"` を更新し `200 OK`。
4. `X-GitHub-Event != "push"` → スキップして `200 OK`。
5. `payload.ref != "refs/heads/" + repository.targetBranch` → `lastWebhookAt`・`lastWebhookStatus="SKIPPED_BRANCH"` を更新し `200 OK`。
6. `payload.commits` を順に処理:
   - `repository_commits` に `(repository_id, commit_sha)` が既存 → スキップ（冪等性保証）。
   - 新規保存後、`#ID` 参照を抽出して同一プロジェクトのチケットへ `issue_commits` 登録。
   - クローズキーワード一致の同一プロジェクトチケットのうち、`!status.isClosed() && !hasChildren(issue.id)` のチケットを「完了」＋進捗率 `100%` へ更新し、`IssueActualDateService`・`IssueJournal`・`IssueRollupService` を実行。
7. `lastWebhookAt`・`lastWebhookStatus="SUCCESS"`・処理件数メッセージを保存して `200 OK`。
