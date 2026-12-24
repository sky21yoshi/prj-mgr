# テーブル定義書

`prj-mgr`（プロジェクト管理システム）の PostgreSQL 18 データベースにおける初期テーブル定義です。

- **DDL**: [01_create_tables.sql](../DDL/01_create_tables.sql)
- **初期データ DML**: [01_initial_data.sql](../DML/01_initial_data.sql)

---

## 1. テーブル一覧

| No. | 物理テーブル名 | 論理テーブル名 | 分類 | 概要 |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `users` | ユーザー情報 | ユーザー・権限 | システム利用者のアカウント情報 |
| 2 | `user_groups` | ユーザーグループ | ユーザー・権限 | ユーザーをまとめるグループ定義 |
| 3 | `user_group_members` | グループ所属メンバー | ユーザー・権限 | グループとユーザーの関連付け |
| 4 | `roles` | ロール定義 | ユーザー・権限 | 権限セット（ロール）の定義 |
| 5 | `projects` | プロジェクト | プロジェクト | 管理対象プロジェクト（親子階層対応） |
| 6 | `project_members` | プロジェクトメンバー | プロジェクト | プロジェクトに所属するユーザー |
| 7 | `project_member_roles` | メンバーロール割り当て | プロジェクト | プロジェクトメンバーへのロール付与 |
| 8 | `versions` | バージョン | プロジェクト | マイルストーン／リリースバージョン |
| 9 | `trackers` | トラッカー | マスタ | チケット種別（Feature, Issue 等） |
| 10 | `issue_statuses` | チケットステータス | マスタ | チケットの進行状態と完了フラグ |
| 11 | `priorities` | チケット優先度 | マスタ | チケットの優先度とデフォルト設定 |
| 12 | `issues` | チケット | チケット | 作業・課題管理の基本単位 |
| 13 | `issue_relations` | 関連チケット | チケット | チケット間の依存・関連関係 |
| 14 | `issue_watchers` | チケットウォッチャー | チケット | チケットの更新通知対象ユーザー |
| 15 | `issue_journals` | チケット変更履歴・コメント | チケット | 注記（コメント）および変更差分履歴 |
| 16 | `time_entries` | 作業時間記録 | 工数管理 | プロジェクト／チケットごとの実績工数 |
| 17 | `issue_templates` | チケットテンプレート | チケット | 定型チケット群の雛形定義（グローバル／プロジェクト単位） |
| 18 | `issue_template_items` | チケットテンプレート明細 | チケット | テンプレート内の個別定型チケット定義 |

---

## 2. ER 図

```mermaid
erDiagram
    users ||--o{ user_group_members : "belongs to"
    user_groups ||--o{ user_group_members : "has"
    users ||--o{ project_members : "participates"
    projects ||--o{ project_members : "has"
    project_members ||--o{ project_member_roles : "assigned"
    roles ||--o{ project_member_roles : "defines"

    projects ||--o{ projects : "parent"
    projects ||--o{ versions : "has"
    projects ||--o{ issues : "contains"
    projects ||--o{ time_entries : "tracks"

    trackers ||--o{ issues : "classifies"
    issue_statuses ||--o{ issues : "states"
    priorities ||--o{ issues : "prioritizes"
    versions ||--o{ issues : "targets"
    issues ||--o{ issues : "parent"
    users ||--o{ issues : "author / assignee"

    issues ||--o{ issue_relations : "from / to"
    issues ||--o{ issue_watchers : "watched by"
    users ||--o{ issue_watchers : "watches"
    issues ||--o{ issue_journals : "logs"
    users ||--o{ issue_journals : "writes"

    issues ||--o{ time_entries : "logs"
    users ||--o{ time_entries : "records"
```

---

## 3. テーブル定義詳細

### 3.1 ユーザー・グループ・ロール

#### `users`（ユーザー情報）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | ユーザーID |
| `username` | `VARCHAR(64)` | NO | - | UNIQUE | ログイン用ユーザー名 |
| `email` | `VARCHAR(255)` | NO | - | UNIQUE | メールアドレス |
| `password_hash` | `VARCHAR(255)` | NO | - | - | ハッシュ化パスワード |
| `display_name` | `VARCHAR(128)` | NO | - | - | 表示名 |
| `language` | `VARCHAR(16)` | NO | `'ja'` | - | 言語設定 |
| `is_admin` | `BOOLEAN` | NO | `FALSE` | - | システム管理者フラグ |
| `is_active` | `BOOLEAN` | NO | `TRUE` | - | 有効アカウントフラグ |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

