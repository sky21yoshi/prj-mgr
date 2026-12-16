[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-07: プロジェクト作成・編集 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| **画面 ID** | `SCR-07` |
| **画面名** | プロジェクト作成・編集 |
| **URL・HTTP メソッド** | ・新規作成画面表示: `GET /projects/new`<br>・新規作成実行: `POST /projects`<br>・編集画面表示: `GET /projects/{id}/edit`<br>・更新実行: `POST /projects/{id}` |
| **テンプレートパス** | `frontend/src/main/resources/templates/projects/form.html` |
| **対応 Controller** | `org.parfait.prjmgr.frontend.controller.ProjectController`（`createForm`, `create`, `editForm`, `update`） |
| **認証・権限要件** | ログイン必須（HTTP セッション上の JWT トークン必須）。<br>・新規作成: 認証済みユーザーであれば誰でも作成可能（作成後、作成者に「管理者」ロールが自動付与される）。<br>・編集画面表示: 対象プロジェクトの閲覧権限（公開プロジェクト／メンバー／システム管理者）が必要。<br>・更新実行: 対象プロジェクトの `PROJECT_MANAGE` 権限（またはシステム管理者権限）が必要。 |
| **概要** | プロジェクトの新規作成および既存プロジェクトの基本情報編集を単一テンプレート（`isEdit` フラグ切替）で行うフォーム画面。 |

---

## 2. レイアウト構成

![SCR-07: プロジェクト作成・編集 詳細設計書](images/SCR-07_projects_form.png)

共通レイアウト（`fragments/layout.html`）の下に、最大幅 `720px` の中央寄せコンテナ（`main.container` `style="max-width:720px;"`）と単一カード（`section.card`）で入力フォームを表示する。

### 主要セクション解説

1. **ページヘッダー（`.page-header`）**: `isEdit` に応じてタイトル（`新規プロジェクト作成` / `プロジェクト編集`）を切り替え、右端に `一覧へ戻る` ボタンを配置する。ブラウザタブの `<title>` も `新規プロジェクト` / `プロジェクト編集` で切り替わる。
2. **入力フォーム（`<form method="post">`）**: 送信先 URL は `isEdit == true` のとき `/projects/{id}`、`false` のとき `/projects`。Spring Security の CSRF 保護により、Thymeleaf の `th:action` が隠しフィールド `_csrf` を自動出力する。
3. **送信ボタン**: `isEdit` に応じてボタンラベルを `更新する` / `作成する` に切り替える。

---

## 3. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| 一覧へ戻るボタン | なし | リンクボタン (`a.btn`) | - | - | - | 遷移先: `/projects` |
| プロジェクト名 | `name="name"`<br>`id="name"` | テキスト入力 (`input[type=text]`) | 必須 | 新規: 空文字<br>編集: `${project.name}` | ・HTML: `required`<br>・Backend: `@NotBlank`（「プロジェクト名は必須です」）, `@Size(max = 255)` | ラベル: `プロジェクト名 *` |
| 識別子 | `name="identifier"`<br>`id="identifier"` | テキスト入力 (`input[type=text]`) | 必須 | 新規: 空文字<br>編集: `${project.identifier}` | ・HTML: `required`<br>・Backend: `@NotBlank`（「識別子は必須です」）, `@Pattern(regexp = "^[a-z0-9-]+$")`（「識別子は半角英小文字・数字・ハイフンのみ使用できます」）, `@Size(max = 64)`<br>・一意制約: 他プロジェクトと重複不可（409 Conflict） | ラベル: `識別子（半角英小文字・数字・ハイフン） *` |
| 親プロジェクト | `name="parentId"`<br>`id="parentId"` | セレクト (`select`) | 任意 | 新規: `""`（`-- なし --`）<br>編集: `${project.parentId}` に一致する選択肢 | ・Backend: 指定時は存在チェック（404）。更新時は自身と同じ ID を指定不可（400） | 選択肢は `-- なし --` + `projects` 一覧（表示形式: `プロジェクト名 (識別子)`）。<br>編集時は `th:if="${project == null \|\| p.id != project.id}"` により自分自身を除外 |
| ステータス | `name="status"`<br>`id="status"` | セレクト (`select`) | 任意（既定値あり） | 新規: `ACTIVE`<br>編集: `${project.status}` | ・選択肢固定: `ACTIVE`, `ARCHIVED`, `CLOSED`<br>・Controller: `@RequestParam(defaultValue = "ACTIVE")`<br>・Backend: `@Size(max = 32)` | |
| 公開プロジェクトにする | `name="publicProject"`<br>(`id` なし) | チェックボックス (`input[type=checkbox]`, `value="true"`) | 任意 | 新規: チェック済み (`true`)<br>編集: `${project.publicProject}` | ・未チェック送信時は Controller の `@RequestParam(defaultValue = "false")` により `false` として送信される | |
| 概要・説明 | `name="description"`<br>`id="description"` | テキストエリア (`textarea`) | 任意 | 新規: 空文字<br>編集: `${project.description}` | ・文字数上限なし（DB `TEXT`） | |
| 送信ボタン | なし | 送信ボタン (`button[type=submit].btn.btn-primary`) | - | 新規: `作成する`<br>編集: `更新する` | - | フォーム送信実行 |

---

## 4. ボタン・イベント・画面動作

本画面に固有の JavaScript 処理は存在せず、HTML5 標準の `required` バリデーションおよびフォーム POST 送信で動作する。

| 操作・イベント | トリガー要素 | HTTP メソッド / URL | 処理フロー・画面動作 | 遷移先 |
| :--- | :--- | :--- | :--- | :--- |
| 新規作成フォーム表示 | `SCR-06`「新規プロジェクト作成」等 | `GET /projects/new` | 1. JWT 検証。<br>2. 親プロジェクト候補取得のため `apiClient.listProjects(token)` を呼び出し。<br>3. `currentUser`, `projects`, `isEdit=false` を設定しフォーム表示。 | 自画面 (`projects/form.html`) |
| 新規作成実行 | 「作成する」ボタン | `POST /projects` | 1. JWT 検証。<br>2. `apiClient.createProject(token, ProjectRequest)` を呼び出し。<br>3. 成功時: ログ出力し、`successMessage="プロジェクトを作成しました。"` をフラッシュ属性へ設定して作成されたプロジェクトの詳細画面へリダイレクト。<br>4. `BackendApiException` 発生時: リダイレクトせず `projects` を再取得し `errorMessage=ex.getMessage()`, `isEdit=false` を Model に設定して `projects/form` を再描画。 | 成功: `SCR-08` (`/projects/{created.id}`)<br>失敗: 自画面再描画 (`projects/form.html`) |
| 編集フォーム表示 | `SCR-06` / `SCR-08`「編集」ボタン | `GET /projects/{id}/edit` | 1. JWT 検証。<br>2. `apiClient.getProject(token, id)` と `apiClient.listProjects(token)` を呼び出し。<br>3. `currentUser`, `project`, `projects`, `isEdit=true` を設定しフォーム表示。 | 自画面 (`projects/form.html`) |
| 更新実行 | 「更新する」ボタン | `POST /projects/{id}` | 1. JWT 検証。<br>2. `apiClient.updateProject(token, id, ProjectRequest)` を呼び出し。<br>3. 成功時: `successMessage="プロジェクトを更新しました。"` をフラッシュ属性へ設定して詳細画面へリダイレクト。<br>4. `BackendApiException` 発生時: `errorMessage=ex.getMessage()` をフラッシュ属性へ設定して編集画面へリダイレクト。 | 成功: `SCR-08` (`/projects/{id}`)<br>失敗: `GET /projects/{id}/edit` へリダイレクト |
| 一覧へ戻る | 「一覧へ戻る」ボタン | `GET /projects` | 入力内容を保存せずプロジェクト一覧画面へ遷移。 | `SCR-06` (`/projects`) |

---

## 5. 連携 API・データ入出力

### 初期表示時

| 呼び出しタイミング | メソッド | Backend エンドポイント | 認証ヘッダ | リクエストパラメータ / ボディ | 主なレスポンス項目 |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 新規作成画面表示 (`createForm`) | `GET` | `/api/projects` | `Authorization: Bearer <token>` | なし | `List<ProjectDto>`（親プロジェクト候補の `id`, `name`, `identifier` を使用） |
| 編集画面表示 (`editForm`) | `GET` | `/api/projects/{id}` | `Authorization: Bearer <token>` | パス: `id` | `ProjectDto`（`id`, `parentId`, `identifier`, `name`, `description`, `status`, `publicProject`） |
| 編集画面表示 (`editForm`) | `GET` | `/api/projects` | `Authorization: Bearer <token>` | なし | `List<ProjectDto>`（親プロジェクト候補用） |

### 操作時

| 呼び出しタイミング | メソッド | Backend エンドポイント | 認証ヘッダ | リクエストボディ (`ProjectRequest`) | 主なレスポンス項目 (`ProjectDto`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 新規作成 (`create`) | `POST` | `/api/projects` | `Authorization: Bearer <token>` | `parentId` (Long, 任意), `identifier` (String), `name` (String), `description` (String, 任意), `status` (String), `publicProject` (Boolean) | 作成された `ProjectDto`（リダイレクト先 URL 構築に `id` を使用） |
| 更新 (`update`) | `PUT` | `/api/projects/{id}` | `Authorization: Bearer <token>` | 同上 (`ProjectRequest`) | 更新後の `ProjectDto` |

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | システム挙動・表示メッセージ |
| :--- | :--- | :--- |
| **入力バリデーションエラー（400）** | 識別子に許可文字（`^[a-z0-9-]+$`）以外を入力、必須項目空白、文字数超過、または更新時に自身を親プロジェクトに指定（`自分自身を親プロジェクトに設定できません`） | ・新規作成時: `ProjectController#create` が `BackendApiException` を捕捉し、`errorMessage` にバックエンドのメッセージ（詳細リストがある場合は `メッセージ (詳細1, 詳細2)` 形式）を設定してフォームを再描画する。**※ `project` オブジェクトを Model へ再設定しないため、入力内容は初期状態に戻る。**<br>・更新時: `ProjectController#update` が捕捉し、`errorMessage` フラッシュ属性付きで `GET /projects/{id}/edit` へリダイレクトする（DB 上の既存値が再表示される）。 |
| **識別子重複エラー（409 Conflict）** | 既に存在する `identifier` で新規作成、または他プロジェクトの `identifier` へ変更 | バックエンドから `プロジェクト識別子は既に使用されています: <identifier>` が返却され、上記バリデーションエラーと同様に画面上に `errorMessage` として表示される。 |
| **権限不足（403 Forbidden）** | ・編集画面表示時: 非公開かつ未所属プロジェクトへ直接アクセス（`このプロジェクトを閲覧する権限がありません`）<br>・更新実行時: `PROJECT_MANAGE` 権限を持たないメンバーまたは非メンバーが送信（`このプロジェクトのメンバーではありません` / `必要な権限がありません: PROJECT_MANAGE`） | ・編集画面表示時（`GET /projects/{id}/edit`）: Controller で catch しないため `FrontendExceptionHandler` が `errorMessage` 付きで `/` へリダイレクト。<br>・更新実行時（`POST /projects/{id}`）: `ProjectController#update` が catch し、`errorMessage` フラッシュ属性付きで `GET /projects/{id}/edit` へリダイレクト。 |
| **対象未存在（404 Not Found）** | 存在しないプロジェクト ID で編集画面を開いた場合、または存在しない `parentId` を指定した場合（`プロジェクトが見つかりません: <id>`） | 画面表示時は `FrontendExceptionHandler` により `/` へリダイレクト。送信時は各 POST ハンドラの `BackendApiException` 処理により `errorMessage` を表示。 |
| **未ログイン / セッション切れ（401）** | セッション未認証、または API 応答が HTTP `401` | ・`GET` 時および `requireToken` 失敗時: `FrontendExceptionHandler` がセッションを破棄して `/login` へリダイレクト（未ログイン: `ログインしてください。` / 401: `セッションが切れました。再度ログインしてください。`）。<br>・**注意**: `POST /projects`・`POST /projects/{id}` で API が `401` を返した場合、Controller 内の `catch (BackendApiException ex)` が先に捕捉する。新規作成では `catch` 内の `apiClient.listProjects(token)` で再度 `401` が送出されて `FrontendExceptionHandler` 経由で `/login` へ遷移し、更新ではリダイレクト先の `GET /projects/{id}/edit` で `401` が送出されて `/login` へ遷移する。 |
| **フラッシュメッセージ** | 作成成功・更新成功・更新エラー時 | ・作成成功: `プロジェクトを作成しました。`（`SCR-08` 上部に表示）<br>・更新成功: `プロジェクトを更新しました。`（`SCR-08` 上部に表示）<br>・エラー時: `errorMessage` を赤色アラートで表示 |
| **公開フラグの初期値と未チェック送信** | 新規作成時にチェックを外して送信した場合 | HTML のチェックボックスは未チェック時にパラメータ自体が送信されないが、Controller 側の `@RequestParam(defaultValue = "false") boolean publicProject` により `false` として正しく処理される。 |
