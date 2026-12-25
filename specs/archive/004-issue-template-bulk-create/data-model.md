# Data Model: チケットテンプレート登録およびテンプレート一括チケット登録

**Feature**: `004-issue-template-bulk-create`
**Date**: 2026-12-03

## 1. 新規テーブル・エンティティ

### IssueTemplate（`issue_templates`）

| フィールド | DB カラム | 型・制約 | 説明 |
| :--- | :--- | :--- | :--- |
| `id` | `id` | `BIGINT` PK (IDENTITY) | テンプレート ID |
| `project` | `project_id` | `BIGINT` FK -> `projects(id)` `ON DELETE CASCADE`, nullable | 対象プロジェクト（`NULL` の場合は全プロジェクト共通のグローバルテンプレート） |
| `name` | `name` | `VARCHAR(255)`, not null | テンプレート名 |
| `description` | `description` | `TEXT`, nullable | テンプレートの説明 |
| `active` | `is_active` | `BOOLEAN`, not null, default `true` | 有効フラグ（`false` は一括登録の選択肢から除外） |
| `createdBy` | `created_by` | `BIGINT` FK -> `users(id)`, not null | 作成者ユーザー |
| `createdAt` | `created_at` | `TIMESTAMPTZ`, not null | 作成日時 |
| `updatedAt` | `updated_at` | `TIMESTAMPTZ`, not null | 更新日時 |
| `items` | - | `List<IssueTemplateItem>` (`@OneToMany`, `orphanRemoval = true`) | 明細リスト（`displayOrder` 昇順、最低 1 件必須） |

- インデックス: `idx_issue_templates_project_id` ON `issue_templates (project_id)`

### IssueTemplateItem（`issue_template_items`）

| フィールド | DB カラム | 型・制約 | 説明 |
| :--- | :--- | :--- | :--- |
| `id` | `id` | `BIGINT` PK (IDENTITY) | テンプレート明細 ID |
| `template` | `template_id` | `BIGINT` FK -> `issue_templates(id)` `ON DELETE CASCADE`, not null | 親テンプレート |
| `displayOrder` | `display_order` | `INTEGER`, not null, default `1` | 表示・生成順 |
| `tracker` | `tracker_id` | `BIGINT` FK -> `trackers(id)`, not null | トラッカー |
| `status` | `status_id` | `BIGINT` FK -> `issue_statuses(id)`, not null | 初期ステータス |
| `priority` | `priority_id` | `BIGINT` FK -> `priorities(id)`, not null | 優先度 |
| `subject` | `subject` | `VARCHAR(255)`, not null | チケット題名 |
| `description` | `description` | `TEXT`, nullable | チケット説明 |
| `estimatedHours` | `estimated_hours` | `NUMERIC(8,2)`, nullable (>= 0) | 予定工数 |

- インデックス: `idx_issue_template_items_template_id` ON `issue_template_items (template_id)`

## 2. 既存エンティティとの関連（`Issue`）

一括登録により生成される `Issue` レコードには以下が設定される：
- 明細から引き継ぐ項目: `tracker`, `status`, `priority`, `subject`, `description`, `estimatedHours`
- 実行時入力から設定する項目: `project`（必須）, `author`（ログインユーザー）, `version`（任意）, `assignee`（任意）, `assigneeGroup`（任意）, `parent`（任意）
- 既定値項目: `doneRatio` = `0`