#### `user_groups`（ユーザーグループ）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | グループID |
| `name` | `VARCHAR(128)` | NO | - | UNIQUE | グループ名 |
| `description` | `TEXT` | YES | - | - | グループ説明 |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

#### `user_group_members`（グループ所属メンバー）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `group_id` | `BIGINT` | NO | - | PK, FK → `user_groups(id)` (`ON DELETE CASCADE`) | グループID |
| `user_id` | `BIGINT` | NO | - | PK, FK → `users(id)` (`ON DELETE CASCADE`) | ユーザーID |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 登録日時 |

#### `roles`（ロール定義）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | ロールID |
| `name` | `VARCHAR(64)` | NO | - | UNIQUE | ロール名 |
| `description` | `TEXT` | YES | - | - | ロール説明 |
| `permissions` | `JSONB` | NO | `'[]'::jsonb` | - | 権限コード配列（JSON） |
| `display_order` | `INTEGER` | NO | `0` | - | 表示順 |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

---

### 3.2 プロジェクト・メンバー・バージョン

#### `projects`（プロジェクト）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | プロジェクトID |
| `parent_id` | `BIGINT` | YES | - | FK → `projects(id)` (`ON DELETE SET NULL`) | 親プロジェクトID |
| `identifier` | `VARCHAR(64)` | NO | - | UNIQUE | プロジェクト識別子（URL用等） |
| `name` | `VARCHAR(255)` | NO | - | - | プロジェクト名 |
| `description` | `TEXT` | YES | - | - | プロジェクト概要 |
| `status` | `VARCHAR(32)` | NO | `'ACTIVE'` | - | ステータス（ACTIVE / ARCHIVED 等） |
| `is_public` | `BOOLEAN` | NO | `TRUE` | - | 公開プロジェクトフラグ |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

- **インデックス**: `idx_projects_parent_id` (`parent_id`)

#### `project_members`（プロジェクトメンバー）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | メンバーID |
| `project_id` | `BIGINT` | NO | - | UNIQUE(`project_id`, `user_id`), FK → `projects(id)` (`ON DELETE CASCADE`) | プロジェクトID |
| `user_id` | `BIGINT` | NO | - | UNIQUE(`project_id`, `user_id`), FK → `users(id)` (`ON DELETE CASCADE`) | ユーザーID |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 参加日時 |

#### `project_member_roles`（プロジェクトメンバーのロール割り当て）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `project_member_id` | `BIGINT` | NO | - | PK, FK → `project_members(id)` (`ON DELETE CASCADE`) | プロジェクトメンバーID |
| `role_id` | `BIGINT` | NO | - | PK, FK → `roles(id)` (`ON DELETE CASCADE`) | ロールID |

#### `versions`（バージョン／マイルストーン）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | バージョンID |
| `project_id` | `BIGINT` | NO | - | UNIQUE(`project_id`, `name`), FK → `projects(id)` (`ON DELETE CASCADE`) | プロジェクトID |
| `name` | `VARCHAR(128)` | NO | - | UNIQUE(`project_id`, `name`) | バージョン名 |
| `description` | `TEXT` | YES | - | - | バージョン説明 |
| `due_date` | `DATE` | YES | - | - | 期日 |
| `status` | `VARCHAR(32)` | NO | `'OPEN'` | - | ステータス（OPEN / CLOSED 等） |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

---

### 3.3 マスタ（トラッカー・ステータス・優先度）

#### `trackers`（チケット種別）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | トラッカーID |
| `name` | `VARCHAR(64)` | NO | - | UNIQUE | 種別名（Feature, Issue 等） |
| `description` | `TEXT` | YES | - | - | 種別説明 |
| `display_order` | `INTEGER` | NO | `0` | - | 表示順 |

#### `issue_statuses`（チケットステータス）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | ステータスID |
| `name` | `VARCHAR(64)` | NO | - | UNIQUE | ステータス名 |
| `is_closed` | `BOOLEAN` | NO | `FALSE` | - | 完了扱いフラグ |
| `display_order` | `INTEGER` | NO | `0` | - | 表示順 |

