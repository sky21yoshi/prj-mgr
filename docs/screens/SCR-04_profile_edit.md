[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-04: ユーザー情報変更画面 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-04` |
| 画面名 | ユーザー情報変更 |
| URL・HTTP メソッド | `GET /profile`（表示）<br>`POST /profile`（基本情報・システム権限更新）<br>`POST /profile/password`（パスワード変更）<br>`POST /profile/projects/{projectId}/roles`（参加プロジェクト下位ロール追加） |
| テンプレートパス | `frontend/src/main/resources/templates/profile/edit.html`（共通部品: `fragments/layout.html`） |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.ProfileController` (`editForm`, `updateProfile`, `changePassword`, `addProjectRole`) |
| 認証・権限要件 | ログイン必須（`sessionAuthHelper.requireToken(session)`）。ロール制限なし（一般ユーザー・システム管理者いずれも自身のプロフィールのみ編集可能）。 |
| 概要 | ログイン中ユーザー自身の基本情報（表示名・メールアドレス・言語設定）、システム権限（管理者自身の降格のみ）、パスワード、および参加プロジェクトのロール（下位・同等ロールの追加のみ）を管理する画面。 |

---

## 2. レイアウト構成

![SCR-04: ユーザー情報変更画面 詳細設計書](images/SCR-04_profile_edit.png)

### 主要セクション解説

1. **ページヘッダー（`.page-header`）**
   - 画面タイトル「ユーザー情報変更」と「ホームへ戻る」ボタン（`/`）。
2. **上部 2 カラムグリッド（`.grid-2`）**
   - **左カード「基本情報・システム権限」**：ユーザー名（変更不可）、表示名、メールアドレス、言語設定、システム権限（管理者は降格可、一般ユーザーは変更不可）の更新フォーム（`POST /profile`）。
   - **右カード「パスワード変更」**：現在のパスワード、新しいパスワード、確認用パスワードの入力フォーム（`POST /profile/password`）。変更後も現在のセッションを維持する。
3. **下部カード「参加プロジェクトのロール設定」**
   - 参加しているプロジェクト一覧ごとに、現在の保持ロール（バッジ表示）と追加可能な下位ロール選択・追加フォーム（`POST /profile/projects/{projectId}/roles`）を表示。既存ロールの削除は不可。

---

## 3. 項目定義

### A. 基本情報・システム権限フォーム（`POST /profile`）

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ユーザー名（変更不可） | `id="username"`（`name` なし） | `input[type="text"]` | - | `${profile.user.username}` | `readonly`, `disabled` | 常時表示（送信対象外） |
| 表示名 | `name="displayName"` / `id="displayName"` | `input[type="text"]` | 必須 | `${profile.user.displayName}` | HTML: `maxlength="128"`, `required`<br>Backend (`UpdateProfileRequest`): `@NotBlank`, `@Size(max = 128)`（前後空白 trim） | 常時表示 |
| メールアドレス | `name="email"` / `id="email"` | `input[type="email"]` | 必須 | `${profile.user.email}` | HTML: `type="email"`, `maxlength="255"`, `required`<br>Backend (`UpdateProfileRequest`): `@NotBlank`, `@Email`, `@Size(max = 255)`（前後空白 trim、他ユーザー重複時 HTTP 409） | 常時表示 |
| 言語設定 | `name="language"` / `id="language"` | `select` | 必須 | `${profile.user.language}` に一致する選択肢（`ja`: 日本語 (ja) / `en`: English (en)） | HTML: `required`<br>Backend (`UpdateProfileRequest`): `@NotBlank`, `@Size(max = 16)` | 常時表示 |
| システム権限（管理者時） | `name="admin"` / `id="admin"` | `select` | 任意 | `true`（`システム管理者（現状維持）` 選択済み） | 選択肢: `true`（システム管理者（現状維持）） / `false`（一般ユーザーへ降格） | `profile.user.admin == true` の場合のみ表示。注釈: `降格すると管理者機能は利用できなくなります（自己昇格はできません）。` |
| システム権限（一般ユーザー時） | `id="admin"`（`name` なし） | `input[type="text"]` | - | `一般ユーザー（昇格不可）` | `readonly`, `disabled` | `profile.user.admin == false` の場合のみ表示（送信対象外） |
| 基本情報を保存ボタン | なし（`button[type="submit"]`） | 送信ボタン | - | `基本情報を保存` | - | `POST /profile` を送信 |

### B. パスワード変更フォーム（`POST /profile/password`）

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 現在のパスワード | `name="currentPassword"` / `id="currentPassword"` | `input[type="password"]` | 必須 | 空 | HTML: `required`<br>Backend (`ChangePasswordRequest`): `@NotBlank`、現在のパスワードハッシュとの一致検証 | 常時表示 |
| 新しいパスワード | `name="newPassword"` / `id="newPassword"` | `input[type="password"]` | 必須 | 空 | HTML: `minlength="8"`, `maxlength="128"`, `required`<br>Backend (`ChangePasswordRequest`): `@NotBlank`, `@Size(min = 8, max = 128)` | ラベル: `新しいパスワード（8文字以上）` |
| 新しいパスワード（確認用） | `name="confirmPassword"` / `id="confirmPassword"` | `input[type="password"]` | 必須 | 空 | HTML: `minlength="8"`, `maxlength="128"`, `required`<br>Backend: `@NotBlank`、`newPassword` との一致検証 | 常時表示 |
| パスワードを変更ボタン | なし（`button[type="submit"]`） | 送信ボタン | - | `パスワードを変更` | - | `POST /profile/password` を送信 |

### C. 参加プロジェクトのロール設定セクション

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 未参加メッセージ | なし（`<p>`） | テキスト | - | `参加しているプロジェクトはありません。` | - | `profile.projectRoles == null \|\| profile.projectRoles.isEmpty()` の場合のみ表示 |
| プロジェクト | なし（`<a>` + `<span>`） | リンク＋テキスト | - | `${pr.projectName}` + `'(' + ${pr.projectIdentifier} + ')'` | - | リンク遷移先: `GET /projects/{projectId}` |
| 現在のロール | なし（`.badge`） | バッジ群 | - | `${r.name}`（`pr.currentRoles` を `displayOrder` 昇順表示） | - | 既存ロールの削除は不可 |
| 追加ロール選択 | `name="roleId"`（`id` なし） | `select` | 必須 | `pr.addableRoles` の先頭項目 | HTML: `required`<br>Backend (`AddProjectRoleRequest`): `@NotNull`、一般ユーザーは最上位ロール（最小 `displayOrder`）以上のロールのみ追加可 | `pr.addableRoles != null && !pr.addableRoles.isEmpty()` の場合のみフォームごと表示 |
| 追加ボタン | なし（`button[type="submit"]`） | 送信ボタン | - | `追加` | - | `POST /profile/projects/{projectId}/roles` を送信 |
| 追加不可メッセージ | なし（`<span>`） | テキスト | - | `追加可能な下位ロールはありません` | - | `pr.addableRoles == null \|\| pr.addableRoles.isEmpty()` の場合のみ表示 |

※全 `<form>` に Spring Security による `_csrf` hidden フィールドが自動付与される。本画面に固有の JavaScript ファイルは存在しない。

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | JS 動作 | サーバー処理フロー | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- | :--- |
| 初期表示 | `GET /profile` | なし | 1. `sessionAuthHelper.requireToken(session)` で認証確認<br>2. `apiClient.getUserProfile(token)` で最新プロフィールとプロジェクトロール情報を取得<br>3. `sessionAuthHelper.updateCurrentUser(session, profile.user())` でセッション上のユーザー情報を最新同期 | `profile/edit` テンプレート描画（HTTP 200） |
| ホームへ戻る | 「ホームへ戻る」ボタン | なし | 画面遷移 | `GET /`（SCR-01） |
| 基本情報保存 | 「基本情報を保存」ボタン（`POST /profile`） | なし | 1. `apiClient.updateProfile(token, UpdateProfileRequest)` を実行<br>2. 成功時、`sessionAuthHelper.updateCurrentUser(session, updated)` でセッション内の表示名・権限情報を即時反映<br>3. `successMessage = "ユーザー情報を更新しました。"` を Flash 属性に設定（PRG パターン） | `redirect:/profile` |
| パスワード変更 | 「パスワードを変更」ボタン（`POST /profile/password`） | なし | 1. `apiClient.changePassword(token, ChangePasswordRequest)` を実行<br>2. 成功時、セッションは維持したまま `successMessage = "パスワードを変更しました。"` を Flash 属性に設定（PRG パターン） | `redirect:/profile` |
| 下位ロール追加 | 「追加」ボタン（`POST /profile/projects/{projectId}/roles`） | なし | 1. `apiClient.addMyProjectRole(token, projectId, AddProjectRoleRequest)` を実行<br>2. 成功時、`successMessage = "プロジェクトロールを追加しました。"` を Flash 属性に設定（PRG パターン） | `redirect:/profile` |
| プロジェクト詳細遷移 | 参加プロジェクト名リンク | なし | 画面遷移 | `GET /projects/{projectId}` |

---

## 5. 連携 API・データ入出力

### 1. プロフィール・参加プロジェクトロール取得（初期表示時）

- **エンドポイント**: `GET /api/users/me/profile`（`Authorization: Bearer <token>`）
- **呼び出しメソッド**: `BackendApiClient.getUserProfile(token)`
- **レスポンスボディ** (`UserProfileResponseDto`):
  - `user` (`UserDto`): `id`, `username`, `email`, `displayName`, `language`, `admin`, `active`, `createdAt`
  - `projectRoles` (`List<ProjectRoleSummaryDto>`): プロジェクト ID 昇順
    - `projectId`, `projectName`, `projectIdentifier`
    - `currentRoles` (`List<RoleSummaryDto>`): 保持中ロール（`id`, `name`, `displayOrder`）
    - `addableRoles` (`List<RoleSummaryDto>`): 追加可能ロール（管理者は未保持の全ロール、一般ユーザーは未保持かつ `displayOrder >= 最上位保持ロールの displayOrder` のロール）

### 2. 基本情報・システム権限更新

- **エンドポイント**: `PUT /api/users/me`（`Authorization: Bearer <token>`, `Content-Type: application/json`）
- **呼び出しメソッド**: `BackendApiClient.updateProfile(token, UpdateProfileRequest)`
- **リクエストボディ** (`UpdateProfileRequest`): `displayName`, `email`, `language`, `admin`（任意）
- **レスポンスボディ** (`UserDto`、HTTP 200): 更新後のユーザー情報

### 3. パスワード変更

- **エンドポイント**: `PUT /api/users/me/password`（`Authorization: Bearer <token>`, `Content-Type: application/json`）
- **呼び出しメソッド**: `BackendApiClient.changePassword(token, ChangePasswordRequest)`
- **リクエストボディ** (`ChangePasswordRequest`): `currentPassword`, `newPassword`, `confirmPassword`
- **レスポンス**: HTTP 204 No Content（ボディなし）

### 4. 参加プロジェクト下位ロール追加

- **エンドポイント**: `POST /api/users/me/projects/{projectId}/roles`（`Authorization: Bearer <token>`, `Content-Type: application/json`）
- **呼び出しメソッド**: `BackendApiClient.addMyProjectRole(token, projectId, AddProjectRoleRequest)`
- **パスパラメータ**: `projectId` (`Long`)
- **リクエストボディ** (`AddProjectRoleRequest`): `roleId` (`Long`)
- **レスポンスボディ** (`ProjectRoleSummaryDto`、HTTP 200): 更新後の該当プロジェクトのロールサマリ

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システムの挙動 |
| :--- | :--- | :--- |
| 未ログインでのアクセス | セッションに有効なトークンが存在しない | `sessionAuthHelper.requireToken` が `UnauthorizedSessionException` を送出 → `FrontendExceptionHandler` がセッションクリアし、`errorMessage = "ログインしてください。"` を付与して `redirect:/login` する。 |
| セッション切れ / JWT 失効（401） | `GET /profile` の API 呼び出しで HTTP 401 発生 | `FrontendExceptionHandler` がセッションクリアし、`errorMessage = "セッションが切れました。再度ログインしてください。"` を付与して `redirect:/login` する。<br>※`POST` 処理内では `BackendApiException` を catch して `errorMessage` として `redirect:/profile` し、直後の `GET /profile` 呼び出しで 401 が検出されてログイン画面へ遷移する。 |
| 基本情報更新エラー（400 / 403 / 409） | 必須項目・文字数・メール形式不正（400）、一般ユーザーによる `admin=true` 送信での自己昇格試行（403: `アクセス権限がありません`）、他ユーザーとのメールアドレス重複（409: `メールアドレスは既に使用されています: ...`） | `ProfileController.updateProfile` が `BackendApiException` を捕捉し、`errorMessage` を Flash 属性に格納して `redirect:/profile` で表示する（フォーム入力値は DB 保存済みの値に戻る）。 |
| パスワード変更エラー（400） | 現在のパスワード不一致（`現在のパスワードが正しくありません`）、新パスワードと確認用パスワードの不一致（`新しいパスワードと確認用パスワードが一致しません`）、8〜128 文字制約違反 | `ProfileController.changePassword` が `BackendApiException` を捕捉し、`errorMessage` を Flash 属性に格納して `redirect:/profile` で表示する。 |
| プロジェクトロール追加エラー（403 / 404） | 非参加プロジェクトへの追加、保持ロールがない状態での追加、一般ユーザーによる上位ロールの追加試行（403）、存在しないロール ID 指定（404） | `ProfileController.addProjectRole` が `BackendApiException` を捕捉し、`errorMessage` を Flash 属性に格納して `redirect:/profile` で表示する。既に保持しているロールを指定した場合はバックエンドで冪等に成功扱いとなる。 |
| 管理者から一般ユーザーへの降格 | 管理者が「一般ユーザーへ降格」を選択して保存 | バックエンドで `admin = false` に更新され、`sessionAuthHelper.updateCurrentUser` によりセッションも即時更新される。リダイレクト後はヘッダーの「ユーザー管理」リンクが非表示になり、システム権限欄は「一般ユーザー（昇格不可）」に切り替わる。 |
| 参加プロジェクト 0 件 / 追加可能ロール 0 件 | どのプロジェクトにも未所属、または追加可能な下位ロールが既にすべて付与済み | 前者はテーブルを表示せず `参加しているプロジェクトはありません。` を表示。後者は該当行の操作列にフォームを表示せず `追加可能な下位ロールはありません` を表示する。 |
