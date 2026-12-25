# Data Model: 添付ファイル（チケットへの画像・資料添付）機能の追加

**Feature**: `026-issue-attachments`  
**Date**: 2026-12-23

---

## 1. DB テーブル定義（`issue_attachments`）

`DDL/01_create_tables.sql` への追記および既存 DB 向け冪等マイグレーション `DDL/08_create_issue_attachments.sql` を追加する。

| カラム名 | 型 | 制約 | 説明 |
| :--- | :--- | :--- | :--- |
| `id` | `BIGINT` | `GENERATED ALWAYS AS IDENTITY PRIMARY KEY` | 添付ファイル ID |
| `issue_id` | `BIGINT` | `NOT NULL REFERENCES issues (id) ON DELETE CASCADE` | 所属チケット ID |
| `uploader_id` | `BIGINT` | `NOT NULL REFERENCES users (id)` | アップロード実行ユーザー ID |
| `file_name` | `VARCHAR(255)` | `NOT NULL` | 無害化済みの元ファイル名 |
| `content_type` | `VARCHAR(128)` | `NOT NULL` | 正規化済み MIME タイプ |
| `file_size` | `BIGINT` | `NOT NULL CHECK (file_size > 0)` | ファイルサイズ（バイト数） |
| `description` | `VARCHAR(500)` | `NULL` | 任意の説明文（最大 500 文字） |
| `content` | `BYTEA` | `NOT NULL` | ファイル本体バイナリ |
| `created_at` | `TIMESTAMPTZ` | `NOT NULL DEFAULT CURRENT_TIMESTAMP` | 登録日時 |

- インデックス: `idx_issue_attachments_issue_id ON issue_attachments (issue_id, created_at, id)`

---

## 2. DTO 定義

### 2.1 `IssueAttachmentResponse`（添付ファイルメタデータ DTO）

| フィールド | 型 | 説明・制約 |
| :--- | :--- | :--- |
| `id` | `Long` | 添付ファイル ID |
| `issueId` | `Long` | 所属チケット ID |
| `fileName` | `String` | 無害化済み元ファイル名（1〜255 文字） |
| `contentType` | `String` | MIME タイプ |
| `fileSize` | `long` | ファイルサイズ（バイト数、1〜10,485,760） |
| `description` | `String` (nullable) | 任意の説明文（最大 500 文字） |
| `imagePreviewable` | `boolean` | インライン画像プレビュー対象か（`image/png`, `image/jpeg`, `image/gif`, `image/webp` のみ `true`） |
| `uploaderId` | `Long` | アップロード者ユーザー ID |
| `uploaderName` | `String` | アップロード者表示名 |
| `createdAt` | `OffsetDateTime` | 登録日時 |

---

## 3. 業務・セキュリティ制約

1. **サイズ・件数上限**:
   - 空ファイル（`fileSize <= 0`）禁止（`400 Bad Request`）。
   - 1 ファイルあたり最大 `10MB`（`10 * 1024 * 1024 = 10,485,760` バイト）超過時は `400 Bad Request`。
   - 1 チケットあたり最大 `20` ファイル。既に 20 件登録済みの場合は `400 Bad Request`。
2. **許可拡張子と正規化 MIME タイプ**:
   - 画像（プレビュー可）: `png` (`image/png`), `jpg`/`jpeg` (`image/jpeg`), `gif` (`image/gif`), `webp` (`image/webp`)
   - 文書・データ（ダウンロード専用）: `pdf`, `txt`, `md`, `csv`, `json`, `xml`, `log`, `doc`, `docx`, `xls`, `xlsx`, `ppt`, `pptx`, `zip`
   - 上記以外の拡張子および拡張子なしファイルは `400 Bad Request` で拒否。
3. **権限ルール**:
   - 一覧・ダウンロード・プレビュー：`AuthorizationService.requireProjectView(issue.getProject(), userId)`（非公開非メンバーは `403`）。
   - アップロード・削除：`AuthorizationService.requireProjectPermission(issue.getProject().getId(), userId, "ISSUE_EDIT")`（権限不足は `403`）。
4. **変更履歴自動記録**:
   - アップロード成功時：`IssueJournal` に `「添付ファイルを追加しました: <fileName>」` を記録。
   - 削除成功時：`IssueJournal` に `「添付ファイルを削除しました: <fileName>」` を記録。
5. **チケット削除連動**:
   - `IssueService.deleteIssue` 内で `issueAttachmentRepository.deleteByIssueId(id)` を明示呼び出し（PostgreSQL の `ON DELETE CASCADE` と合わせて H2 でも確実に連動削除）。
