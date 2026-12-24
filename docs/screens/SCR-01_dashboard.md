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
| 概要 | アプリケーションのトップページ（マイページ）。バックエンド API の稼働状態（`UP` / `DOWN` / `UNKNOWN`）を表示し、未ログイン時はログイン／初回新規登録への導線を、ログイン時は上部 4 サマリーカード（担当チケット・期限超過・期限間近［7 日以内］・ウォッチ中）、期限間近・期限超過チケット、担当チケット（個人＋所属グループ）、ウォッチ中のチケット、参照可能なプロジェクト一覧、および直近更新されたチケット上位 5 件を表示する。 |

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
4. **マイページ上部サマリーカード（`.mypage-summary-grid`、ログイン時かつ `myPage != null` のみ表示）**
   - 4 指標を横並びカードで表示：「担当チケット（未クローズ）」「期限超過」「期限間近（7 日以内）」「ウォッチ中（未クローズ）」。
   - 期限超過が 1 件以上の場合は赤系強調（`.summary-card-danger`）、期限間近が 1 件以上の場合は黄系強調（`.summary-card-warning`）を適用。
5. **期限間近・期限超過チケットカード（全幅、ログイン時かつ `myPage != null` のみ表示）**
   - 自分が担当（個人または所属グループ）またはウォッチ中の未クローズチケットのうち、JST 基準で期限超過〜7 日以内のものを重複排除して期日昇順で最大 10 件表示。
   - 緊急度バッジ（`期限超過` / `本日期日` / `あと N 日`）、プロジェクト名、題名リンク、優先度、ステータス、担当者（またはグループ名バッジ）、期日を表示。
6. **担当・ウォッチ 2 カラムグリッド（`.grid-2`、ログイン時かつ `myPage != null` のみ表示）**
   - **左カード「担当チケット」**：個人担当および所属グループ担当の未クローズチケットを期日昇順（期日未設定は末尾）で最大 10 件表示。総件数バッジ、「すべて見る」リンク（`/issues?assignee=user:{id}&statusId=open`）、「起票」ボタン（`/issues/new`）、グループ担当時のグループ名バッジ、期限超過日の強調（`.due-overdue`）を備える。
   - **右カード「ウォッチ中のチケット」**：ウォッチ中の未クローズチケットを更新日時降順で最大 10 件表示。総件数バッジ、プロジェクト名、題名リンク、ステータス、期日（期限超過時は強調）を表示。
7. **ダッシュボード 2 カラムグリッド（`.grid-2`、ログイン時のみ表示）**
   - **左カード「プロジェクト一覧」**：参照可能なプロジェクト一覧テーブルと「新規作成」ボタン（`/projects/new`）。
   - **右カード「最近のチケット」**：更新日時降順の最新 5 件のチケット一覧テーブルと「起票」ボタン（`/issues/new`）。
8. **最近の活動カード（全幅、ログイン時かつ `recentActivities != null` のみ表示）**
   - `GET /api/activities?limit=10` から取得した閲覧可能プロジェクトの最新活動（最大 10 件：チケット起票・更新/コメント・工数記録・コミット）と「すべての活動を見る」リンク（`/activities`）を表示。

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
| サマリー・担当チケット件数 | なし（`.summary-card-value`） | 数値 | - | `${myPage.assignedTotalCount}` | - | `currentUser != null && myPage != null` 時表示（未クローズ総件数） |
| サマリー・期限超過件数 | なし（`.summary-card-value`） | 数値 | - | `${myPage.overdueTotalCount}` | - | `myPage.overdueTotalCount > 0` 時に `.summary-card-danger` 付与 |
| サマリー・期限間近件数 | なし（`.summary-card-value`） | 数値 | - | `${myPage.dueSoonTotalCount}` | - | ラベルは `期限間近（${myPage.dueSoonDays}日以内）`。1 件以上で `.summary-card-warning` 付与 |
| サマリー・ウォッチ中件数 | なし（`.summary-card-value`） | 数値 | - | `${myPage.watchedTotalCount}` | - | 未クローズ総件数 |
| 期限間近・期限超過チケット一覧 | なし（`<table>`） | テーブル | - | `${myPage.dueIssues}`（最大 10 件） | - | 緊急度バッジ（`OVERDUE`→`期限超過` `.badge-overdue`、`DUE_TODAY`→`本日期日` `.badge-due-today`、`DUE_SOON`→`あと N 日` `.badge-due-soon`）、ID・プロジェクト・題名・優先度・ステータス・担当・期日を表示。0 件時は「期限間近または期限超過のチケットはありません。」 |
| 担当チケット・すべて見るリンク | なし（`<a>`） | リンクボタン | - | `すべて見る` | - | 遷移先: `GET /issues?assignee=user:{currentUser.id}&statusId=open` |
| 担当チケット一覧 | なし（`<table>`） | テーブル | - | `${myPage.assignedIssues}`（最大 10 件） | - | ID・プロジェクト・題名（グループ担当時は `グループ: {name}` バッジ付）・ステータス・期日（超過時は `.due-overdue`）を表示。総件数バッジ付。0 件時は「担当中のチケットはありません。」 |
| ウォッチ中のチケット一覧 | なし（`<table>`） | テーブル | - | `${myPage.watchedIssues}`（最大 10 件） | - | ID・プロジェクト・題名・ステータス・期日（超過時は `.due-overdue`）を表示。総件数バッジ付。0 件時は「ウォッチ中のチケットはありません。」 |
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
| 初期表示 | `GET /` へのアクセス | なし | 1. `apiClient.getHealthStatus()` でバックエンド死活・ユーザー有無を取得<br>2. セッションから `currentUser` と `token` を取得<br>3. 両方存在する場合、`getMyPage(token)`、`listProjects(token)`、`searchIssues(token, ..., page=0, size=5)` を呼び出してモデルに格納 | `index` テンプレート描画（HTTP 200） |
| ログイン押下 | 「ログイン」ボタン（カード内 / ヘッダー） | なし | 画面遷移 | `GET /login`（SCR-02） |
| 新規ユーザー登録押下 | 「新規ユーザー登録」ボタン（カード内） / 「新規登録」（ヘッダー） | なし | 画面遷移（`hasUsers == false` 時のみ表示） | `GET /register`（SCR-03） |
| プロジェクト新規作成押下 | 「新規作成」ボタン | なし | 画面遷移 | `GET /projects/new` |
| プロジェクト名クリック | プロジェクト一覧のプロジェクト名リンク | なし | 画面遷移 | `GET /projects/{id}` |
| チケット起票押下 | 「起票」ボタン | なし | 画面遷移 | `GET /issues/new` |
| 担当チケット・すべて見る押下 | 担当チケットカードの「すべて見る」ボタン | なし | 画面遷移 | `GET /issues?assignee=user:{id}&statusId=open` |
| チケット題名クリック | 期限間近・担当・ウォッチ中・最近のチケット一覧の題名リンク | なし | 画面遷移 | `GET /issues/{id}` |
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