#### `priorities`（チケット優先度）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | 優先度ID |
| `name` | `VARCHAR(64)` | NO | - | UNIQUE | 優先度名 |
| `is_default` | `BOOLEAN` | NO | `FALSE` | - | デフォルト選択フラグ |
| `display_order` | `INTEGER` | NO | `0` | - | 表示順 |

---

### 3.4 チケット・関連・ウォッチャー・履歴

#### `issues`（チケット）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | チケットID |
| `project_id` | `BIGINT` | NO | - | FK → `projects(id)` (`ON DELETE CASCADE`) | 所属プロジェクトID |
| `tracker_id` | `BIGINT` | NO | - | FK → `trackers(id)` | トラッカーID |
| `status_id` | `BIGINT` | NO | - | FK → `issue_statuses(id)` | ステータスID |
| `priority_id` | `BIGINT` | NO | - | FK → `priorities(id)` | 優先度ID |
| `parent_id` | `BIGINT` | YES | - | FK → `issues(id)` (`ON DELETE SET NULL`) | 親チケットID |
| `version_id` | `BIGINT` | YES | - | FK → `versions(id)` (`ON DELETE SET NULL`) | 対象バージョンID |
| `subject` | `VARCHAR(255)` | NO | - | - | 題名 |
| `description` | `TEXT` | YES | - | - | 説明・本文 |
| `author_id` | `BIGINT` | NO | - | FK → `users(id)` | 作成者ID |
| `assignee_id` | `BIGINT` | YES | - | FK → `users(id)` (`ON DELETE SET NULL`) | 担当者ID |
| `assignee_group_id` | `BIGINT` | YES | - | FK → `user_groups(id)` (`ON DELETE SET NULL`) | 担当グループID |
| `start_date` | `DATE` | YES | - | - | 開始予定日（旧「開始日」） |
| `due_date` | `DATE` | YES | - | - | 期日 |
| `actual_start_date` | `DATE` | YES | - | - | 開始日（実績。既存環境向けマイグレーション: `DDL/05_add_issue_actual_dates.sql`） |
| `actual_end_date` | `DATE` | YES | - | - | 完了日（実績。既存環境向けマイグレーション: `DDL/05_add_issue_actual_dates.sql`） |
| `estimated_hours` | `NUMERIC(8, 2)` | YES | - | - | 予定工数（時間） |
| `done_ratio` | `SMALLINT` | NO | `0` | CHECK (`0` 〜 `100`) | 進捗率（%） |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

- **テーブル制約**:
  - `chk_issues_assignee_exclusive`: `CHECK (NOT (assignee_id IS NOT NULL AND assignee_group_id IS NOT NULL))`（個人ユーザーと担当グループの完全排他制約。既存環境向けマイグレーション: `DDL/04_enforce_exclusive_issue_assignee.sql`）
- **インデックス**:
  - `idx_issues_project_id` (`project_id`)
  - `idx_issues_status_id` (`status_id`)
  - `idx_issues_assignee_id` (`assignee_id`)
  - `idx_issues_assignee_group_id` (`assignee_group_id`)
  - `idx_issues_parent_id` (`parent_id`)

#### `issue_relations`（関連チケット）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | 関連ID |
| `issue_from_id` | `BIGINT` | NO | - | UNIQUE(`issue_from_id`, `issue_to_id`, `relation_type`), FK → `issues(id)` (`ON DELETE CASCADE`) | 関連元チケットID |
| `issue_to_id` | `BIGINT` | NO | - | UNIQUE(`issue_from_id`, `issue_to_id`, `relation_type`), FK → `issues(id)` (`ON DELETE CASCADE`) | 関連先チケットID |
| `relation_type` | `VARCHAR(32)` | NO | - | UNIQUE(`issue_from_id`, `issue_to_id`, `relation_type`) | 関連種別（relates / blocks 等） |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |

#### `issue_watchers`（チケットウォッチャー）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `issue_id` | `BIGINT` | NO | - | PK, FK → `issues(id)` (`ON DELETE CASCADE`) | チケットID |
| `user_id` | `BIGINT` | NO | - | PK, FK → `users(id)` (`ON DELETE CASCADE`) | ユーザーID |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 登録日時 |

