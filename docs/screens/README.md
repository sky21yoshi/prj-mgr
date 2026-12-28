# 画面詳細設計書 目次・共通仕様

`prj-mgr` フロントエンド（Spring Boot + Thymeleaf）における全 25 画面の詳細設計書一覧および全画面共通仕様です。  
画面全体の概要・遷移方針は [画面レイアウト定義書](../04_display.md)、API の詳細契約は [API インターフェース仕様書](../03_interface.md) を参照してください。

---

## 1. 画面詳細設計書一覧（全 25 画面）

### 1.1 認証・ホーム・ユーザー・管理者系（7 画面）

| 画面 ID | 画面名 | URL | テンプレート | 認証・権限 | 詳細設計書 |
| :---: | :--- | :--- | :--- | :---: | :--- |
| SCR-01 | ダッシュボード | `/` | `templates/index.html` | 任意 | [SCR-01_dashboard.md](SCR-01_dashboard.md) |
| SCR-02 | ログイン | `/login` | `templates/auth/login.html` | 不要 | [SCR-02_login.md](SCR-02_login.md) |
| SCR-03 | 新規ユーザー登録 | `/register` | `templates/auth/register.html` | 不要 | [SCR-03_register.md](SCR-03_register.md) |
| SCR-04 | ユーザー情報変更 | `/profile` | `templates/profile/edit.html` | 必須 | [SCR-04_profile_edit.md](SCR-04_profile_edit.md) |
| SCR-05 | ユーザー管理 | `/admin/users` | `templates/admin/users.html` | 必須（システム管理者） | [SCR-05_admin_users.md](SCR-05_admin_users.md) |
| SCR-22 | グループ管理 | `/admin/groups` | `templates/admin/groups.html` | 必須（システム管理者） | [SCR-22_admin_groups.md](SCR-22_admin_groups.md) |
| SCR-20 | 祝日・休日管理 | `/admin/holidays` | `templates/admin/holidays.html` | 必須（システム管理者） | [SCR-20_admin_holidays.md](SCR-20_admin_holidays.md) |

### 1.2 プロジェクト・工数系（6 画面）

| 画面 ID | 画面名 | URL | テンプレート | 認証・権限 | 詳細設計書 |
| :---: | :--- | :--- | :--- | :---: | :--- |
| SCR-06 | プロジェクト一覧 | `/projects` | `templates/projects/list.html` | 必須 | [SCR-06_projects_list.md](SCR-06_projects_list.md) |
| SCR-07 | プロジェクト作成・編集 | `/projects/new`, `/projects/{id}/edit` | `templates/projects/form.html` | 必須 | [SCR-07_projects_form.md](SCR-07_projects_form.md) |
| SCR-08 | プロジェクト詳細 | `/projects/{id}` | `templates/projects/detail.html` | 必須 | [SCR-08_projects_detail.md](SCR-08_projects_detail.md) |
| SCR-09 | 工数管理 | `/time-entries` | `templates/time-entries/list.html` | 必須 | [SCR-09_time_entries_list.md](SCR-09_time_entries_list.md) |
| SCR-18 | GitHub リポジトリ連携・コミット一覧 | `/projects/{id}/repository` | `templates/projects/repository.html` | 必須（設定変更は `PROJECT_MANAGE`） | [SCR-18_projects_repository.md](SCR-18_projects_repository.md) |
| SCR-21 | ロードマップ | `/projects/{id}/roadmap` | `templates/projects/roadmap.html` | 必須（プロジェクト閲覧権限） | [SCR-21_projects_roadmap.md](SCR-21_projects_roadmap.md) |
| SCR-26 | プロジェクト Wiki（一覧・詳細・編集・版履歴・差分） | `/projects/{id}/wiki/**` | `templates/wiki/*.html` | 必須（編集 `ISSUE_EDIT`／削除 `ISSUE_DELETE` or `PROJECT_MANAGE`） | [SCR-26_wiki.md](SCR-26_wiki.md) |
| SCR-27 | 工数集計・予実レポート | `/time-entries/report` | `templates/time-entries/report.html` | 必須（閲覧可能プロジェクト限定） | [SCR-27_time_report.md](SCR-27_time_report.md) |
| SCR-28 | ニュース（お知らせ） | `/news/**`, `/projects/{id}/news/**` | `templates/news/*.html` | 必須（全体は管理者限定、PJ は `ISSUE_EDIT` / `ISSUE_DELETE` / `PROJECT_MANAGE`） | [SCR-28_news.md](SCR-28_news.md) |
| SCR-29 | 横断検索 | `/search` | `templates/search/index.html` | 必須（閲覧可能プロジェクト＋全体お知らせ限定） | [SCR-29_search.md](SCR-29_search.md) |

