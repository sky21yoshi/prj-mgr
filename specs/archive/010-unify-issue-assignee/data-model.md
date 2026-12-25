# Data Model: チケット・チケットテンプレートの担当者欄と担当グループ欄の統合

**Feature**: `010-unify-issue-assignee` | **Date**: 2026-12-10

## 1. データベース変更（`issues` テーブル）

既存カラム（`assignee_id`, `assignee_group_id`）を維持し、排他 CHECK 制約を追加する。

- **制約名**: `chk_issues_assignee_exclusive`
- **定義**: `CHECK (NOT (assignee_id IS NOT NULL AND assignee_group_id IS NOT NULL))`
- **新規構築 DDL**: `DDL/01_create_tables.sql` の `issues` テーブル定義へ追記
- **既存環境向け冪等マイグレーション**: `DDL/04_enforce_exclusive_issue_assignee.sql`
  1. 既存データ整理（個人優先）: `UPDATE issues SET assignee_group_id = NULL WHERE assignee_id IS NOT NULL AND assignee_group_id IS NOT NULL;`
  2. 制約未存在時のみ `ALTER TABLE issues ADD CONSTRAINT chk_issues_assignee_exclusive CHECK (NOT (assignee_id IS NOT NULL AND assignee_group_id IS NOT NULL));`

※ `issue_templates` / `issue_template_items` テーブルの変更はなし（Q2: A によりスコープ外）。

---

## 2. Backend DTO / パラメータ変更

### 2.1 `BulkIssueItemOverride`（拡張・後方互換）

| フィールド | 型 | 必須 | 説明・制約 |
| :--- | :--- | :---: | :--- |
| `templateItemId` | `Long` | 必須 | 対象テンプレート明細 ID |
| `included` | `Boolean` | 任意 | 起票対象フラグ（`false` でスキップ） |
| `subject` | `String` | 任意 | 上書き題名 |
| `assigneeId` | `Long` | 任意 | 個別担当者ユーザー ID（`assigneeGroupId` および `clearAssignee=true` と同時指定不可） |
| `assigneeGroupId` | `Long` | 任意 | 個別担当グループ ID（`assigneeId` および `clearAssignee=true` と同時指定不可） |
| `clearAssignee` | `Boolean` | 任意 | `true` のとき共通担当者を引き継がず未割り当てとして起票 |
| `estimatedHours` | `BigDecimal` | 任意 | 個別予定工数 |

### 2.2 既存 DTO の排他制約強化

- **`IssueRequest`**: `assigneeId` と `assigneeGroupId` が同時に非 null の場合はバリデーションエラー（HTTP 400）。
- **`IssueBulkEditRequest`**: `assigneeId` と `assigneeGroupId` が同時に非 null の場合はバリデーションエラー（HTTP 400）。片方のみ指定時は対象チケットの反対側を自動クリアして履歴記録。
- **`BulkIssueCreateRequest`**: 共通の `assigneeId` と `assigneeGroupId` が同時に非 null の場合はバリデーションエラー（HTTP 400）。
- **`IssueCsvImportRequest.IssueCsvImportRow`**: 1 行内で `assigneeUsername` と `assigneeGroupName` の両方が非空の場合は行エラー（All-or-Nothing ロールバック）。`UPSERT` で片方の列のみ含み値が指定された場合は反対側の既存担当を自動クリアして履歴記録。

### 2.3 チケット検索パラメータ追加（`GET /api/issues`）

| パラメータ | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `unassigned` | `Boolean` | 任意 | `true` のとき `assignee IS NULL AND assigneeGroup IS NULL`（個人・グループともに未設定）のチケットのみ抽出 |

---

## 3. Frontend フォーム値フォーマット（統合「担当者」パラメータ）

| 画面 | パラメータ名 | 許容値 | 解釈 |
| :--- | :--- | :--- | :--- |
| チケット起票・編集 | `assignee` | `""` / `user:<id>` / `group:<id>` | 未割り当て / 個人ユーザー / グループ |
| チケット一括編集 | `assignee` | `""` / `__CLEAR__` / `user:<id>` / `group:<id>` | 変更しない / クリア（両方クリア） / 個人ユーザー / グループ |
| テンプレート一括起票（共通） | `assignee` | `""` / `user:<id>` / `group:<id>` | 未割り当て / 個人ユーザー / グループ |
| テンプレート一括起票（個別） | `itemAssignee`（配列） | `""` / `unassigned` / `user:<id>` / `group:<id>` | 共通設定に従う / 未割り当て / 個人ユーザー / グループ |
| チケット一覧フィルタ | `assignee` | `""` / `unassigned` / `user:<id>` / `group:<id>` | すべて / 未割り当て / 特定ユーザー / 特定グループ |