### 2. マイページ集約データ取得（初期表示時・ログイン時のみ）

- **エンドポイント**: `GET /api/mypage`（`Authorization: Bearer <token>`）
- **呼び出しメソッド**: `BackendApiClient.getMyPage(token)`
- **リクエストパラメータ**: なし
- **主要レスポンス項目** (`MyPageResponseDto`):
  - `today` (`LocalDate`): 基準日（JST）
  - `dueSoonDays` (`int`): 期限間近判定日数（固定 `7`）
  - `sectionLimit` (`int`): 各セクション表示上限（固定 `10`）
  - `assignedTotalCount` / `overdueTotalCount` / `dueSoonTotalCount` / `watchedTotalCount` (`long`): 各サマリー総件数
  - `assignedIssues` / `dueIssues` / `watchedIssues` (`List<MyPageIssueItemDto>`): 各セクションの未クローズチケット一覧（閲覧権限のない非公開プロジェクトは除外済み）

### 3. 参照可能プロジェクト一覧取得（初期表示時・ログイン時のみ）

- **エンドポイント**: `GET /api/projects`（`Authorization: Bearer <token>`）
- **呼び出しメソッド**: `BackendApiClient.listProjects(token)`
- **リクエストパラメータ**: なし
- **主要レスポンス項目** (`List<ProjectDto>`):
  - `id` (`Long`): プロジェクト ID（リンク生成に使用）
  - `identifier` (`String`): プロジェクト識別子
  - `name` (`String`): プロジェクト名
  - `status` (`String`): プロジェクト状態

### 4. 最近のチケット一覧取得（初期表示時・ログイン時のみ）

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

### 5. 最新のお知らせ取得（初期表示時・ログイン時のみ）

- **エンドポイント**: `GET /api/news?page=0&size=5`（`Authorization: Bearer <token>`）
- **呼び出しメソッド**: `BackendApiClient.listNews(token, null, null, null, 0, 5)`
- **画面表示**: 上部サマリーカード直下に「最新のお知らせ」セクション（最大 5 件、ピン留め優先・投稿日時降順）を配置し、タイトル（`/news/{id}` リンク）・対象プロジェクト名または「全体」ラベル・ピン留めバッジ・要約・投稿者・投稿日時および「すべて見る」（`/news`）導線を表示する。0 件時は「お知らせはありません。」を表示する。
- **最近の活動連携**: `NEWS_CREATED` イベントは `/news/{sourceId}` へリンクする。

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システムの挙動 |
| :--- | :--- | :--- |
| バックエンド停止・通信障害 | `GET /api/health` で例外発生 | 例外を送出せずフェイルセーフ値 `HealthStatusDto("DOWN", true)` を返す。バッジは `DOWN`（`.badge-down`）となり、新規ユーザー登録ボタンは安全側（非表示）となる。 |
| セッション切れ / JWT 失効（401） | ログイン状態で `getMyPage` / `listProjects` / `searchIssues` のいずれかが HTTP 401 (`BackendApiException`) を返却 | `HomeController` 内で捕捉し、`sessionAuthHelper.clear(session)` でセッションを破棄した上で `currentUser = null` に差し替え、リダイレクトせずトップページを未ログイン表示へフォールバックする（エラーアラートは出さない）。 |
| その他のバックエンド API エラー（403 / 500 等） | `getMyPage` / `listProjects` / `searchIssues` が 401 以外の `BackendApiException` を送出 | `model.addAttribute("errorMessage", ex.getMessage())` を設定し、トップページ上部のエラーアラート領域に表示する。`myPage` / `projects` / `recentIssues` は未設定のまま（空データメッセージ表示）。 |
| 他画面からのリダイレクト時のフラッシュメッセージ | ログイン成功・新規登録成功・非管理者による `/admin/users` アクセス等 | `RedirectAttributes` で渡された `successMessage` / `errorMessage` をアラート領域に表示する（例: 管理者権限不足時は `システム管理者権限が必要です`）。 |
| 空データ表示 | プロジェクトが 0 件、またはチケットが 0 件 | それぞれテーブルを描画せず、`プロジェクトがまだありません。` / `チケットがまだありません。` の案内文を表示する。 |
| 登録済みユーザー 0 件時（初回起動） | `hasUsers == false` かつ未ログイン | カード内およびヘッダーに「新規ユーザー登録」／「新規登録」への導線が表示される。1 名でも登録されると非表示になる。 |