### 1.3 チケット基本・工程表・カレンダー・カンバン・活動系（7 画面）

| 画面 ID | 画面名 | URL | テンプレート | 認証・権限 | 詳細設計書 |
| :---: | :--- | :--- | :--- | :---: | :--- |
| SCR-10 | チケット一覧 | `/issues` | `templates/issues/list.html` | 必須 | [SCR-10_issues_list.md](SCR-10_issues_list.md) |
| SCR-11 | チケット起票・編集 | `/issues/new`, `/issues/{id}/edit` | `templates/issues/form.html` | 必須 | [SCR-11_issues_form.md](SCR-11_issues_form.md) |
| SCR-12 | チケット詳細 | `/issues/{id}` | `templates/issues/detail.html` | 必須 | [SCR-12_issues_detail.md](SCR-12_issues_detail.md) |
| SCR-19 | ガントチャート | `/gantt` | `templates/gantt/index.html` | 必須 | [SCR-19_gantt.md](SCR-19_gantt.md) |
| SCR-24 | カレンダー | `/calendar` | `templates/calendar/index.html` | 必須 | [SCR-24_calendar.md](SCR-24_calendar.md) |
| SCR-25 | カンバンボード | `/kanban` | `templates/kanban/index.html` | 必須 | [SCR-25_kanban.md](SCR-25_kanban.md) |
| SCR-23 | 活動（アクティビティ） | `/activities` | `templates/activities/index.html` | 必須 | [SCR-23_activities.md](SCR-23_activities.md) |

### 1.4 チケット一括・CSV・テンプレート系（5 画面）

| 画面 ID | 画面名 | URL | テンプレート | 認証・権限 | 詳細設計書 |
| :---: | :--- | :--- | :--- | :---: | :--- |
| SCR-13 | チケット一括編集 | `/issues/bulk-edit` | `templates/issues/bulk-edit.html` | 必須 | [SCR-13_issues_bulk_edit.md](SCR-13_issues_bulk_edit.md) |
| SCR-14 | チケット CSV インポート | `/issues/import` | `templates/issues/import.html` | 必須 | [SCR-14_issues_import.md](SCR-14_issues_import.md) |
| SCR-15 | テンプレート一括チケット起票 | `/issues/bulk-new` | `templates/issues/bulk-form.html` | 必須 | [SCR-15_issues_bulk_create.md](SCR-15_issues_bulk_create.md) |
| SCR-16 | チケットテンプレート一覧 | `/issue-templates` | `templates/issue-templates/list.html` | 必須 | [SCR-16_issue_templates_list.md](SCR-16_issue_templates_list.md) |
| SCR-17 | チケットテンプレート登録・編集 | `/issue-templates/new`, `/issue-templates/{id}/edit` | `templates/issue-templates/form.html` | 必須 | [SCR-17_issue_templates_form.md](SCR-17_issue_templates_form.md) |

---

## 2. 共通レイアウト仕様（`fragments/layout.html`）

全画面は以下の共通フラグメント（`frontend/src/main/resources/templates/fragments/layout.html`）と共通スタイルシート（`/css/style.css`）を共有します。