#### `issue_journals`（チケット変更履歴・コメント）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | 履歴ID |
| `issue_id` | `BIGINT` | NO | - | FK → `issues(id)` (`ON DELETE CASCADE`) | チケットID |
| `user_id` | `BIGINT` | NO | - | FK → `users(id)` | 更新者ID |
| `notes` | `TEXT` | YES | - | - | コメント（注記） |
| `details` | `JSONB` | NO | `'[]'::jsonb` | - | フィールド変更差分（JSON） |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | YES | - | - | コメント最終編集日時（未編集時は NULL） |

- **インデックス**: `idx_issue_journals_issue_id` (`issue_id`)

---

### 3.5 工数管理

#### `time_entries`（作業時間記録）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | 工数記録ID |
| `project_id` | `BIGINT` | NO | - | FK → `projects(id)` (`ON DELETE CASCADE`) | プロジェクトID |
| `issue_id` | `BIGINT` | YES | - | FK → `issues(id)` (`ON DELETE SET NULL`) | チケットID |
| `user_id` | `BIGINT` | NO | - | FK → `users(id)` | 作業者ユーザーID |
| `activity_name` | `VARCHAR(64)` | NO | - | - | 作業分類（開発、設計、調査等） |
| `spent_on` | `DATE` | NO | - | - | 作業日 |
| `hours` | `NUMERIC(8, 2)` | NO | - | CHECK (`hours >= 0`) | 作業時間（時間） |
| `comments` | `VARCHAR(512)` | YES | - | - | 作業メモ |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

- **インデックス**:
  - `idx_time_entries_project_id` (`project_id`)
  - `idx_time_entries_issue_id` (`issue_id`)
  - `idx_time_entries_user_id` (`user_id`)

---

## 4. 初期マスタデータ一覧

[01_initial_data.sql](../DML/01_initial_data.sql) により投入される初期データは以下の通りです。

### `trackers`

| `name` | `description` | `display_order` |
| :--- | :--- | :---: |
| `Feature` | 新機能・機能追加 | 1 |
| `Issue` | 課題・不具合対応 | 2 |
| `Task` | 一般作業タスク | 3 |
| `Support` | サポート・問い合わせ | 4 |

### `issue_statuses`

| `name` | `is_closed` | `display_order` |
| :--- | :---: | :---: |
| 新規 | `FALSE` | 1 |
| 進行中 | `FALSE` | 2 |
| レビュー中 | `FALSE` | 3 |
| 完了 | `TRUE` | 4 |
| 却下 | `TRUE` | 5 |

### `priorities`

| `name` | `is_default` | `display_order` |
| :--- | :---: | :---: |
| 低 | `FALSE` | 1 |
| 通常 | `TRUE` | 2 |
| 高 | `FALSE` | 3 |
| 緊急 | `FALSE` | 4 |

### `roles`

| `name` | `description` | `permissions` | `display_order` |
| :--- | :--- | :--- | :---: |
| 管理者 | プロジェクトの全権限を持つロール | `["PROJECT_MANAGE", "ISSUE_VIEW", "ISSUE_CREATE", "ISSUE_EDIT", "ISSUE_DELETE", "TIME_LOG"]` | 1 |
| 開発者 | チケットの作成・編集・工数記録が可能なロール | `["ISSUE_VIEW", "ISSUE_CREATE", "ISSUE_EDIT", "TIME_LOG"]` | 2 |
| 報告者 | チケットの閲覧・起票が可能なロール | `["ISSUE_VIEW", "ISSUE_CREATE"]` | 3 |
| 閲覧者 | プロジェクト情報の閲覧のみ可能なロール | `["ISSUE_VIEW"]` | 4 |

---

## 補足テーブル: チケットテンプレート関連（マイグレーション: [03_create_issue_templates.sql](../DDL/03_create_issue_templates.sql)）

- **`issue_templates`**: `id`, `project_id`（nullable FK -> `projects.id`）, `name`, `description`, `is_active`, `created_by`（FK -> `users.id`）, `created_at`, `updated_at`
- **`issue_template_items`**: `id`, `template_id`（FK -> `issue_templates.id` `ON DELETE CASCADE`）, `display_order`, `tracker_id`, `status_id`, `priority_id`, `subject`, `description`, `estimated_hours`


