[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-05: ユーザー管理画面 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-05` |
| 画面名 | ユーザー管理 |
| URL・HTTP メソッド | `GET /admin/users`（一覧表示）<br>`POST /admin/users/{id}/reset-password`（パスワード初期化実行） |
| テンプレートパス | `frontend/src/main/resources/templates/admin/users.html`（共通部品: `fragments/layout.html`） |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.AdminUserController` (`list`, `resetPassword`) |
| 認証・権限要件 | ログイン必須（`sessionAuthHelper.requireToken(session)`）かつ **システム管理者（`currentUser.admin() == true`）のみ** アクセス可能。 |
| 概要 | システム管理者向けに全登録ユーザーの一覧を表示し、他ユーザーのパスワードをランダムな一時パスワード（12 文字）へ初期化する画面。発行された一時パスワードは PRG パターンの Flash 属性により 1 回限り表示される。 |

---

## 2. レイアウト構成

![SCR-05: ユーザー管理画面 詳細設計書](images/SCR-05_admin_users.png)

### 主要セクション解説

1. **共通ヘッダー（`fragments/layout :: header`）**
   - システム管理者（`currentUser.admin == true`）の場合に「ユーザー管理」リンクが表示される。
2. **アラート領域（`fragments/layout :: alerts`）**
   - パスワード初期化成功時の `ユーザー「<username>」のパスワードを初期化しました。` やエラーメッセージを表示。
3. **一時パスワード表示カード（`resetResult != null` 時のみ表示）**
   - パスワード初期化直後のリダイレクト 1 回目のみ Flash 属性経由で表示される強調カード（`border-left: 4px solid #2b6cb0`）。対象ユーザー名と 12 文字の一時パスワード（`<code>` 表示）、およびリロード・遷移で消える旨の注意文を表示。
4. **ユーザー一覧カード**
   - 全登録ユーザーの ID・ユーザー名・表示名・メールアドレス・権限・状態・操作をテーブル表示。本人および無効ユーザーは初期化対象外としてテキスト表示する。

---

## 3. 項目定義

### A. 一時パスワード表示カード（`th:if="${resetResult != null}"`）

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ページタイトル | なし（`<title>`） | テキスト | - | `ユーザー管理 - prj-mgr` | - | `fragments/layout :: head('ユーザー管理')` |
| 対象ユーザー | なし（`<strong>`） | テキスト | - | `${resetResult.username}` | - | `resetResult != null` 時のみ表示 |
| 一時パスワード | なし（`<code>`） | コード表示テキスト | - | `${resetResult.temporaryPassword}` | 英大文字・英小文字・数字を含む 12 文字（誤認しやすい文字 `I,O,l,0,1` を除外して生成） | `resetResult != null` 時のみ 1 回限り表示（リロードで消滅） |
| 注意文 | なし（`<p>`） | テキスト | - | `この一時パスワードは一度だけ表示されます。ページを再読み込みまたは移動すると消えるため、必ず控えて対象ユーザーへ共有してください。` | - | `resetResult != null` 時のみ表示 |

### B. ユーザー一覧テーブル

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ID | なし（`<td>`） | テキスト | - | `${u.id}` | - | `users` の各行に表示 |
| ユーザー名 | なし（`<td>`） | テキスト | - | `${u.username}` | - | 同上 |
| 表示名 | なし（`<td>`） | テキスト | - | `${u.displayName}` | - | 同上 |
| メールアドレス | なし（`<td>`） | テキスト | - | `${u.email}` | - | 同上 |
| 権限 | なし（`.badge` / `.muted`） | バッジ / テキスト | - | `u.admin == true`: `管理者`（バッジ）<br>`u.admin == false`: `一般`（ミュートテキスト） | - | 同上 |
| 状態 | なし（`.badge` / `.muted`） | バッジ / テキスト | - | `u.active == true`: `有効`（バッジ）<br>`u.active == false`: `無効`（ミュートテキスト） | - | 同上 |
| 操作（初期化ボタン） | なし（`button[type="submit"]`） | 送信ボタン | - | `パスワード初期化` | フォーム送信時に確認ダイアログを表示 | `u.id != currentUser.id && u.active` の場合のみ表示（送信先: `POST /admin/users/{id}/reset-password`、`_csrf` 自動付与） |
| 操作（本人表示） | なし（`.muted`） | テキスト | - | `本人（対象外）` | - | `u.id == currentUser.id` の場合のみ表示 |
| 操作（無効ユーザー表示） | なし（`.muted`） | テキスト | - | `無効ユーザー（対象外）` | - | `u.id != currentUser.id && !u.active` の場合のみ表示 |

※外部 JavaScript ファイルは使用しておらず、インラインの `onsubmit="return confirm(...)"` のみを使用する。

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | JS 動作 | サーバー処理フロー | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- | :--- |
| 初期表示 | `GET /admin/users` | なし | 1. `sessionAuthHelper.requireToken(session)` で認証確認<br>2. `currentUser == null \|\| !currentUser.admin()` の場合、権限エラーを Flash 設定してホームへリダイレクト<br>3. `apiClient.listUsers(token)` で全ユーザー一覧を取得しモデルに設定 | 管理者: `admin/users` テンプレート描画（HTTP 200）<br>非管理者: `redirect:/`（SCR-01） |
| パスワード初期化 | 「パスワード初期化」ボタン押下（`POST /admin/users/{id}/reset-password`） | `onsubmit="return confirm('このユーザーのパスワードを初期化しますか？');"` によりブラウザ標準の確認ダイアログを表示。キャンセル時は送信中止。 | 1. 認証およびシステム管理者権限を検証<br>2. `apiClient.resetUserPassword(token, id)` を実行<br>3. 成功時、PRG パターンで Flash 属性に `resetResult`（一時パスワード含む）および `successMessage = "ユーザー「" + result.username() + "」のパスワードを初期化しました。"` を設定 | `redirect:/admin/users`（PRG パターンにより、リロード時は `resetResult` が消える） |

---

## 5. 連携 API・データ入出力

### 1. 全ユーザー一覧取得（初期表示時）

- **エンドポイント**: `GET /api/users`（`Authorization: Bearer <token>`）
- **呼び出しメソッド**: `BackendApiClient.listUsers(token)`
- **リクエストパラメータ**: なし
- **主要レスポンス項目** (`List<UserDto>`):
  - `id` (`Long`): ユーザー ID
  - `username` (`String`): ユーザー名
  - `displayName` (`String`): 表示名
  - `email` (`String`): メールアドレス
  - `admin` (`boolean`): システム管理者フラグ
  - `active` (`boolean`): 有効状態フラグ

### 2. パスワード初期化（操作時）

- **エンドポイント**: `POST /api/users/{id}/reset-password`（`Authorization: Bearer <token>`）
- **呼び出しメソッド**: `BackendApiClient.resetUserPassword(token, id)`
- **パスパラメータ**: `id` (`Long`、初期化対象ユーザー ID)
- **リクエストボディ**: なし
- **レスポンスボディ** (`PasswordResetResponseDto`、HTTP 200):
  - `userId` (`Long`): 初期化対象ユーザー ID
  - `username` (`String`): 初期化対象ユーザー名
  - `temporaryPassword` (`String`): 12 文字のランダム一時パスワード（バックエンドのログには出力されない）

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システムの挙動 |
| :--- | :--- | :--- |
| 未ログインでのアクセス | セッションに有効なトークンが存在しない | `sessionAuthHelper.requireToken` が `UnauthorizedSessionException` を送出 → `FrontendExceptionHandler` がセッションクリアし、`errorMessage = "ログインしてください。"` を付与して `redirect:/login` する。 |
| 非管理者によるアクセス（権限不足） | `currentUser == null \|\| !currentUser.admin()` の状態で `GET /admin/users` または `POST /admin/users/{id}/reset-password` へアクセス | `AdminUserController` が `errorMessage = "システム管理者権限が必要です"` を Flash 属性に設定し、`redirect:/`（SCR-01）へリダイレクトする。 |
| バックエンド側の権限不足（403） | セッション上は管理者扱いだが DB 上は既に降格されている場合等 | バックエンド `AuthorizationService.requireSystemAdmin` が `AccessDeniedException`（HTTP 403: `アクセス権限がありません`）を送出。`resetPassword` 時は `errorMessage` として `redirect:/admin/users` に表示、`list` 時は `FrontendExceptionHandler` により `redirect:/` に表示される。 |
| セッション切れ / JWT 失効（401） | API 呼び出し時に HTTP 401 発生 | `GET` 時は `FrontendExceptionHandler` がセッションクリアし、`errorMessage = "セッションが切れました。再度ログインしてください。"` を付与して `redirect:/login` する。`POST` 時は `errorMessage` を付与して `redirect:/admin/users` 後、続く `GET` で 401 となりログイン画面へ遷移する。 |
| 本人・無効ユーザー・存在しないユーザーへの初期化 POST | URL を直接指定して自分自身（400: `自分自身のパスワードは初期化できません`）、無効ユーザー（400: `無効化されたユーザーのパスワードは初期化できません`）、存在しない ID（404: `ユーザーが見つかりません: <id>`）に対して `POST` | `AdminUserController.resetPassword` が `BackendApiException` を捕捉し、`errorMessage` を Flash 属性に格納して `redirect:/admin/users` でエラーアラート表示する。 |
| 一時パスワードの 1 回限り表示 | 初期化直後にブラウザをリロード、または別画面へ移動して戻る | `resetResult` は Spring MVC の Flash 属性（1 リクエストのみ有効）に格納されているため、再読み込みや再訪問時には `resetResult == null` となり、一時パスワードカードは表示されない。 |
| 確認ダイアログのキャンセル | 「パスワード初期化」押下後に `confirm` ダイアログで「キャンセル」を選択 | フォーム送信が中止され、API 呼び出しおよびパスワード変更は行われない。 |