```text
+---------------------------------------------------------------------------------------------------+
| [prj-mgr]  プロジェクト  チケット  テンプレート  工数管理  ユーザー管理(※)   表示名(@user) [ログアウト] |
+---------------------------------------------------------------------------------------------------+
| [成功アラート (.alert-success)] / [エラーアラート (.alert-error)]                                    |
+---------------------------------------------------------------------------------------------------+
|                                                                                                   |
|   メインコンテンツ領域 (.container / .card ベース)                                                  |
|                                                                                                   |
+---------------------------------------------------------------------------------------------------+
```

### 2.1 `<head>` フラグメント (`head(title)`)

- 文字コード `UTF-8`、レスポンシブ viewport 設定。
- CSRF メタタグ出力（`${_csrf != null}` 時）：
  - `<meta name="_csrf" content="${_csrf.token}">`
  - `<meta name="_csrf_header" content="${_csrf.headerName}">`（Ajax `fetch` リクエスト、例：`POST /markdown/preview` で利用）
- タイトル：`<画面タイトル> - prj-mgr`。

### 2.2 ヘッダーフラグメント (`header`)

| 要素 | 表示条件 | 遷移先・動作 |
| :--- | :--- | :--- |
| ブランドリンク `prj-mgr` | 常時表示 | `GET /`（SCR-01） |
| `プロジェクト` | `currentUser != null` | `GET /projects`（SCR-06） |
| `チケット` | `currentUser != null` | `GET /issues`（SCR-10） |
| `ガントチャート` | `currentUser != null` | `GET /gantt`（SCR-19） |
| `カレンダー` | `currentUser != null` | `GET /calendar`（SCR-24） |
| `カンバン` | `currentUser != null` | `GET /kanban`（SCR-25） |
| `お知らせ` | `currentUser != null` | `GET /news`（SCR-28） |
| `検索` / クイック検索欄 | `currentUser != null` | `GET /search` / `GET /search?q=...`（SCR-29） |
| `テンプレート` | `currentUser != null` | `GET /issue-templates`（SCR-16） |
| `工数管理` | `currentUser != null` | `GET /time-entries`（SCR-09） |
| `ユーザー管理` | `currentUser != null && currentUser.admin` | `GET /admin/users`（SCR-05） |
| `祝日管理` | `currentUser != null && currentUser.admin` | `GET /admin/holidays`（SCR-20） |
| `表示名 (@username)` | `currentUser != null` | `GET /profile`（SCR-04） |
| `ログアウト` ボタン | `currentUser != null` | `POST /logout`（CSRF 付き）→ セッション破棄後 `/login` へリダイレクト |
| `日本語 / English` リンク | `currentUser == null` | `?lang=ja` / `?lang=en`（セッション属性 `PRJ_MGR_GUEST_LOCALE` へ保存し表示言語を切替） |
| `ログイン` ボタン | `currentUser == null` | `GET /login`（SCR-02） |
| `新規登録` ボタン | `currentUser == null && hasUsers != null && !hasUsers` | `GET /register`（SCR-03）※登録済みユーザー 0 件時のみ表示 |

### 2.3 アラートフラグメント (`alerts`)

- `successMessage != null`：`.alert.alert-success` に自動エスケープ（`th:text`）して表示。
- `errorMessage != null`：`.alert.alert-error` に自動エスケープ（`th:text`）して表示。

---

## 3. 全画面共通の認証・セキュリティ・エラーハンドリング仕様

