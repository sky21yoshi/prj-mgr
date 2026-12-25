# Interface Contracts: チケットテンプレート登録およびテンプレート一括チケット登録

**Feature**: `004-issue-template-bulk-create`
**Date**: 2026-12-03

## 1. バックエンド REST API 契約

### `GET /api/issue-templates`

- **クエリパラメータ**: `projectId` (`Long`, optional), `activeOnly` (`Boolean`, optional, default `false`)
- **認可**: Bearer JWT 必須。`projectId` 指定時は閲覧権限検証後に「グローバル＋指定プロジェクト専用」を返却。
- **レスポンス (`200 OK`)**: `List<IssueTemplateResponse>`

### `GET /api/issue-templates/{id}`

- **認可**: グローバルまたは閲覧可能なプロジェクトのテンプレートのみ返却（権限外は `403`、不存在は `404`）。
- **レスポンス (`200 OK`)**: `IssueTemplateResponse`（`items` リストを含む）

### `POST /api/issue-templates` / `PUT /api/issue-templates/{id}`

- **認可**:
  - `projectId == null`（グローバル）: システム管理者のみ（`403`）
  - `projectId != null`（プロジェクト専用）: システム管理者または対象プロジェクトの `PROJECT_MANAGE` 権限（`403`）
- **リクエストボディ (`IssueTemplateRequest`)**:
  - `projectId` (`Long`, optional)
  - `name` (`String`, `@NotBlank`, max 255)
  - `description` (`String`, optional)
  - `active` (`Boolean`, optional, default `true`)
  - `items` (`List<IssueTemplateItemRequest>`, `@NotEmpty`): 各要素に `trackerId` (not null), `statusId` (not null), `priorityId` (not null), `subject` (`@NotBlank`, max 255), `description`, `estimatedHours` (>= 0), `displayOrder`
- **レスポンス**: `201 Created`（作成時）/ `200 OK`（更新時）`IssueTemplateResponse`

### `DELETE /api/issue-templates/{id}`

- **認可**: 作成・編集と同等の管理権限。
- **レスポンス**: `204 No Content`

### `POST /api/issue-templates/{id}/bulk-create`

- **認可**: 対象 `projectId` に対して `ISSUE_CREATE` 権限必須（`403`）。
- **検証ルール**:
  - テンプレートが存在し `active == true` であること（無効時は `400 Bad Request`）。
  - テンプレートの `projectId` が `null` またはリクエストの `projectId` と一致すること（他プロジェクト専用時は `403` または `400` で拒否）。
  - `versionId` 指定時は対象プロジェクトに属するバージョンであること。
  - `parentId` 指定時は親チケットが存在すること。
- **リクエストボディ (`BulkIssueCreateRequest`)**:
  - `projectId` (`Long`, `@NotNull`)
  - `versionId` (`Long`, optional)
  - `assigneeId` (`Long`, optional)
  - `assigneeGroupId` (`Long`, optional)
  - `parentId` (`Long`, optional)
- **レスポンス (`201 Created`)**: `BulkIssueCreateResponse` (`createdCount`, `issues`: `List<IssueResponse>`)
- **原子性**: トランザクション内で全明細を起票し、1 件でも失敗した場合は全件ロールバックする。

---

## 2. フロントエンド画面契約

### ナビゲーション導線

- `fragments/layout.html`: ログイン済みヘッダーに「テンプレート」（`/issue-templates`）リンクを追加。
- `issues/list.html`: ヘッダーアクションに「テンプレート一括起票」（`/issues/bulk-new`）ボタンを追加。

### テンプレート管理画面 (`/issue-templates`, `/issue-templates/new`, `/issue-templates/{id}/edit`)

- `GET /issue-templates`: テンプレート一覧（テンプレート名、適用範囲、明細数、状態、編集・削除・一括起票リンク）
- `GET /issue-templates/new`・`GET /issue-templates/{id}/edit`: テンプレート登録・編集フォーム（動的に明細行を追加・削除可能）
- `POST /issue-templates`・`POST /issue-templates/{id}`・`POST /issue-templates/{id}/delete`: PRG パターンで処理し、エラー時は入力保持またはエラーメッセージ表示

### テンプレート一括チケット登録画面 (`/issues/bulk-new`, `POST /issues/bulk-new`)

- `GET /issues/bulk-new`:
  - クエリパラメータ `projectId`, `templateId`（任意・初期選択用）
  - 入力項目: `対象プロジェクト *`, `テンプレート *`（利用可能な有効テンプレートのみ表示）, `対象バージョン`, `担当者（ユーザー）`, `担当グループ`, `親チケット番号（任意）`（`/issues/{id}/summary` で題名プレビュー）
- `POST /issues/bulk-new`:
  - 一括起票を実行し、Flash 属性 `bulkCreatedIssues` および `successMessage`（「N 件のチケットを一括登録しました。」）を設定して `/issues/bulk-new` へリダイレクト（作成されたチケット一覧と `/issues/{id}` へのリンクを表示）。
