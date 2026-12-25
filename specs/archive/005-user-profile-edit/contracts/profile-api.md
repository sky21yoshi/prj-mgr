# API & UI Contracts: ユーザー情報編集機能

**Feature**: `005-user-profile-edit`  
**Date**: 2026-12-04

## 1. Backend REST API (`/api/users/me`)

すべてのエンドポイントは Bearer JWT 認証を必須とします。エラー応答は既存の共通 `ErrorResponse` 形式に準拠します。

### 1.1 プロフィール・参加プロジェクトロール取得

- **Method / Path**: `GET /api/users/me/profile`
- **Response (`200 OK`)**: `UserProfileResponse`

```json
{
  "user": {
    "id": 2,
    "username": "alice",
    "email": "alice@example.com",
    "displayName": "Alice",
    "language": "ja",
    "admin": false,
    "active": true
  },
  "projectRoles": [
    {
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "projectIdentifier": "sample",
      "currentRoles": [
        { "id": 2, "name": "開発者", "displayOrder": 2 }
      ],
      "addableRoles": [
        { "id": 3, "name": "報告者", "displayOrder": 3 },
        { "id": 4, "name": "閲覧者", "displayOrder": 4 }
      ]
    }
  ]
}
```

### 1.2 基本情報・システム権限更新

- **Method / Path**: `PUT /api/users/me`
- **Request Body**: `UpdateProfileRequest`

| フィールド | 型 | 必須 | 制約 |
| :--- | :--- | :---: | :--- |
| `displayName` | `string` | ○ | 空白不可、最大128文字 |
| `email` | `string` | ○ | メール形式、最大255文字 |
| `language` | `string` | ○ | 空白不可、最大16文字 |
| `admin` | `boolean` | - | `false`（降格または維持）または現在の値と同じ場合のみ許可。`false -> true` への変更は `403 Forbidden` |

- **Response (`200 OK`)**: 更新後の `UserResponse`
- **Errors**:
  - `400 Bad Request`: バリデーションエラー
  - `403 Forbidden`: 一般ユーザーによる `admin: true` 指定（権限昇格試行）
  - `409 Conflict`: 他ユーザーが既に使用しているメールアドレス

### 1.3 パスワード変更

- **Method / Path**: `PUT /api/users/me/password`
- **Request Body**: `ChangePasswordRequest`

| フィールド | 型 | 必須 | 制約 |
| :--- | :--- | :---: | :--- |
| `currentPassword` | `string` | ○ | 現在のパスワードと一致すること |
| `newPassword` | `string` | ○ | 8〜128文字 |
| `confirmPassword` | `string` | ○ | `newPassword` と一致すること |

- **Response (`204 No Content`)**
- **Errors**:
  - `400 Bad Request`: 現在のパスワード不一致、確認用パスワード不一致、文字数不足

### 1.4 参加プロジェクトへの下位ロール追加

- **Method / Path**: `POST /api/users/me/projects/{projectId}/roles`
- **Request Body**: `AddProjectRoleRequest`

| フィールド | 型 | 必須 | 制約 |
| :--- | :--- | :---: | :--- |
| `roleId` | `number` | ○ | 追加するロール ID |

- **Response (`200 OK`)**: 更新後の `ProjectMemberResponse`（または最新の `UserProfileResponse` / `ProjectRoleSummary`）
- **Errors**:
  - `403 Forbidden`: 未参加プロジェクト、または現在の最上位ロールより上位のロール（`displayOrder < minOrder`）を指定した場合
  - `404 Not Found`: プロジェクトまたはロールが存在しない場合

---

## 2. Frontend Routes (`/profile`)

| Method / Path | 概要 | 備考 |
| :--- | :--- | :--- |
| `GET /profile` | ユーザー情報変更画面の表示 | ヘッダーのユーザー名リンクからの遷移先 |
| `POST /profile` | 基本情報・システム権限の更新 | 成功時は `SessionAuthHelper` でセッション上の `UserDto` を更新し、`/profile` へリダイレクト |
| `POST /profile/password` | パスワード変更の実行 | 成功時はセッションを維持したまま `/profile` へリダイレクトし成功メッセージ表示 |
| `POST /profile/projects/{projectId}/roles` | 参加プロジェクトへの下位ロール追加 | 成功時は `/profile` へリダイレクトし成功メッセージ表示 |