| 観点 | 実装クラス | 共通仕様 |
| :--- | :--- | :--- |
| **セッション認証管理** | `SessionAuthHelper` / `AuthController` | HTTP セッションに `PRJ_MGR_ACCESS_TOKEN`（JWT）および `PRJ_MGR_CURRENT_USER`（`UserDto`）を保持。Cookie は `HttpOnly=true`, `SameSite=Lax`。ログイン・新規登録成功時は `request.changeSessionId()` でセッション固定化を防止し、ログアウト・401 時は `session.invalidate()` でセッション自体を破棄。 |
| **多言語ロケール解決** | `WebI18nConfig` / `MessageResolver` / `ActivityLabelHelper` | ログイン中は `currentUser.language()`（`ja` / `en`）を優先し、未ログイン時は `?lang=ja` / `?lang=en` のセッション保存値（既定 `ja`）を使用。全画面文言・確認ダイアログ・静的 JS（`data-*` 経由）・フラッシュ通知・CSV 列ヘッダーを `messages*.properties` から解決。DB 保存区分値（作業分類 5 種等）は不変で、表示ラベルのみ `ActivityLabelHelper` で日英切替。 |
| **共通ヘッダーユーザー注入** | `FrontendExceptionHandler#currentUser` | `@ModelAttribute("currentUser")` により既存セッション（`request.getSession(false)`）からログイン中ユーザー情報を全画面へ自動注入（未ログイン時はセッションを生成せず `null` を返却）。あわせて `currentLang`・`activityLabels` も注入。 |
| **未ログイン時の遷移** | `FrontendExceptionHandler#handleUnauthorized` | 認証必須画面でトークン未保持（`UnauthorizedSessionException`）の場合、セッションをクリアし `errorMessage="ログインしてください。"` で `GET /login` へリダイレクト。 |
| **セッション切れ (401)** | `FrontendExceptionHandler#handleBackendError` | Backend API が `401 Unauthorized` を返した場合、セッションをクリアし `errorMessage="セッションが切れました。再度ログインしてください。"` で `GET /login` へリダイレクト。 |
| **バックエンド通信断・タイムアウト** | `BackendApiClient` / `FrontendExceptionHandler#handleResourceAccess` | `JdkClientHttpRequestFactory`（接続 5 秒・読取 30 秒）を利用。`ResourceAccessException` 発生時は `BackendApiException(503)`（または共通エラーハンドラ）で統一メッセージを設定し `GET /` へリダイレクト。 |
| **その他 API エラー (400/403/404/409/500)** | `FrontendExceptionHandler#handleBackendError`（または各 Controller 個別 `catch`） | 個別 `catch` がない場合、API のエラーメッセージを `errorMessage` フラッシュ属性に設定し `GET /` へリダイレクト。フォーム系 POST は各 Controller で捕捉し自画面へ戻す。 |
| **アップロードサイズ超過** | `FrontendExceptionHandler#handleMaxUploadSize` | `MaxUploadSizeExceededException`（上限 6MB / アプリ制約 5MB）発生時、`errorMessage="アップロード可能なファイルサイズ上限（5MB）を超えています。"` で `GET /issues/import` へリダイレクト。 |
| **CSRF 保護** | `FrontendSecurityConfig` | すべての `POST` フォームへ Thymeleaf (`th:action`) が `_csrf` hidden input を自動挿入。Ajax 通信は `<meta name="_csrf_header">` / `<meta name="_csrf">` をヘッダへ付与。 |
| **XSS 対策** | Thymeleaf / `MarkdownRenderer` | 原則すべて `th:text` で自動 HTML エスケープ。マークダウン描画（`SCR-12` の説明・コメント本文のみ `th:utext`）は CommonMark + Jsoup 許可リストサニタイズ済みの HTML のみ出力。 |
| **検索条件セッション保持** | `SearchFilterSessionStore` / `SessionAuthHelper` | 検索条件を持つ全 9 画面の正常な絞り込み条件を HTTP セッション（`PRJ_MGR_SAVED_SEARCH_FILTERS`）に画面別保存し、作業完了後の条件未指定アクセス時に自動復元（フラッシュメッセージ維持）。`?reset=1` で明示クリア、条件付き遷移リンクはリクエスト優先、復元時 API エラーは自動クリア、ログアウト／401 切れ時に `SessionAuthHelper#clear` で全破棄。 |
