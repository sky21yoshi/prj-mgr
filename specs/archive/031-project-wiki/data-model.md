# Data Model: Wiki（ドキュメント・議事録管理）の実装 (`031-project-wiki`)

**Date**: 2026-12-24
**Feature**: [spec.md](spec.md)

## 1. データベーススキーマ（DDL / マイグレーション）

- `DDL/01_create_tables.sql` へのテーブル定義追記および既存 DB 向け冪等マイグレーション `DDL/10_create_wiki_tables.sql` を作成する。

### 1.1 `wiki_pages` テーブル

| カラム名 | 型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | Wiki ページ ID |
| `project_id` | `BIGINT` | NO | - | FK → `projects(id)` (`ON DELETE CASCADE`) | 所属プロジェクト ID |
| `parent_id` | `BIGINT` | YES | `NULL` | FK → `wiki_pages(id)` (`ON DELETE SET NULL`) | 親ページ ID（ルート時は NULL） |
| `title` | `VARCHAR(200)` | NO | - | `UNIQUE (project_id, title)` | ページタイトル（プロジェクト内一意） |
| `content` | `TEXT` | NO | `''` | - | マークダウン本文（空許可） |
| `version` | `INTEGER` | NO | `1` | `CHECK (version >= 1)` | 現在の版番号（楽観ロック兼用） |
| `author_id` | `BIGINT` | NO | - | FK → `users(id)` | 作成者ユーザー ID |
| `updated_by_id` | `BIGINT` | NO | - | FK → `users(id)` | 最終更新者ユーザー ID |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 最終更新日時 |

- インデックス: `idx_wiki_pages_project_id (project_id)`, `idx_wiki_pages_parent_id (parent_id)`

### 1.2 `wiki_page_revisions` テーブル

| カラム名 | 型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | リビジョン ID |
| `wiki_page_id` | `BIGINT` | NO | - | FK → `wiki_pages(id)` (`ON DELETE CASCADE`) | 対象 Wiki ページ ID |
| `version` | `INTEGER` | NO | - | `UNIQUE (wiki_page_id, version)` | 版番号（1 始まりの連番） |
| `title` | `VARCHAR(200)` | NO | - | - | 当該版時点のページタイトル |
| `content` | `TEXT` | NO | `''` | - | 当該版時点のマークダウン本文 |
| `change_comment` | `VARCHAR(255)` | YES | `NULL` | - | 変更コメント（任意） |
| `author_id` | `BIGINT` | NO | - | FK → `users(id)` | 当該版の更新者ユーザー ID |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 記録日時 |

- インデックス: `idx_wiki_page_revisions_page_id (wiki_page_id)`, `idx_wiki_page_revisions_created_at (created_at)`

---

## 2. Backend DTO 定義

### `WikiPageRequest`（作成・更新共通）

| フィールド | 型 | バリデーション | 説明 |
| :--- | :--- | :--- | :--- |
| `title` | `String` | `@NotBlank`, `@Size(max = 200)` | ページタイトル（前後空白トリム） |
| `content` | `String` | 任意（`null` 時は `""` 扱い） | マークダウン本文 |
| `parentId` | `Long` | 任意 | 親ページ ID（同一プロジェクト内・循環禁止） |
| `changeComment` | `String` | `@Size(max = 255)` | 変更コメント（任意） |
| `expectedVersion` | `Integer` | 更新時必須（作成時は無視） | 編集開始時の版番号（楽観ロック検証用） |

### `WikiPageListItemResponse`

- `id`, `projectId`, `parentId`, `title`, `version`, `updatedById`, `updatedByName`, `updatedAt`, `depth`（階層深さ 0 始まり）

### `WikiPageResponse`

- `id`, `projectId`, `projectName`, `parentId`, `parentTitle`, `title`, `content`, `version`, `authorId`, `authorName`, `updatedById`, `updatedByName`, `createdAt`, `updatedAt`, `breadcrumbs` (`List<WikiBreadcrumb>`), `children` (`List<WikiBreadcrumb>`), `canEdit` (`boolean`), `canDelete` (`boolean`), `unchanged` (`boolean`)

### `WikiRevisionResponse`

- `id`, `wikiPageId`, `version`, `title`, `content`, `changeComment`, `authorId`, `authorName`, `createdAt`

### `WikiDiffResponse` / `WikiDiffLine`

- `WikiDiffResponse`: `wikiPageId`, `fromVersion`, `toVersion`, `fromTitle`, `toTitle`, `lines` (`List<WikiDiffLine>`)
- `WikiDiffLine`: `type` (`"EQUAL"` / `"ADDED"` / `"REMOVED"`), `oldLineNumber` (`Integer`), `newLineNumber` (`Integer`), `text` (`String`)

---

## 3. バリデーション・状態遷移ルール

1. **タイトル正規化・一意性**:
   - `title.trim()` が空または 200 文字超過時は `400 Bad Request`。
   - 同一プロジェクト内で他ページとタイトル重複時は `409 Conflict`。
2. **親ページ検証**:
   - `parentId != null` の場合、親ページが同一プロジェクトに存在しなければ `404 Not Found`（他プロジェクト指定防止）。
   - 親ページが自身または自身の子孫に該当する場合は `400 Bad Request`（循環参照防止）。
3. **楽観ロック・変更なし判定（更新時）**:
   - `expectedVersion == null` は `400 Bad Request`。
   - `!page.getVersion().equals(expectedVersion)` は `409 Conflict`（他ユーザーによる先行更新）。
   - `title`・`content`・`parentId` がすべて現行値と一致する場合は DB 更新・リビジョン追加を行わず、`unchanged = true` を返却。
   - いずれかが変更されている場合は `version = currentVersion + 1` で `wiki_pages` を更新し、新 `wiki_page_revisions` を追加。
4. **過去版復元**:
   - 指定 `version` のリビジョンが存在しない場合は `404 Not Found`。
   - 復元対象タイトルが他ページと重複する場合は `409 Conflict`。
   - 新版 `currentVersion + 1` を作成してタイトル・本文を復元し、変更コメント未指定時は `"版 v{version} へ復元"` を記録。
5. **削除と子ページ保護**:
   - 削除前に `wiki_pages.parent_id = NULL` へ更新して子ページをルート階層へ昇格させ、その後対象ページを削除（`wiki_page_revisions` は CASCADE 削除）。
6. **権限マトリクス**:
   - 閲覧・一覧・履歴・差分・エクスポート: `requireProjectView(project, userId)`
   - 作成・編集・復元: `requireProjectPermission(projectId, userId, "ISSUE_EDIT")`
   - 削除: `hasProjectPermission(projectId, userId, "ISSUE_DELETE") || hasProjectPermission(projectId, userId, "PROJECT_MANAGE")`（システム管理者は `hasProjectPermission` が `true`）
