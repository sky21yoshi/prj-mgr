# Interface Contracts: 管理者による他ユーザーのパスワード初期化

**Feature**: `003-admin-password-reset`
**Date**: 2026-12-03

## 1. バックエンド REST API 契約

### `POST /api/users/{id}/reset-password`

システム管理者が指定した他の有効ユーザーのパスワードをランダムな一時パスワードへ初期化する。

- **認証・認可**:
  - Bearer JWT 認証必須（未認証時は `401 Unauthorized`）
  - システム管理者（`User.admin == true`）のみ実行可能（非管理者は `403 Forbidden`）
- **パスパラメータ**:
  - `id` (`Long`): 初期化対象ユーザーの ID
- **リクエストボディ**: なし（空）
- **ビジネスルール・エラー応答**:
  - 対象ユーザーが存在しない場合: `404 Not Found` (`ErrorResponse`)
  - `id` が操作実行ユーザー自身の ID と一致する場合: `400 Bad Request` (`ErrorResponse`, `"自分自身のパスワードは初期化できません"`)
  - 対象ユーザーが非アクティブ（`active == false`）の場合: `400 Bad Request` (`ErrorResponse`, `"無効化されたユーザーのパスワードは初期化できません"`)
- **成功レスポンス (`200 OK`)**:

  ```json
  {
    "userId": 2,
    "username": "yoshi",
    "temporaryPassword": "<12文字のランダム英大小文字数字>"
  }
  ```

- **ログ保護**:
  - レスポンスボディは `HttpLoggingFilter` および `RestClientLoggingInterceptor` により `<masked>` とし、一時パスワード平文・ハッシュ値をログ出力しない。

---

## 2. フロントエンド画面契約

### 共通ナビゲーション (`fragments/layout.html`)

- `currentUser != null && currentUser.admin` の場合のみ、ヘッダーに「ユーザー管理」（`GET /admin/users`）リンクを表示する。

### `GET /admin/users`（ユーザー管理画面）

- **認可**:
  - 未認証時はログイン画面へリダイレクト。
  - ログインユーザーが管理者でない場合（`!currentUser.admin`）は権限エラーメッセージを設定しトップ画面（`/`）へリダイレクトする。
- **モデル属性**:
  - `currentUser`: ログインユーザー情報
  - `users`: `List<UserDto>`（`GET /api/users` より取得）
  - `resetResult`: `PasswordResetResponseDto`（`POST` 後の Flash 属性経由でのみ存在し、再読み込み時は `null`）
- **画面要素 (`templates/admin/users.html`)**:
  - `resetResult != null` のとき、対象ユーザー名と一時パスワードを 1 回限りの注意文とともに表示する。
  - ユーザー一覧テーブルに `ID` / `ユーザー名` / `表示名` / `メールアドレス` / `権限` / `状態` / `操作` を表示する。
  - 操作列は「`u.id != currentUser.id && u.active`」のユーザーにのみ「パスワード初期化」フォームボタン（CSRF トークン付き、`POST /admin/users/{id}/reset-password`）を表示する。

### `POST /admin/users/{id}/reset-password`

- **処理**:
  - 管理者確認後、`BackendApiClient#resetUserPassword(token, id)` を実行する。
  - 成功時は `RedirectAttributes.addFlashAttribute("resetResult", result)` および `successMessage` を設定し、`redirect:/admin/users` へリダイレクトする。
  - エラー時（`BackendApiException`）は `errorMessage` を Flash 属性へ設定し、`redirect:/admin/users` へリダイレクトする。
