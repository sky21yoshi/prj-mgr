# API & UI Contracts: マイルストーンのステータス変更機能

**Feature**: `035-milestone-status-change`  
**Date**: 2026-12-28

## 1. Backend REST API 契約

### 1.1 マイルストーンのステータスのみ更新（新設）

- **Endpoint**: `PATCH /api/projects/{projectId}/versions/{versionId}/status`
- **Authentication**: Bearer JWT 必須
- **Authorization**: 対象プロジェクトの `PROJECT_MANAGE` 権限（またはシステム管理者）

**Request Body (`application/json`)**:
```json
{
  "status": "CLOSED"
}
```

**Response (`200 OK`, `application/json`)**:
```json
{
  "id": 7,
  "projectId": 1,
  "name": "v1.0",
  "description": "初回リリース",
  "dueDate": "2026-12-31",
  "status": "CLOSED",
  "createdAt": "2026-12-01T00:00:00+09:00",
  "updatedAt": "2026-12-28T16:30:00+09:00"
}
```

**Error Responses (`ErrorResponse`)**:
- `400 Bad Request`: `status` が未指定、または `OPEN` / `LOCKED` / `CLOSED` 以外の不正値
- `401 Unauthorized`: 未認証・トークン無効
- `403 Forbidden`: `PROJECT_MANAGE` 権限なし
- `404 Not Found`: プロジェクトまたはバージョンが存在しない（別プロジェクト所属含む）

### 1.2 既存 API の拡張・検証強化

| Endpoint | 変更内容 |
| :--- | :--- |
| `POST /api/projects/{projectId}/versions` | `status` 指定時の `OPEN` / `LOCKED` / `CLOSED` ホワイトリスト検証を追加（未指定時は `OPEN`） |
| `PUT /api/projects/{projectId}/versions/{versionId}` | `status` 指定時の `OPEN` / `LOCKED` / `CLOSED` ホワイトリスト検証を追加 |
| `GET /api/projects/{id}` | レスポンスに `canManage`（boolean）を追加 |
| `GET /api/projects/{projectId}/roadmap` | レスポンスに `canManageVersions`（boolean）を追加 |
| `POST /api/issues`, `PUT /api/issues/{id}`, `POST /api/issues/bulk-edit`, `POST /api/issues/import`, `POST /api/issue-templates/{id}/bulk-create` | ロック／完了状態バージョンへの新規割当・付け替え時に `400 Bad Request` を返却（既存割当の維持・解除は許可） |

---

## 2. Frontend Web ルート契約

### 2.1 プロジェクト詳細画面からのステータス変更（新設）

- **Route**: `POST /projects/{id}/versions/{versionId}/status`
- **Form Params**: `status` (`OPEN` / `LOCKED` / `CLOSED`), CSRF トークン
- **Behavior**:
  - `BackendApiClient#updateVersionStatus` を呼び出す。
  - 成功時: フラッシュ属性 `successMessage = "マイルストーンのステータスを更新しました。"` を設定し `redirect:/projects/{id}`。
  - 失敗時（`BackendApiException`）: フラッシュ属性 `errorMessage` を設定し `redirect:/projects/{id}`。

### 2.2 ロードマップ画面からのステータス変更（新設）

- **Route**: `POST /projects/{projectId}/roadmap/versions/{versionId}/status`
- **Form Params**: `status` (`OPEN` / `LOCKED` / `CLOSED`), `includeClosed` (任意), `trackerId` (任意), CSRF トークン
- **Behavior**:
  - `BackendApiClient#updateVersionStatus` を呼び出す。
  - 成功時: フラッシュ属性 `successMessage = "マイルストーンのステータスを更新しました。"` を設定し、元のフィルタ条件（`includeClosed`, `trackerId`）を保持した `redirect:/projects/{projectId}/roadmap` へ遷移。
  - 失敗時（`BackendApiException`）: フラッシュ属性 `errorMessage` を設定し、`redirect:/projects/{projectId}/roadmap` へ遷移。

---

## 3. UI 契約（確認ダイアログ・表示制御）

- **表示制御**:
  - ロードマップ画面（`projects/roadmap.html`）: `roadmap.canManageVersions == true` の場合のみ各バージョンカードにステータス選択 `<select>`＋「変更」ボタンを表示。
  - プロジェクト詳細画面（`projects/detail.html`）: `project.canManage == true` の場合のみバージョン一覧のステータス変更フォーム・編集フォーム・追加フォームを表示。
- **確認ダイアログ（`js/milestone-status.js`）**:
  - `data-milestone-status-form` 付与フォーム送信時、選択値が `CLOSED` かつ `data-current-status != 'CLOSED'` の場合に確認ダイアログを表示。
  - `data-open-issue-count > 0` の場合: `未完了チケットが {N} 件残っています。マイルストーン「{name}」を完了にしてもよろしいですか？`
  - それ以外の場合: `マイルストーン「{name}」を完了にしてもよろしいですか？`
- **チケット書き込み画面のバージョン選択肢**:
  - `issues/form.html`・`issues/bulk-form.html`・`issues/bulk-edit.html`: `v.status == 'OPEN'` のみ選択候補に表示（編集時に既存チケットが `LOCKED`/`CLOSED` バージョンに紐づいている場合のみ現在値を維持表示）。