---

### 3.6 GitHub リポジトリ連携（`DDL/06_create_github_repositories.sql`）

#### `project_repositories`（プロジェクト連携 GitHub リポジトリ設定）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK | 連携設定 ID |
| `project_id` | `BIGINT` | NO | - | FK → `projects(id)` (`ON DELETE CASCADE`), `UNIQUE` | 対象プロジェクト（1 対 1） |
| `owner` | `VARCHAR(100)` | NO | - | - | GitHub オーナー名 |
| `repo_name` | `VARCHAR(100)` | NO | - | - | GitHub リポジトリ名 |
| `target_branch` | `VARCHAR(255)` | NO | `'main'` | - | 取り込み対象の単一ブランチ名 |
| `encrypted_access_token` | `TEXT` | YES | - | - | AES-256-GCM 暗号化済み PAT（任意） |
| `encrypted_webhook_secret` | `TEXT` | NO | - | - | AES-256-GCM 暗号化済み Webhook シークレット |
| `webhook_token` | `VARCHAR(64)` | NO | - | `UNIQUE` | Webhook 受信パス用 UUID |
| `created_by` | `BIGINT` | NO | - | FK → `users(id)` | 連携設定登録者 |
| `last_webhook_at` | `TIMESTAMPTZ` | YES | - | - | 最終 Webhook 受信日時 |
| `last_webhook_status` | `VARCHAR(64)` | YES | - | - | 最終 Webhook 処理ステータス |
| `last_webhook_message` | `VARCHAR(500)` | YES | - | - | 最終 Webhook 処理メッセージ |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成・更新日時 |

#### `repository_commits`（GitHub 連携コミット履歴）

- PK: `id`、FK: `repository_id` → `project_repositories(id)` (`ON DELETE CASCADE`)、`UNIQUE (repository_id, commit_sha)`、インデックス: `idx_repository_commits_repo_committed (repository_id, committed_at DESC, id DESC)`。

#### `issue_commits`（チケット・コミット紐付け）

- 複合 PK: `(issue_id, commit_id)`、FK: `issue_id` → `issues(id)` (`ON DELETE CASCADE`)、`commit_id` → `repository_commits(id)` (`ON DELETE CASCADE`)、インデックス: `idx_issue_commits_commit_id (commit_id)`。

---

### 3.7 祝日・休日マスタ（`DDL/07_create_holidays.sql`）

#### `holidays`（祝日・休日マスタ）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | 祝日 ID |
| `holiday_date` | `DATE` | NO | - | UNIQUE | 祝日・休日の日付（`YYYY-MM-DD`） |
| `name` | `VARCHAR(128)` | NO | - | - | 祝日・休日名 |
| `holiday_type` | `VARCHAR(32)` | NO | `'NATIONAL'` | CHECK (`IN ('NATIONAL', 'COMPANY', 'OTHER')`) | 休日区分（国民の祝日／会社休日／その他） |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成・更新日時 |

- 初期データ（`DML/01_initial_data.sql` / `DDL/07_create_holidays.sql`）として 2026〜2028 年（3 年分）の日本の国民の祝日（振替休日・国民の休日を含む）を冪等に投入します。


---

## `issue_attachments`（チケット添付ファイル）

| カラム名 | 型 | NULL | デフォルト / 制約 | 説明 |
| :--- | :--- | :---: | :--- | :--- |
| `id` | `BIGINT` | NO | `PRIMARY KEY (IDENTITY)` | 添付ファイル ID |
| `issue_id` | `BIGINT` | NO | `REFERENCES issues (id) ON DELETE CASCADE` | 所属チケット ID |
| `uploader_id` | `BIGINT` | NO | `REFERENCES users (id)` | アップロード者ユーザー ID |
| `file_name` | `VARCHAR(255)` | NO | | 無害化済みの元ファイル名 |
| `content_type` | `VARCHAR(128)` | NO | | 正規化済み MIME タイプ |
| `file_size` | `BIGINT` | NO | `CHECK (file_size > 0)` | ファイルサイズ（バイト数） |
| `description` | `VARCHAR(500)` | YES | | 任意の説明文 |
| `content` | `BYTEA` | NO | | ファイル本体バイナリ |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | 登録日時 |

