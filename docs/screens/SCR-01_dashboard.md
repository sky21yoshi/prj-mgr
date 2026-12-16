[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-01: ホーム（ダッシュボード）詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-01` |
| 画面名 | ホーム（ダッシュボード） |
| URL・HTTP メソッド | `GET /` |
| テンプレートパス | `frontend/src/main/resources/templates/index.html`（共通部品: `fragments/layout.html`） |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.HomeController` (`index`) |
| 認証・権限要件 | 認証不要（未ログイン・ログイン済み両対応）。ログイン状態および登録済みユーザー有無（`hasUsers`）に応じて表示内容を動的に切り替える。 |
| 概要 | アプリケーションのトップページ。バックエンド API の稼働状態（`UP` / `DOWN` / `UNKNOWN`）を表示し、未ログイン時はログイン／初回新規登録への導線を、ログイン時は参照可能なプロジェクト一覧および直近更新されたチケット上位 5 件を表示する。 |

---

## 2. レイアウト構成

![SCR-01: ホーム（ダッシュボード）詳細設計書](images/SCR-01_dashboard.png)

### 主要セクション解説

1. **共通ヘッダー（`fragments/layout :: header`）**
   - 左側ナビゲーション：ブランドリンク（`/`）、およびログイン中のみ「プロジェクト」「チケット」「テンプレート」「工数管理」、さらに管理者の場合のみ「ユーザー管理」を表示。
   - 右側ユーザーエリア：ログイン中は「表示名 (`@username`)」（`/profile` へのリンク）と「ログアウト」フォームボタン（`POST /logout`）。未ログイン時は「ログイン」リンク（`/login`）および `hasUsers == false` の場合のみ「新規登録」リンク（`/register`）。
2. **アラート領域（`fragments/layout :: alerts`）**
   - `successMessage`（緑系 `.alert-success`）または `errorMessage`（赤系 `.alert-error`）が存在する場合に表示。
3. **ダッシュボードヘッダーカード**
   - 画面タイトル（`${appName} + ' ダッシュボード'`）とバックエンド API ステータスバッジを表示。
   - 未ログイン時は案内文とログイン／新規ユーザー登録ボタンを表示。
4. **ダッシュボード 2 カラムグリッド（`.grid-2`、ログイン時のみ表示）**
   - **左カード「プロジェクト一覧」**：参照可能なプロジェクト一覧テーブルと「新規作成」ボタン（`/projects/new`）。
   - **右カード「最近のチケット」**：更新日時降順の最新 5 件のチケット一覧テーブルと「起票」ボタン（`/issues/new`）。

---

## 3. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ページタイトル | なし（`<title>`） | テキスト | - | `ホーム - prj-mgr` | - | `fragments/layout :: head('ホーム')` で生成 |
| ダッシュボード見出し | なし（`<h1>`） | テキスト | - | `${appName} ダッシュボード`（`prj-mgr ダッシュボード`） | - | 常時表示 |
| バックエンド API 状態 | なし（`.badge`） | バッジ | - | `${backendStatus}`（`UP` / `DOWN` / `UNKNOWN`） | - | `UP` 時は `.badge-up`、それ以外は `.badge-down` を付与 |
| 未ログイン案内文（初回） | なし（`<p>`） | テキスト | - | `プロジェクト管理システムを利用するには、ログインまたは新規登録を行ってください。` | - | `currentUser == null && hasUsers != null && !hasUsers` の場合のみ表示 |
| 未ログイン案内文（通常） | なし（`<p>`） | テキスト | - | `プロジェクト管理システムを利用するには、ログインを行ってください。` | - | `currentUser == null && (hasUsers == null \|\| hasUsers)` の場合のみ表示 |
| ログインボタン | なし（`<a>`） | リンクボタン | - | `ログイン` | - | `currentUser == null` の場合のみ表示（遷移先: `GET /login`） |
| 新規ユーザー登録ボタン | なし（`<a>`） | リンクボタン | - | `新規ユーザー登録` | - | `currentUser == null && hasUsers != null && !hasUsers` の場合のみ表示（遷移先: `GET /register`） |
| プロジェクト新規作成ボタン | なし（`<a>`） | リンクボタン | - | `新規作成` | - | `currentUser != null` 時表示（遷移先: `GET /projects/new`） |
| プロジェクト一覧・空メッセージ | なし（`<p>`） | テキスト | - | `プロジェクトがまだありません。` | - | `currentUser != null` かつ `projects == null \|\| projects.isEmpty()` の場合のみ表示 |
| プロジェクト一覧・識別子 | なし（`<td>`） | テキスト | - | `${p.identifier}` | - | `projects` が 1 件以上ある場合に各行表示 |
| プロジェクト一覧・プロジェクト名 | なし（`<a>`） | リンク | - | `${p.name}` | - | 遷移先: `GET /projects/{id}` |
| プロジェクト一覧・状態 | なし（`.badge`） | バッジ | - | `${p.status}` | - | 例: `ACTIVE` 等 |
| チケット起票ボタン | なし（`<a>`） | リンクボタン | - | `起票` | - | `currentUser != null` 時表示（遷移先: `GET /issues/new`） |
| 最近のチケット・空メッセージ | なし（`<p>`） | テキスト | - | `チケットがまだありません。` | - | `currentUser != null` かつ `recentIssues == null \|\| recentIssues.isEmpty()` の場合のみ表示 |
| 最近のチケット・ID | なし（`<td>`） | テキスト | - | `'#' + ${i.id}` | - | `recentIssues` が 1 件以上ある場合に各行表示（最大 5 件） |
| 最近のチケット・題名 | なし（`<a>`） | リンク | - | `${i.subject}` | - | 遷移先: `GET /issues/{id}` |
| 最近のチケット・ステータス | なし（`.badge`） | バッジ | - | `${i.statusName}` | - | 例: `新規` 等 |

※本画面にはフォーム入力項目・固有 JavaScript ファイルは存在しない（ヘッダーのログアウト用 `<form th:action="@{/logout}" method="post">` には Spring Security により `_csrf` hidden フィールドが自動付与される）。

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | JS 動作 | サーバー処理フロー | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- | :--- |
| 初期表示 | `GET /` へのアクセス | なし | 1. `apiClient.getHealthStatus()` でバックエンド死活・ユーザー有無を取得<br>2. セッションから `currentUser` と `token` を取得<br>3. 両方存在する場合、`listProjects(token)` と `searchIssues(token, ..., page=0, size=5)` を呼び出してモデルに格納 | `index` テンプレート描画（HTTP 200） |
| ログイン押下 | 「ログイン」ボタン（カード内 / ヘッダー） | なし | 画面遷移 | `GET /login`（SCR-02） |
| 新規ユーザー登録押下 | 「新規ユーザー登録」ボタン（カード内） / 「新規登録」（ヘッダー） | なし | 画面遷移（`hasUsers == false` 時のみ表示） | `GET /register`（SCR-03） |
| プロジェクト新規作成押下 | 「新規作成」ボタン | なし | 画面遷移 | `GET /projects/new` |
| プロジェクト名クリック | プロジェクト一覧のプロジェクト名リンク | なし | 画面遷移 | `GET /projects/{id}` |
| チケット起票押下 | 「起票」ボタン | なし | 画面遷移 | `GET /issues/new` |
| チケット題名クリック | 最近のチケット一覧の題名リンク | なし | 画面遷移 | `GET /issues/{id}` |
| ユーザー名クリック | ヘッダーの「表示名 (`@username`)」リンク | なし | 画面遷移 | `GET /profile`（SCR-04） |
| ログアウト押下 | ヘッダーの「ログアウト」ボタン | なし | `AuthController.logout` がセッション属性（トークン・ユーザー情報）を破棄し、`successMessage` を設定 | `redirect:/login`（SCR-02） |

---

## 5. 連携 API・データ入出力

### 1. バックエンド稼働状態・ユーザー有無取得（初期表示時・常時実行）

- **エンドポイント**: `GET /api/health`（認証不要）
- **呼び出しメソッド**: `BackendApiClient.getHealthStatus()`
- **リクエストパラメータ**: なし
- **レスポンス項目** (`HealthStatusDto` へマッピング):
  - `status` (`String`): 稼働ステータス（正常時 `"UP"`、欠損時 `"UNKNOWN"`、通信失敗時 `"DOWN"`）
  - `hasUsers` (`boolean`): 登録済みユーザーが 1 名以上存在するか（欠損時・通信失敗時は安全側の `true`）

### 2. 参照可能プロジェクト一覧取得（初期表示時・ログイン時のみ）

- **エンドポイント**: `GET /api/projects`（`Authorization: Bearer <token>`）
- **呼び出しメソッド**: `BackendApiClient.listProjects(token)`
- **リクエストパラメータ**: なし
- **主要レスポンス項目** (`List<ProjectDto>`):
  - `id` (`Long`): プロジェクト ID（リンク生成に使用）
  - `identifier` (`String`): プロジェクト識別子
  - `name` (`String`): プロジェクト名
  - `status` (`String`): プロジェクト状態

### 3. 最近のチケット一覧取得（初期表示時・ログイン時のみ）

- **エンドポイント**: `GET /api/issues?page=0&size=5&sort=updatedAt,desc`（`Authorization: Bearer <token>`）
- **呼び出しメソッド**: `BackendApiClient.searchIssues(token, null, null, null, null, null, 0, 5)`
- **リクエストパラメータ**:
  - `page`: `0`
  - `size`: `5`
  - `sort`: `updatedAt,desc`
- **主要レスポンス項目** (`PageDto<IssueDto>` の `content` を使用):
  - `id` (`Long`): チケット ID
  - `subject` (`String`): 題名
  - `statusName` (`String`): ステータス表示名

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システムの挙動 |
| :--- | :--- | :--- |
| バックエンド停止・通信障害 | `GET /api/health` で例外発生 | 例外を送出せずフェイルセーフ値 `HealthStatusDto("DOWN", true)` を返す。バッジは `DOWN`（`.badge-down`）となり、新規ユーザー登録ボタンは安全側（非表示）となる。 |
| セッション切れ / JWT 失効（401） | ログイン状態で `listProjects` または `searchIssues` が HTTP 401 (`BackendApiException`) を返却 | `HomeController` 内で捕捉し、`sessionAuthHelper.clear(session)` でセッションを破棄した上で `currentUser = null` に差し替え、リダイレクトせずトップページを未ログイン表示へフォールバックする（エラーアラートは出さない）。 |
| その他のバックエンド API エラー（403 / 500 等） | `listProjects` または `searchIssues` が 401 以外の `BackendApiException` を送出 | `model.addAttribute("errorMessage", ex.getMessage())` を設定し、トップページ上部のエラーアラート領域に表示する。`projects` / `recentIssues` は未設定のまま（空データメッセージ表示）。 |
| 他画面からのリダイレクト時のフラッシュメッセージ | ログイン成功・新規登録成功・非管理者による `/admin/users` アクセス等 | `RedirectAttributes` で渡された `successMessage` / `errorMessage` をアラート領域に表示する（例: 管理者権限不足時は `システム管理者権限が必要です`）。 |
| 空データ表示 | プロジェクトが 0 件、またはチケットが 0 件 | それぞれテーブルを描画せず、`プロジェクトがまだありません。` / `チケットがまだありません。` の案内文を表示する。 |
| 登録済みユーザー 0 件時（初回起動） | `hasUsers == false` かつ未ログイン | カード内およびヘッダーに「新規ユーザー登録」／「新規登録」への導線が表示される。1 名でも登録されると非表示になる。 |
