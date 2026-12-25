# Interface Contracts: コメントの削除・編集機能の実装 (`030-comment-edit-delete`)

**Date**: 2026-12-23

## 1. Backend REST API Contracts

### 1.1 `GET /api/issues/{issueId}/journals`（既存拡張）

- レスポンス各要素 `IssueJournalResponse` に `updatedAt`（`OffsetDateTime` / `null`）および `editable`（`boolean`）を追加。

### 1.2 `PUT /api/issues/{issueId}/journals/{journalId}`（新規）

- **認証**: Bearer JWT 必須（`401`）
- **認可**: 対象プロジェクト閲覧権限を持つ投稿者本人、対象プロジェクトの `PROJECT_MANAGE` 権限保持者、またはシステム管理者（それ以外は `403 Forbidden`）
- **リクエストボディ** (`application/json`):

  ```json
  {
    "notes": "修正後のコメント本文（マークダウン可）"
  }
  ```

- **レスポンス**: `200 OK` + 更新後の `IssueJournalResponse`（`updatedAt` 設定済み、`editable: true`）
- **エラー**:
  - `400 Bad Request`: `notes` が空または空白のみ、または対象履歴にコメント本文が存在しない（属性変更専用履歴）
  - `403 Forbidden`: 操作権限なし
  - `404 Not Found`: チケットまたは履歴が存在しない、あるいは履歴が指定チケットに属さない

### 1.3 `DELETE /api/issues/{issueId}/journals/{journalId}`（新規）

- **認証**: Bearer JWT 必須（`401`）
- **認可**: `PUT` と同一（それ以外は `403 Forbidden`）
- **レスポンス**: `204 No Content`
  - 属性変更差分なし（コメントのみ）: 履歴レコード削除
  - 属性変更差分あり: 差分を保持したまま `notes = null`, `updatedAt = null`
- **エラー**: `400`（コメント本文なし）/ `403` / `404`

---

## 2. Frontend Form Contracts

### 2.1 `POST /issues/{id}/journals/{journalId}/edit`

- **認証・CSRF**: セッション認証必須・CSRF トークン必須
- **パラメータ**: `notes`（必須・空白のみ不可）
- **応答**: `302 Found` → `/issues/{id}`（成功時 `successMessage="コメントを更新しました。"`, 失敗時 `errorMessage`）

### 2.2 `POST /issues/{id}/journals/{journalId}/delete`

- **認証・CSRF**: セッション認証必須・CSRF トークン必須
- **応答**: `302 Found` → `/issues/{id}`（成功時 `successMessage="コメントを削除しました。"`, 失敗時 `errorMessage`）
