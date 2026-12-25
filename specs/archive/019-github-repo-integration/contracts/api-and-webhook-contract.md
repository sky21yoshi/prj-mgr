# Interface Contracts: REST API・Webhook・UI コントラクト

**Feature**: `019-github-repo-integration` | **Date**: 2026-12-18

## 1. Backend REST API（Bearer JWT 認証必須）

### 1.1 連携リポジトリ取得: `GET /api/projects/{projectId}/repository`

- **認可**: プロジェクト閲覧権限（`requireProjectView`）
- **応答**: `200 OK`（未登録時は `404 Not Found`

```json
{
  "id": 1,
  "projectId": 10,
  "owner": "octocat",
  "repoName": "hello-world",
  "targetBranch": "main",
  "hasAccessToken": true,
  "hasWebhookSecret": true,
  "webhookPath": "/webhooks/github/550e8400-e29b-41d4-a716-446655440000",
  "lastWebhookAt": "2026-12-18T15:30:00+09:00",
  "lastWebhookStatus": "SUCCESS",
  "lastWebhookMessage": "2件のコミットを取り込みました（自動完了: 1件）",
  "createdAt": "2026-12-18T15:00:00+09:00",
  "updatedAt": "2026-12-18T15:30:00+09:00"
}
```

※ `accessToken`・`webhookSecret` の平文・暗号文は一切含めない。

### 1.2 連携リポジトリ登録・更新: `PUT /api/projects/{projectId}/repository`

- **認可**: `PROJECT_MANAGE` 権限（`requireProjectPermission(projectId, userId, "PROJECT_MANAGE")`）
- **リクエスト**:

```json
{
  "owner": "octocat",
  "repoName": "hello-world",
  "targetBranch": "main",
  "accessToken": "ghp_xxxx",
  "clearAccessToken": false,
  "webhookSecret": "my-webhook-secret"
}
```

- **応答**: `200 OK`（`ProjectRepositoryResponse`）

### 1.3 連携リポジトリ解除: `DELETE /api/projects/{projectId}/repository`

- **認可**: `PROJECT_MANAGE` 権限
- **応答**: `204 No Content`（`repository_commits`・`issue_commits` は CASCADE 削除、`issues`・`issue_journals` は影響なし）

### 1.4 GitHub 接続テスト: `POST /api/projects/{projectId}/repository/test`

- **認可**: `PROJECT_MANAGE` 権限
- **応答**: `200 OK`

```json
{
  "success": true,
  "message": "GitHub リポジトリ (octocat/hello-world, ブランチ: main) への接続に成功しました。"
}
```

※ 接続失敗（404/401/403/429/タイムアウト等）でも `200 OK` の `success: false` と分かりやすい原因 `message` を返却する。

### 1.5 プロジェクトコミット一覧: `GET /api/projects/{projectId}/repository/commits`

- **認可**: プロジェクト閲覧権限（`requireProjectView`）
- **クエリパラメータ**: `page`（既定 `0`）、`size`（既定 `20`）
- **応答**: `200 OK`（`Page<RepositoryCommitResponse>`

```json
{
  "content": [
    {
      "id": 100,
      "commitSha": "a1b2c3d4e5f6...",
      "shortSha": "a1b2c3d",
      "message": "fixes #123 ログイン不具合を修正",
      "authorName": "Taro Yamada",
      "authorEmail": "taro@example.com",
      "committedAt": "2026-12-18T15:20:00+09:00",
      "htmlUrl": "https://github.com/octocat/hello-world/commit/a1b2c3d4e5f6...",
      "linkedIssues": [
        { "id": 123, "subject": "ログイン不具合" }
      ]
    }
  ],
  "number": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

### 1.6 チケット関連コミット一覧: `GET /api/issues/{issueId}/commits`

- **認可**: チケット所属プロジェクトの閲覧権限（`requireProjectView`）
- **応答**: `200 OK`（`List<RepositoryCommitResponse>`、コミット日時降順）

---

## 2. GitHub Webhook 受信エンドポイント（HMAC-SHA256 署名検証）

### `POST /webhooks/github/{webhookToken}`

- **認証**: JWT 不要（`/api/**` 外）。代わりに `X-Hub-Signature-256: sha256=<64桁hex>` の HMAC-SHA256 署名検証を必須とする。
- **ヘッダ**:
  - `X-GitHub-Event`: `push` / `ping` 等
  - `X-Hub-Signature-256`: `sha256=...`
- **応答**:
  - `200 OK`: `{ "status": "PROCESSED" | "PING_OK" | "SKIPPED_BRANCH" | "IGNORED_EVENT", "importedCount": 2, "closedIssueCount": 1, "message": "..." }`
  - `401 Unauthorized`: トークン不正・署名欠落・署名不一致（エラー詳細は秘匿し一律 `Webhook署名の検証に失敗しました`）

---

## 3. UI コントラクト（フロントエンド画面）

| 画面パス | 変更区分 | 内容 |
| -------- | -------- | ---- |
| `/projects/{id}`（プロジェクト詳細） | 変更 | ヘッダー操作ボタン群に「リポジトリ」ボタン（`/projects/{id}/repository`）を追加。 |
| `/projects/{id}/repository`（GitHub リポジトリ連携・コミット一覧） | **新規** | 連携設定カード（管理者のみ登録・更新・接続テスト・削除可、Webhook 受信先 URL 表示、PAT・シークレットは設定済みバッジ＋空欄時維持）＋コミット一覧テーブル（20 件/ページ、短縮ハッシュ GitHub リンク・メッセージ・作成者・日時・紐付きチケットリンク）。 |
| `/issues/{id}`（チケット詳細） | 変更 | 「関連コミット」カードを追加（短縮ハッシュ GitHub リンク・メッセージ先頭行・作成者・日時。0 件時は「関連コミットはありません。」表示）。 |
