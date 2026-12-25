# Interface Contracts: カンバンボードの追加 (`028-kanban-board`)

**Date**: 2026-12-23

## 1. Backend REST API Contracts

### 1.1 `GET /api/kanban`

- **認証**: Bearer JWT 必須（未認証時 `401 Unauthorized`）
- **認可**:
  - `projectId` 指定時: 対象プロジェクト不在は `404 Not Found`、閲覧権限なしは `403 Forbidden`。
  - `projectId` 未指定時: 認証ユーザーが閲覧可能なプロジェクトのチケットのみ返却。

#### クエリパラメータ

| パラメータ | 型 | 必須 | 既定値 | 説明 |
| :--- | :--- | :---: | :--- | :--- |
| `projectId` | `Long` | 任意 | なし | プロジェクト ID 絞り込み |
| `trackerId` | `Long` | 任意 | なし | トラッカー ID 絞り込み |
| `priorityId` | `Long` | 任意 | なし | 優先度 ID 絞り込み |
| `assigneeId` | `Long` | 任意 | なし | 担当ユーザー ID 絞り込み |
| `assigneeGroupId` | `Long` | 任意 | なし | 担当グループ ID 絞り込み |
| `unassigned` | `Boolean` | 任意 | なし | `true` の場合未割り当てのみ抽出 |
| `versionId` | `Long` | 任意 | なし | 対象バージョン ID 絞り込み |
| `keyword` | `String` | 任意 | なし | 題名・説明部分一致検索 |
| `includeClosed` | `Boolean` | 任意 | `true` | `false` の場合クローズ済みステータス列を除外 |
| `limit` | `Integer` | 任意 | `500` | 取得上限件数（1〜500） |

#### レスポンス (`200 OK`, `application/json;charset=UTF-8`)

`KanbanResponse`（`data-model.md` 参照）。

---

### 1.2 `PATCH /api/kanban/issues/{issueId}/status`

- **認証**: Bearer JWT 必須（未認証時 `401 Unauthorized`）
- **認可**: 対象チケットの所属プロジェクトに対する `ISSUE_EDIT` 権限必須（権限なしは `403 Forbidden`）
- **リクエストボディ** (`application/json`):

  ```json
  {
    "statusId": 2
  }
  ```

- **レスポンス (`200 OK`, `application/json;charset=UTF-8`)**:

  ```json
  {
    "issueId": 42,
    "statusId": 2,
    "statusName": "進行中",
    "closed": false,
    "doneRatio": 0,
    "overdue": false,
    "changed": true,
    "parentRefreshRequired": false
  }
  ```
  
- **エラー応答**: 共通 `ErrorResponse` 形式（`400` 子持ち親チケット保護・不正 `statusId` / `401` / `403` / `404`）。

---

## 2. Frontend Screen & Ajax Contracts

### 2.1 `GET /kanban`

- **認証**: セッション認証必須（未ログイン時 `/login` リダイレクト）
- **クエリパラメータ**: `projectId`, `trackerId`, `priorityId`, `assignee`, `versionId`（`projectId` 指定時のみ有効）, `keyword`, `includeClosed`（既定 `true`）
- **ナビゲーション導線**:
  - 共通ヘッダー（`fragments/layout.html`）: `カンバン` → `/kanban`
  - プロジェクト詳細（`projects/detail.html`）: `カンバン` ボタン → `/kanban?projectId={id}`

### 2.2 `POST /kanban/issues/{issueId}/status`

- **認証・CSRF**: セッション認証必須＋CSRF トークンヘッダ（`X-CSRF-TOKEN`）必須
- **リクエストボディ** (`application/json`): `{"statusId": 2}`
- **レスポンス**:
  - 成功時: `200 OK` + `KanbanMoveResponseDto` JSON
  - 失敗時: Backend の HTTP ステータス（`400` / `403` / `404` / `500` 等）＋ `{"message": "<エラーメッセージ>"}` JSON
