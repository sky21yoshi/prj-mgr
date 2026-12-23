# Data Model: コメントの削除・編集機能の実装 (`030-comment-edit-delete`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md)

## 1. データベース変更（DDL / マイグレーション）

### `issue_journals` テーブル拡張

| カラム名 | 型 | NULL | デフォルト | 説明 |
| :--- | :--- | :---: | :--- | :--- |
| `updated_at` | `TIMESTAMPTZ` | 許可 | `NULL` | コメント最終編集日時（未編集時は `NULL`） |

- `DDL/01_create_tables.sql`: `issue_journals` 定義へ `updated_at TIMESTAMPTZ` を追記。
- `DDL/09_add_issue_journal_updated_at.sql`:

  ```sql
  ALTER TABLE issue_journals ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;
  ```

## 2. Backend エンティティ・DTO

### `IssueJournal`（更新）

- 追加フィールド: `@Column(name = "updated_at") private OffsetDateTime updatedAt;`

### `IssueJournalResponse`（拡張・後方互換維持）

| フィールド | 型 | 制約 / 説明 |
| :--- | :--- | :--- |
| `id` | `Long` | 履歴 ID |
| `issueId` | `Long` | 所属チケット ID |
| `userId` | `Long` | 投稿者ユーザー ID |
| `userName` | `String` | 投稿者表示名 |
| `notes` | `String` | コメント本文（コメントなし時は `null`） |
| `details` | `List<Map<String, Object>>` | 属性変更差分生データ |
| `createdAt` | `OffsetDateTime` | 作成日時 |
| `displayDetails` | `List<String>` | 日本語整形済み差分行リスト |
| `updatedAt` | `OffsetDateTime` | コメント最終編集日時（未編集時は `null`） |
| `editable` | `boolean` | 実行ユーザーが当該コメントを編集・削除可能な場合 `true` |

### `IssueJournalRequest`（既存再利用）

- `notes` (`String`, `@NotBlank(message = "コメントは必須です")`)

## 3. Frontend DTO

### `ApiDtos.IssueJournalDto`（拡張・後方互換維持）

- `updatedAt` (`OffsetDateTime`)、`editable` (`boolean`) を追加（既存の 7 引数・8 引数コンストラクタ互換を維持）。

## 4. バリデーション・状態遷移ルール

- **編集対象条件**: `journal.issue.id == issueId` かつ `journal.notes != null && !journal.notes.isBlank()`。
- **編集入力条件**: 新 `notes != null && !notes.isBlank()`（前後トリムして保存、`updatedAt = OffsetDateTime.now()`）。
- **削除遷移**:
  - `journal.details == null || journal.details.isEmpty()` → レコード物理削除。
  - `!journal.details.isEmpty()` → `journal.notes = null`、`journal.updatedAt = null` で更新（差分保持）。
- **操作権限**: `requireProjectView(issue.project, userId)` 通過のうえで、`isSystemAdmin(userId) || hasProjectPermission(projectId, userId, "PROJECT_MANAGE") || journal.user.id.equals(userId)`。
