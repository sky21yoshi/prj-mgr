[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-03: 新規ユーザー登録画面 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-03` |
| 画面名 | 新規ユーザー登録 |
| URL・HTTP メソッド | `GET /register`（フォーム表示）、`POST /register`（登録実行） |
| テンプレートパス | `frontend/src/main/resources/templates/auth/register.html`（共通部品: `fragments/layout.html`） |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.AuthController` (`registerForm`, `register`) |
| 認証・権限要件 | 認証不要（誰でも URL 直接アクセス可能。ただし画面導線は `hasUsers == false` の初回のみ表示される）。 |
| 概要 | 新規ユーザーアカウントを作成し、登録完了と同時に自動ログイン状態（JWT をセッション保存）にしてダッシュボードへ遷移する画面。登録済みユーザーが 0 件の状態で最初に登録された 1 名のみ、自動的にシステム管理者（`admin = true`）として登録される。 |

---

## 2. レイアウト構成

![SCR-03: 新規ユーザー登録画面 詳細設計書](images/SCR-03_register.png)

### 主要セクション解説

1. **共通ヘッダー（`fragments/layout :: header`）**
   - 共通ナビゲーション・認証リンクを表示。
2. **アラート領域（`fragments/layout :: alerts`）**
   - バリデーションエラーや重複登録エラー（`errorMessage`）を表示。
3. **新規ユーザー登録カード（`.card`、コンテナ `max-width: 520px`）**
   - `hasUsers == false` の場合、最初の登録ユーザーがシステム管理者となる旨の案内ボックス（`.alert.alert-success`）を表示。
   - ユーザー名・メールアドレス・表示名・パスワードの 4 項目と「登録する」ボタン、およびログイン画面へのリンクを配置。

---

## 3. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ページタイトル | なし（`<title>`） | テキスト | - | `新規登録 - prj-mgr` | - | `fragments/layout :: head('新規登録')` |
| 初回管理者登録案内 | なし（`.alert-success`） | 案内ボックス | - | `最初の登録ユーザーはシステム管理者として登録されます。` | - | `hasUsers != null && !hasUsers` の場合のみ表示 |
| ユーザー名 | `name="username"` / `id="username"` | `input[type="text"]` | 必須 | `${username}`（失敗時は入力値を復元） | HTML: `required`<br>Backend (`RegisterRequest`): `@NotBlank`, `@Size(min = 3, max = 64)`<br>一意制約（重複時 HTTP 409） | ラベル: `ユーザー名（3〜64文字）` |
| メールアドレス | `name="email"` / `id="email"` | `input[type="email"]` | 必須 | `${email}`（失敗時は入力値を復元） | HTML: `type="email"`, `required`<br>Backend (`RegisterRequest`): `@NotBlank`, `@Email`, `@Size(max = 255)`<br>一意制約（重複時 HTTP 409） | 常時表示 |
| 表示名 | `name="displayName"` / `id="displayName"` | `input[type="text"]` | 必須 | `${displayName}`（失敗時は入力値を復元） | HTML: `required`<br>Backend (`RegisterRequest`): `@NotBlank`, `@Size(max = 128)` | 常時表示 |
| パスワード | `name="password"` / `id="password"` | `input[type="password"]` | 必須 | 空（失敗時も再表示しない） | HTML: `required`<br>Backend (`RegisterRequest`): `@NotBlank`, `@Size(min = 8, max = 128)` | ラベル: `パスワード（8文字以上）`。失敗時は値を引き継がない |
| 表示言語（暗黙パラメータ） | `name="language"`（フォーム入力欄なし） | リクエストパラメータ | 任意 | `"ja"`（Controller の `@RequestParam(defaultValue = "ja")`） | Backend (`RegisterRequest`): `@Size(max = 16)`、未指定・空白時は `"ja"` | 画面上の入力項目は未配置（既定値 `ja` を送信） |
| CSRF トークン | `name="_csrf"`（Spring Security 自動生成） | `input[type="hidden"]` | 必須 | セッション CSRF トークン | Spring Security による検証 | `th:action="@{/register}"` により自動出力 |
| 登録するボタン | なし（`button[type="submit"]`） | 送信ボタン | - | `登録する` | - | `POST /register` を送信 |
| ログイン画面リンク | なし（`<a>`） | テキストリンク | - | `すでにアカウントをお持ちの方` | - | 常時表示（遷移先: `GET /login`） |

※本画面に固有の JavaScript ファイルは存在しない。

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | JS 動作 | サーバー処理フロー | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- | :--- |
| 初期表示 | `GET /register` へのアクセス | なし | 1. セッションの `currentUser` をモデルに設定<br>2. `resolveHasUsers()`（`GET /api/health`）で登録済みユーザー有無を取得してモデルに設定 | `auth/register` テンプレート描画（HTTP 200） |
| ユーザー登録実行 | 「登録する」ボタン押下（`POST /register`） | なし（ブラウザ標準の `required` / `type="email"` チェックのみ） | 1. `apiClient.register(new RegisterRequest(username, email, password, displayName, language))` を実行<br>2. 成功時、`sessionAuthHelper.saveAuth(session, auth)` で JWT とユーザー情報を HTTP セッションへ保存（自動ログイン）<br>3. `auth.user().admin()` が `true` なら `システム管理者としてユーザー登録が完了しました。`、それ以外は `ユーザー登録が完了しました。` を Flash 属性 `successMessage` に設定 | 成功時: `redirect:/`（SCR-01）<br>失敗時: `auth/register` を再描画（HTTP 200） |
| ログイン画面遷移 | 「すでにアカウントをお持ちの方」リンク | なし | 画面遷移 | `GET /login`（SCR-02） |

---

## 5. 連携 API・データ入出力

### 1. 登録済みユーザー有無確認（初期表示時・登録失敗時の再描画時）

- **エンドポイント**: `GET /api/health`（認証不要）
- **呼び出しメソッド**: `BackendApiClient.getHealthStatus()`（`AuthController.resolveHasUsers()` 経由）
- **リクエストパラメータ**: なし
- **主要レスポンス項目**:
  - `hasUsers` (`boolean`): 初回管理者案内ボックスおよびヘッダー新規登録リンクの表示判定に使用

### 2. 新規ユーザー登録（フォーム送信時）

- **エンドポイント**: `POST /api/auth/register`（認証不要、`Content-Type: application/json`）
- **呼び出しメソッド**: `BackendApiClient.register(RegisterRequest)`
- **リクエストボディ** (`RegisterRequest`):
  - `username` (`String`): ユーザー名（3〜64 文字）
  - `email` (`String`): メールアドレス（最大 255 文字、メール形式）
  - `password` (`String`): パスワード（8〜128 文字）
  - `displayName` (`String`): 表示名（最大 128 文字）
  - `language` (`String`): 表示言語（画面からは未送信、フロントエンド既定値 `"ja"`）
- **レスポンスボディ** (`AuthResponse`、HTTP 201 Created):
  - `accessToken` (`String`): 発行された JWT アクセストークン
  - `tokenType` (`String`): `"Bearer"`
  - `user` (`UserDto`): 作成されたユーザー情報（初回登録時は `admin = true`）

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システムの挙動 |
| :--- | :--- | :--- |
| バリデーションエラー（400） | ユーザー名が 3 文字未満または 65 文字以上、パスワードが 8 文字未満または 129 文字以上、メール形式不正、必須項目空白等 | バックエンドが HTTP 400（`入力内容に誤りがあります (<field>: <message>, ...)`）を返却。`AuthController` が `BackendApiException` を捕捉し、`errorMessage` と入力済み `username` / `email` / `displayName`（パスワードは除外）をモデルに設定して `auth/register` を再描画する。 |
| ユーザー名・メールアドレス重複（409） | 既に登録済みの `username` または `email` を指定 | バックエンド `AuthService` が `ConflictException`（HTTP 409）を送出（`ユーザー名は既に使用されています: ...` / `メールアドレスは既に使用されています: ...`）。`errorMessage` として再描画する。 |
| 同時初回登録の競合 | 登録済みユーザー 0 件の状態で複数人が同時に登録を実行 | バックエンド `AuthService.register` は `registrationLock` による排他制御の内側でトランザクションを実行し、`userRepository.count() == 0` となった最初の 1 名のみをシステム管理者（`admin = true`）、2 人目以降は一般ユーザー（`admin = false`）として確定する。 |
| 初回登録完了時のメッセージ切り替え | 最初の 1 名として登録完了した場合と、2 人目以降の場合 | `auth.user().admin()` に応じて、`システム管理者としてユーザー登録が完了しました。` または `ユーザー登録が完了しました。` をダッシュボードの成功アラートに表示する。 |
| 登録済みユーザーが存在する状態で `/register` へ直接アクセス | 画面上のリンクは非表示だが URL を直接入力 | `GET /register` 自体はアクセス可能。ただし `hasUsers == true` となるため「最初の登録ユーザーはシステム管理者として登録されます。」の案内は表示されず、登録時は一般ユーザーとして作成される。 |
| バックエンド停止時 | `GET /api/health` が失敗 | `resolveHasUsers()` がフェイルセーフ値 `true` を返し、初回管理者案内は非表示となる。登録送信時は通信エラーとなる。 |