- インデックス: `idx_issue_attachments_issue_id (issue_id, created_at, id)`
- 既存 DB マイグレーション: `DDL/08_create_issue_attachments.sql`

---

### 3.8 Wiki（ドキュメント・議事録管理：`DDL/10_create_wiki_tables.sql`）

#### `wiki_pages`（プロジェクト Wiki ページ）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | Wiki ページ ID |
| `project_id` | `BIGINT` | NO | - | FK → `projects(id)` (`ON DELETE CASCADE`) | 所属プロジェクト ID |
| `parent_id` | `BIGINT` | YES | `NULL` | FK → `wiki_pages(id)` (`ON DELETE SET NULL`) | 親ページ ID |
| `title` | `VARCHAR(200)` | NO | - | `UNIQUE (project_id, title)` | ページタイトル（プロジェクト内一意） |
| `content` | `TEXT` | NO | `''` | - | マークダウン本文（空許可） |
| `version` | `INTEGER` | NO | `1` | `CHECK (version >= 1)` | 現在版番号（楽観ロック兼用） |
| `author_id` | `BIGINT` | NO | - | FK → `users(id)` | 作成者ユーザー ID |
| `updated_by_id` | `BIGINT` | NO | - | FK → `users(id)` | 最終更新者ユーザー ID |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成・最終更新日時 |

- インデックス: `idx_wiki_pages_project_id (project_id)`, `idx_wiki_pages_parent_id (parent_id)`

#### `wiki_page_revisions`（プロジェクト Wiki ページ版履歴）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | リビジョン ID |
| `wiki_page_id` | `BIGINT` | NO | - | FK → `wiki_pages(id)` (`ON DELETE CASCADE`) | 対象 Wiki ページ ID |
| `version` | `INTEGER` | NO | - | `UNIQUE (wiki_page_id, version)` | 版番号（1 始まり連番） |
| `title` | `VARCHAR(200)` | NO | - | - | 当該版タイトル |
| `content` | `TEXT` | NO | `''` | - | 当該版本文 |
| `change_comment` | `VARCHAR(255)` | YES | `NULL` | - | 変更コメント（任意） |
| `author_id` | `BIGINT` | NO | - | FK → `users(id)` | 更新者ユーザー ID |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 記録日時 |

- インデックス: `idx_wiki_page_revisions_page_id (wiki_page_id)`, `idx_wiki_page_revisions_created_at (created_at)`

---

### 3.9 ニュース（お知らせ）・コメント（`DDL/11_create_news_tables.sql`）

#### `news`（ニュース記事）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | ニュース ID |
| `project_id` | `BIGINT` | YES | `NULL` | FK → `projects(id)` (`ON DELETE CASCADE`) | 所属プロジェクト ID（`NULL` 時はシステム全体のお知らせ） |
| `title` | `VARCHAR(200)` | NO | - | - | タイトル（必須・最大 200 文字） |
| `summary` | `VARCHAR(500)` | YES | `NULL` | - | 要約（任意・最大 500 文字） |
| `content` | `TEXT` | YES | `NULL` | - | 本文（マークダウン形式・任意） |
| `pinned` | `BOOLEAN` | NO | `FALSE` | - | ピン留めフラグ |
| `author_id` | `BIGINT` | NO | - | FK → `users(id)` | 投稿者ユーザー ID |
| `created_at` / `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成・最終更新日時 |

- インデックス: `idx_news_project_id (project_id)`, `idx_news_pinned_created_at (pinned DESC, created_at DESC, id DESC)`, `idx_news_created_at (created_at DESC)`

#### `news_comments`（ニュースコメント）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | コメント ID |
| `news_id` | `BIGINT` | NO | - | FK → `news(id)` (`ON DELETE CASCADE`) | 対象ニュース ID |
| `user_id` | `BIGINT` | NO | - | FK → `users(id)` | 投稿者ユーザー ID |
| `content` | `TEXT` | NO | - | - | コメント本文（マークダウン形式・必須） |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 投稿日時 |
| `updated_at` | `TIMESTAMPTZ` | YES | `NULL` | - | 編集日時（未編集時は `NULL`） |

- インデックス: `idx_news_comments_news_id_created_at (news_id, created_at ASC, id ASC)`
