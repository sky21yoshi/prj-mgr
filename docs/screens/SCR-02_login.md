[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-02: ログイン画面 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-02` |
| 画面名 | ログイン |
| URL・HTTP メソッド | `GET /login`（フォーム表示）、`POST /login`（認証実行） |
| テンプレートパス | `frontend/src/main/resources/templates/auth/login.html`（共通部品: `fragments/layout.html`） |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.AuthController` (`loginForm`, `login`) |
| 認証・権限要件 | 認証不要（誰でもアクセス可能）。 |
| 概要 | ユーザー名とパスワードを入力してバックエンド API で認証を行い、発行された JWT アクセストークンおよびユーザー情報をフロントエンドの HTTP セッションへ保存する画面。 |

---

## 2. レイアウト構成

![SCR-02: ログイン画面 詳細設計書](images/SCR-02_login.png)

### 主要セクション解説

1. **共通ヘッダー（`fragments/layout :: header`）**
   - 未ログイン時は「ログイン」リンクおよび初回のみ「新規登録」リンクを表示。既にログイン済みでアクセスした場合はログイン中ユーザー情報とナビゲーションが表示される。
2. **アラート領域（`fragments/layout :: alerts`）**
   - ログアウト直後の `ログアウトしました。`、認証必須画面からのリダイレクト時の `ログインしてください。` / `セッションが切れました。再度ログインしてください。`、または認証失敗時のエラーメッセージを表示。
3. **ログインカード（`.card`、コンテナ `max-width: 480px`）**
   - ユーザー名・パスワード入力フォーム、送信ボタン、および `hasUsers == false` 時のみ表示される新規登録画面へのリンクを配置。

---

## 3. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ページタイトル | なし（`<title>`） | テキスト | - | `ログイン - prj-mgr` | - | `fragments/layout :: head('ログイン')` |
| ユーザー名 | `name="username"` / `id="username"` | `input[type="text"]` | 必須 | `${username}`（初回は空、認証失敗時は前回入力値を復元） | HTML: `required`<br>Backend (`LoginRequest`): `@NotBlank(message = "ユーザー名は必須です")` | 常時表示 |
| パスワード | `name="password"` / `id="password"` | `input[type="password"]` | 必須 | 空（失敗時も再表示しない） | HTML: `required`<br>Backend (`LoginRequest`): `@NotBlank(message = "パスワードは必須です")` | 常時表示。セキュリティ上、認証失敗時は値を引き継がない |
| CSRF トークン | `name="_csrf"`（Spring Security 自動生成） | `input[type="hidden"]` | 必須 | セッション CSRF トークン | Spring Security による検証 | `th:action="@{/login}"` により自動出力 |
| ログインボタン | なし（`button[type="submit"]`） | 送信ボタン | - | `ログイン` | - | `POST /login` を送信 |
| 新規登録リンク | なし（`<a>`） | テキストリンク | - | `アカウントをお持ちでない方はこちら` | - | `hasUsers != null && !hasUsers` の場合のみ表示（遷移先: `GET /register`） |

※本画面に固有の JavaScript ファイルは存在しない。

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | JS 動作 | サーバー処理フロー | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- | :--- |
| 初期表示 | `GET /login` へのアクセス | なし | 1. セッションの `currentUser` をモデルに設定<br>2. `resolveHasUsers()`（`GET /api/health`）で登録済みユーザー有無を取得してモデルに設定 | `auth/login` テンプレート描画（HTTP 200） |
| ログイン実行 | 「ログイン」ボタン押下（`POST /login`） | なし（ブラウザ標準の `required` チェックのみ） | 1. `apiClient.login(new LoginRequest(username, password))` を実行<br>2. 成功時、`sessionAuthHelper.saveAuth(session, auth)` で `PRJ_MGR_ACCESS_TOKEN` と `PRJ_MGR_CURRENT_USER` を HTTP セッションに保存<br>3. `successMessage = "ログインしました。"` を Flash 属性に設定 | 成功時: `redirect:/`（SCR-01）<br>失敗時: `auth/login` を再描画（HTTP 200） |
| 新規登録リンククリック | 「アカウントをお持ちでない方はこちら」リンク | なし | 画面遷移（`hasUsers == false` 時のみ表示） | `GET /register`（SCR-03） |

---

## 5. 連携 API・データ入出力

### 1. 登録済みユーザー有無確認（初期表示時・ログイン失敗時の再描画時）

- **エンドポイント**: `GET /api/health`（認証不要）
- **呼び出しメソッド**: `BackendApiClient.getHealthStatus()`（`AuthController.resolveHasUsers()` 経由）
- **リクエストパラメータ**: なし
- **主要レスポンス項目**:
  - `hasUsers` (`boolean`): 登録済みユーザーが存在するか（通信失敗・欠損時は `true`）

### 2. ログイン認証（フォーム送信時）

- **エンドポイント**: `POST /api/auth/login`（認証不要、`Content-Type: application/json`）
- **呼び出しメソッド**: `BackendApiClient.login(LoginRequest)`
- **リクエストボディ** (`LoginRequest`):
  - `username` (`String`): ユーザー名
  - `password` (`String`): パスワード
- **レスポンスボディ** (`AuthResponse`、HTTP 200):
  - `accessToken` (`String`): JWT アクセストークン
  - `tokenType` (`String`): `"Bearer"`
  - `user` (`UserDto`): ログインユーザー情報（`id`, `username`, `email`, `displayName`, `language`, `admin`, `active`, `createdAt`）

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システムの挙動 |
| :--- | :--- | :--- |
| 認証情報不一致（401） | 存在しないユーザー名、または誤ったパスワードで送信 | バックエンド `GlobalExceptionHandler` が HTTP 401 と `ユーザー名またはパスワードが違います。` を返却（ユーザー存在推測防止のため同一文言）。`AuthController` で `BackendApiException` を捕捉し、`errorMessage` と入力済み `username`（パスワードは除外）をモデルに設定して `auth/login` を再描画する。 |
| 必須項目未入力・空白のみ（400） | ブラウザ検証をバイパスして空文字・空白のみ送信 | バックエンドの `@Valid` により HTTP 400（`入力内容に誤りがあります (...)`）が返却され、`errorMessage` としてログイン画面に再表示される。 |
| 無効化アカウントでのログイン | `active == false` のユーザーでログイン試行 | Spring Security の認証チェックに失敗し、バックエンドからエラーが返却され、`errorMessage` としてログイン画面に表示される。 |
| セッション未認証・セッション切れによる遷移 | 認証必須画面への未ログインアクセス、または API 呼び出し時の HTTP 401 | `FrontendExceptionHandler` がセッションをクリアし、`ログインしてください。` または `セッションが切れました。再度ログインしてください。` を Flash 属性に付与して `redirect:/login` する。 |
| ログアウト後の遷移 | ヘッダーの「ログアウト」実行（`POST /logout`） | `AuthController.logout` がセッションを破棄し、`successMessage = "ログアウトしました。"` を Flash 属性に付与して `redirect:/login` する。 |
| バックエンド停止時の初期表示 | `GET /api/health` 失敗 | `resolveHasUsers()` がフェイルセーフ値 `true` を返すため、画面表示は継続し、新規登録リンクは非表示となる。 |
| CSRF トークン不一致 | セッション切れ後のフォーム送信や不正リクエスト | Spring Security（`FrontendSecurityConfig`）により HTTP 403 として拒否される。 |
