# Interface Contract: 親チケット・バージョン・関連チケットのプロジェクト認可契約

**Feature**: `017-issue-cross-project-authz`  
**Date**: 2026-12-16

## 1. 影響を受ける Backend REST API エンドポイント

リクエスト／レスポンスの JSON スキーマ変更はなし。以下の認可・整合性エラー応答契約を強化する。

### `POST /api/issues`・`PUT /api/issues/{id}`

- **`parentId` 権限不足 (`403 Forbidden`)**:
  - 作成時に `parentId` を指定した場合、または更新時に `parentId` を新規設定／別親へ変更した場合に、親チケット所属プロジェクトの `ISSUE_EDIT` 権限を持たないユーザーは `403 Forbidden`（`ErrorResponse`）で拒否される。
  - エラーメッセージに非公開親チケットの題名やプロジェクト名は含めない。
- **`versionId` プロジェクト不一致 (`400 Bad Request`)**:
  - 指定された `versionId` が対象プロジェクト（更新時は更新先プロジェクト）に属さない場合、`400 Bad Request`（`ErrorResponse`: `指定されたバージョンは対象プロジェクトに属していません`）で拒否される。

### `POST /api/issue-templates/{id}/bulk-create`

- **`parentId` 権限不足 (`403 Forbidden`)**:
  - 共通 `parentId` の所属プロジェクトに対して `ISSUE_EDIT` 権限を持たない場合、チケットを 1 件も作成せず `403 Forbidden` を返す。

### `POST /api/issues/import`

- **`parentId` 権限不足 (`403 Forbidden`)**:
  - 新規行での `parentId` 指定、または UPSERT 更新行での `parentId` 新規設定／変更において、親プロジェクトの `ISSUE_EDIT` 権限を持たない行が 1 件でも含まれる場合、全行ロールバックして `403 Forbidden` を返す。

### `POST /api/issues/{id}/relations`

- **`issueToId` 閲覧権限不足 (`403 Forbidden`)**:
  - 関連先チケット（`issueToId`）が非公開プロジェクトに属し、操作ユーザーが閲覧権限を持たない場合、`403 Forbidden` を返し関連レコードを作成しない。
