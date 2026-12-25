# Interface Contract: 初期セットアップ状態確認・初回管理者登録

**Feature**: `013-initial-admin-dashboard` | **Date**: 2026-12-11

## 1. REST API 契約

### `GET /api/health`（既存公開エンドポイントの拡張）

- **認証**: 不要（既存の公開エンドポイント、Constitution Principle I 準拠）
- **Content-Type**: `application/json; charset=UTF-8`

#### レスポンス例（`200 OK`）

```json
{
  "status": "UP",
  "service": "prj-mgr-backend",
  "timestamp": "2026-12-11T16:20:00+09:00",
  "hasUsers": false
}
```

- `hasUsers`: `users` テーブルの全レコード数（`is_active` を問わない）が 1 件以上なら `true`、0 件なら `false`。

### `POST /api/auth/register`（既存公開エンドポイントの挙動拡張）

- **認証**: 不要（変更なし）
- **リクエスト / レスポンス形式**: 変更なし（`RegisterRequest` → `201 Created` `AuthResponse`）
- **挙動**:
  - 登録確定時点で既存ユーザー数が 0 件の場合、`AuthResponse.user.admin = true`（システム管理者）として登録される。
  - 既存ユーザー数が 1 件以上の場合、`AuthResponse.user.admin = false`（一般ユーザー）として登録される。
  - 同時登録リクエストが競合した場合も、最初に確定した 1 名のみ `admin = true` となる。

## 2. フロントエンド画面 UI 契約

### 未ログイン時の登録導線表示（`hasUsers == false` vs `hasUsers == true`）

| 画面 / 要素 | `hasUsers == false`（0 人） | `hasUsers == true`（1 人以上、または取得失敗時） |
| :--- | :--- | :--- |
| ダッシュボード（`/`）案内文言 | 「プロジェクト管理システムを利用するには、ログインまたは新規登録を行ってください。」 | 「プロジェクト管理システムを利用するには、ログインを行ってください。」 |
| ダッシュボード（`/`）本文ボタン | 「ログイン」＋「新規ユーザー登録」を表示 | 「ログイン」のみ表示（「新規ユーザー登録」ボタン非表示） |
| 共通ヘッダー（未ログイン時） | 「ログイン」＋「新規登録」を表示 | 「ログイン」のみ表示（「新規登録」ボタン非表示） |
| ログイン画面（`/login`） | 「アカウントをお持ちでない方はこちら」リンクを表示 | リンク非表示 |
| 新規登録画面（`/register`） | 画面上部に「最初の登録ユーザーはシステム管理者として登録されます。」の案内を表示 | 案内なし（直接アクセスによる一般ユーザー登録自体は引き続き可能） |

### 登録完了メッセージ（`POST /register` 成功時）

- `auth.user().admin() == true` の場合: `successMessage = "システム管理者としてユーザー登録が完了しました。"`
- `auth.user().admin() == false` の場合: `successMessage = "ユーザー登録が完了しました。"`
