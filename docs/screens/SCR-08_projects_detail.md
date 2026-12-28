[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-08: プロジェクト詳細 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| **画面 ID** | `SCR-08` |
| **画面名** | プロジェクト詳細 |
| **URL・HTTP メソッド** | ・詳細画面表示: `GET /projects/{id}`<br>・プロジェクト削除: `POST /projects/{id}/delete`<br>・バージョン追加: `POST /projects/{id}/versions`<br>・バージョン編集: `POST /projects/{id}/versions/{versionId}/edit`<br>・バージョンステータス変更: `POST /projects/{id}/versions/{versionId}/status`<br>・メンバー追加・ロール変更: `POST /projects/{id}/members`<br>・メンバー削除: `POST /projects/{id}/members/{userId}/delete` |
| **テンプレートパス** | `frontend/src/main/resources/templates/projects/detail.html`（補助 JS: `static/js/milestone-status.js`） |
| **対応 Controller** | `org.parfait.prjmgr.frontend.controller.ProjectController`（`detail`, `delete`, `createVersion`, `updateVersion`, `updateVersionStatus`, `upsertMember`, `removeMember`） |
| **認証・権限要件** | ログイン必須（HTTP セッション上の JWT トークン必須）。<br>・閲覧: 公開プロジェクト、システム管理者、または対象プロジェクトのメンバーであること。<br>・更新系操作（プロジェクト削除、バージョン追加、メンバー追加／ロール変更、メンバー削除）: 対象プロジェクトの `PROJECT_MANAGE` 権限（またはシステム管理者権限）が必要。 |
| **概要** | 特定プロジェクトの概要・説明表示と、配下のバージョン（マイルストーン）管理およびプロジェクトメンバー・ロール管理を行う詳細画面。チケット一覧・起票やプロジェクト編集への導線も備える。 |

---

## 2. レイアウト構成

![SCR-08: プロジェクト詳細 詳細設計書](images/SCR-08_projects_detail.png)

共通レイアウト（`fragments/layout.html`）の下に、上部「プロジェクト概要カード（`section.card`）」と下部「2 カラムグリッド（`div.grid-2`：左＝バージョン管理、右＝メンバー管理）」で構成される。

### 主要セクション解説

1. **プロジェクト概要カード**: プロジェクト名（`h1`）、識別子（`識別子: <identifier>`）、ステータスバッジ、右上の操作ボタン群（`チケット一覧`、`チケット起票`、`編集`、`削除`）、および説明文を表示する。
2. **左カード「バージョン（マイルストーン）」**: 登録済みバージョンの一覧テーブル（期日昇順・ID 昇順）と、区切り線の下に「バージョン追加」フォームを配置する。
3. **右カード「メンバー管理」**: 所属メンバーと付与ロールの一覧テーブル（各行に削除ボタン付き）と、区切り線の下に「メンバー追加・ロール変更」フォームを配置する。

---

## 3. 項目定義

### 3.1 プロジェクト概要セクション

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| プロジェクト名 | なし | 見出し (`h1`) | - | `${project.name}` | - | `<title>` にも使用 |
| 識別子 | なし | テキスト (`span.muted`) | - | `'識別子: ' + ${project.identifier}` | - | |
| ステータス | なし | バッジ (`span.badge`) | - | `${project.status}` | - | `ACTIVE` / `ARCHIVED` / `CLOSED` 等 |
| チケット一覧ボタン | なし | リンクボタン (`a.btn.btn-primary`) | - | `チケット一覧` | - | 遷移先: `/issues?projectId={id}` |
| Wiki ボタン | なし | リンクボタン (`a.btn`) | - | `Wiki` | - | 遷移先: `/projects/{id}/wiki`（SCR-26） |
| チケット起票ボタン | なし | リンクボタン (`a.btn`) | - | `チケット起票` | - | 遷移先: `/issues/new?projectId={id}` |
| 編集ボタン | なし | リンクボタン (`a.btn`) | - | `編集` | - | 遷移先: `/projects/{id}/edit` |
| 削除ボタン | なし | 送信ボタン (`button[type=submit].btn.btn-danger`) | - | `削除` | - | `POST /projects/{id}/delete`。クリック時に確認ダイアログ表示 |
| 説明 | なし | テキスト (`p`) | - | `${project.description}` | - | `description` が `null` または空白のみの場合は `説明はありません。` を表示 |

### 3.2 バージョン（マイルストーン）セクション

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| 空状態メッセージ | なし | テキスト (`p.muted`) | - | `バージョンはまだありません。` | - | `versions == null \|\| versions.isEmpty()` のとき表示 |
| バージョン名（一覧） | なし | 表示項目 (`td`) | - | `${v.name}` | - | |
| 期日（一覧） | なし | 表示項目 (`td`) | - | `${v.dueDate != null ? v.dueDate : '-'}` | - | ISO 日付形式 (`yyyy-MM-dd`)。未設定時は `-` |
| 状態（一覧） | なし | バッジ (`span.badge`) | - | `${v.status}` の日本語表示 | - | `進行中 (OPEN)` / `ロック (LOCKED)` / `完了 (CLOSED)` |
| ステータス変更（一覧操作） | `name="status"` | セレクト＋変更ボタン (`form[data-milestone-status-form]`) | 必須 | 現在ステータス | ・`OPEN` / `LOCKED` / `CLOSED` のみ許可<br>・「完了」変更時に `milestone-status.js` で確認ダイアログ表示 | `project.canManage == true` の場合のみ表示。`POST /projects/{id}/versions/{vid}/status` |
| バージョン編集（一覧操作） | `name="name"`, `dueDate`, `description`, `status` | 折りたたみフォーム (`details`) | `name` 必須 | 既存バージョン値 | ・`PUT /api/projects/{id}/versions/{vid}` 相当の検証 | `project.canManage == true` の場合のみ表示。`POST /projects/{id}/versions/{vid}/edit` |
| バージョン名（追加） | `name="name"`<br>`id="v-name"` | テキスト入力 (`input[type=text]`) | 必須 | 空文字 | ・HTML: `required`<br>・Backend: `@NotBlank`（「バージョン名は必須です」）, `@Size(max = 128)`<br>・プロジェクト内で同名重複不可（409 Conflict） | ラベル: `バージョン名 *` |
| 期日（追加） | `name="dueDate"`<br>`id="v-due"` | 日付入力 (`input[type=date]`) | 任意 | 空文字 | ・Controller: `@DateTimeFormat(iso = ISO.DATE)` | |
| 説明（追加） | `name="description"`<br>`id="v-desc"` | テキスト入力 (`input[type=text]`) | 任意 | 空文字 | ・文字数上限なし（DB `TEXT`） | |
| 追加ボタン | なし | 送信ボタン (`button[type=submit].btn.btn-primary.btn-sm`) | - | `追加` | - | `POST /projects/{id}/versions`。<br>※ `status` 入力欄はなく、Controller の既定値 `"OPEN"` で送信 |

### 3.3 メンバー管理セクション

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| 空状態メッセージ | なし | テキスト (`p.muted`) | - | `メンバーはまだいません。` | - | `members == null \|\| members.isEmpty()` のとき表示 |
| ユーザー（一覧） | なし | 表示項目 (`td`) | - | `${m.displayName} + ' (@' + ${m.username} + ')'` | - | |
| ロール（一覧） | なし | バッジ群 (`span.badge`) | - | `${m.roleNames}` を繰り返し表示 | - | 複数ロールを横並び表示 |
| 削除ボタン（メンバー） | なし | 送信ボタン (`button[type=submit].btn.btn-danger.btn-sm`) | - | `削除` | - | `POST /projects/{id}/members/{uid}/delete`。<br>※ 確認ダイアログは設定されていない |
| ユーザー（追加・変更） | `name="userId"`<br>`id="m-user"` | セレクト (`select`) | 必須 | 先頭ユーザー | ・HTML: `required`<br>・Backend: `@NotNull`（「ユーザーIDは必須です」）、存在チェック（404） | `users` 全件を表示（形式: `表示名 (@username)`）。既存メンバーを選択した場合はロール上書き（Upsert）となる |
| ロール（複数選択可） | `name="roleIds"`<br>(`id` なし) | チェックボックス群 (`input[type=checkbox]`, `value="${r.id}"`) | 必須（1つ以上） | すべて未選択 | ・Frontend Controller: 未選択時（`null` / 空）は API 呼び出し前にエラー返却（`ロールを1つ以上選択してください。`）<br>・Backend: `@NotEmpty`（「ロールIDは1つ以上指定してください」）、全 ID の存在チェック（404） | `roles` マスタ（`MasterResponse.roles()`）を繰り返し表示 |
| 保存ボタン | なし | 送信ボタン (`button[type=submit].btn.btn-primary.btn-sm`) | - | `保存` | - | `POST /projects/{id}/members` |

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | HTTP メソッド / URL | 処理フロー・JS 動作 | 遷移先 |
| :--- | :--- | :--- | :--- | :--- |
| 初期表示 | `SCR-06` 等からの遷移 | `GET /projects/{id}` | 1. JWT 検証。<br>2. マスタ・プロジェクト詳細・バージョン一覧・メンバー一覧・ユーザー一覧の 5 API を順次呼び出し。<br>3. `currentUser`, `project`, `versions`, `members`, `users`, `roles` を Model に設定し表示。 | 自画面 (`projects/detail.html`) |
| チケット一覧表示 | 「チケット一覧」ボタン | `GET /issues?projectId={id}` | 当該プロジェクトで絞り込んだチケット一覧へ遷移。 | チケット一覧 (`/issues?projectId={id}`) |
| お知らせ一覧表示 | 「お知らせ」ボタン | `GET /projects/{id}/news` | 当該プロジェクトのお知らせ一覧（SCR-28）へ遷移。 | `SCR-28` (`/projects/{id}/news`) |
| チケット起票 | 「チケット起票」ボタン | `GET /issues/new?projectId={id}` | 当該プロジェクトを初期選択したチケット起票画面へ遷移。 | チケット起票 (`/issues/new?projectId={id}`) |
| プロジェクト編集 | 「編集」ボタン | `GET /projects/{id}/edit` | プロジェクト編集フォームへ遷移。 | `SCR-07` (`/projects/{id}/edit`) |
| プロジェクト削除 | 「削除」ボタン（概要カード） | `POST /projects/{id}/delete` | 1. インライン JS: `onclick="return confirm('このプロジェクトを削除しますか？')"` を実行。キャンセル時は送信中止。<br>2. 承認時: `apiClient.deleteProject(token, id)` を呼び出し。<br>3. `successMessage="プロジェクトを削除しました。"` を設定し一覧へリダイレクト。 | 成功: `SCR-06` (`/projects`) |
| バージョン追加 | 「追加」ボタン | `POST /projects/{id}/versions` | 1. JWT 検証。<br>2. `apiClient.createVersion(token, id, VersionRequest)` を呼び出し（`status` は既定値 `"OPEN"`）。<br>3. 成功時: `successMessage="バージョンを追加しました。"`。<br>4. 失敗時: `errorMessage=ex.getMessage()`。 | 自画面へリダイレクト (`GET /projects/{id}`) |
| メンバー追加・ロール変更 | 「保存」ボタン | `POST /projects/{id}/members` | 1. JWT 検証。<br>2. `roleIds` が `null` または空の場合、`errorMessage="ロールを1つ以上選択してください。"` を設定して即座にリダイレクト。<br>3. `apiClient.upsertProjectMember(token, id, ProjectMemberRequest)` を呼び出し。<br>4. 成功時: `successMessage="メンバーを更新しました。"`。<br>5. 失敗時: `errorMessage=ex.getMessage()`。 | 自画面へリダイレクト (`GET /projects/{id}`) |
| メンバー削除 | 各メンバー行の「削除」ボタン | `POST /projects/{id}/members/{userId}/delete` | 1. 確認ダイアログなしで即座に POST 送信。<br>2. `apiClient.removeProjectMember(token, id, userId)` を呼び出し。<br>3. `successMessage="メンバーを削除しました。"` を設定しリダイレクト。 | 成功: 自画面へリダイレクト (`GET /projects/{id}`) |

---

## 5. 連携 API・データ入出力

### 初期表示時（`ProjectController#detail`）

| 呼び出し順 | メソッド | Backend エンドポイント | 認証ヘッダ | 主なレスポンス型・使用項目 |
| :---: | :--- | :--- | :--- | :--- |
| 1 | `GET` | `/api/masters` | `Authorization: Bearer <token>` | `MasterResponse`（`roles`: `id`, `name`） |
| 2 | `GET` | `/api/projects/{id}` | `Authorization: Bearer <token>` | `ProjectDto`（`id`, `identifier`, `name`, `description`, `status`） |
| 3 | `GET` | `/api/projects/{projectId}/versions` | `Authorization: Bearer <token>` | `List<VersionDto>`（`name`, `dueDate`, `status`） |
| 4 | `GET` | `/api/projects/{projectId}/members` | `Authorization: Bearer <token>` | `List<ProjectMemberDto>`（`userId`, `username`, `displayName`, `roleNames`） |
| 5 | `GET` | `/api/users` | `Authorization: Bearer <token>` | `List<UserDto>`（`id`, `username`, `displayName`） |

### 操作時

| 操作 | メソッド | Backend エンドポイント | リクエストボディ | レスポンス |
| :--- | :--- | :--- | :--- | :--- |
| プロジェクト削除 | `DELETE` | `/api/projects/{id}` | なし | ボディなし (`204 No Content` 等) |
| バージョン追加 | `POST` | `/api/projects/{projectId}/versions` | `VersionRequest` (`name`, `description`, `dueDate`, `status="OPEN"`) | `VersionDto` |
| メンバー追加・更新 | `PUT` | `/api/projects/{projectId}/members` | `ProjectMemberRequest` (`userId`, `roleIds`) | `ProjectMemberDto` |
| メンバー削除 | `DELETE` | `/api/projects/{projectId}/members/{userId}` | なし | ボディなし |

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | システム挙動・表示メッセージ |
| :--- | :--- | :--- |
| **ロール未選択（フロントエンド事前検証）** | メンバー追加・ロール変更フォームでロールのチェックボックスを 1 つも選ばず送信 | `ProjectController#upsertMember` が API を呼ばずに `errorMessage="ロールを1つ以上選択してください。"` をフラッシュ属性へ設定し、`GET /projects/{id}` へリダイレクト。 |
| **バージョン名重複（409 Conflict）** | 同一プロジェクト内に既に存在するバージョン名で追加 | バックエンドから `同名のバージョンが既に存在します: <name>` が返却され、`createVersion` が捕捉して `errorMessage` 付きで `GET /projects/{id}` へリダイレクト。 |
| **バリデーションエラー（400）** | バージョン名の空白・128 文字超など | `createVersion` / `upsertMember` が `BackendApiException` を捕捉し、`errorMessage` 付きで `GET /projects/{id}` へリダイレクト。 |
| **権限不足（403 Forbidden）** | ・画面表示時: 非公開かつ未所属プロジェクトへアクセス（`このプロジェクトを閲覧する権限がありません`）<br>・操作時: `PROJECT_MANAGE` 権限なしで削除・バージョン追加・メンバー操作を実行（`このプロジェクトのメンバーではありません` / `必要な権限がありません: PROJECT_MANAGE`） | ・**画面表示 (`GET /projects/{id}`)、プロジェクト削除 (`POST /{id}/delete`)、メンバー削除 (`POST /{id}/members/{userId}/delete`)**: Controller 内で `BackendApiException` を catch していないため、`FrontendExceptionHandler` が `errorMessage` を設定して `/`（ダッシュボード）へリダイレクトする。<br>・**バージョン追加 (`POST /{id}/versions`)、メンバー追加・変更 (`POST /{id}/members`)**: Controller 内で catch し、`errorMessage` 付きで `GET /projects/{id}` へリダイレクトする。 |
| **対象未存在（404 Not Found）** | 存在しないプロジェクト ID、削除対象メンバー未存在（`プロジェクトメンバーが見つかりません`）、存在しないユーザー／ロール指定 | 上記 403 と同じく、catch ありハンドラは `GET /projects/{id}` へ、catch なしハンドラ（`detail`, `delete`, `removeMember`）は `/` へ `errorMessage` 付きでリダイレクトする。 |
| **未ログイン / セッション切れ（401）** | セッション未認証、または API 応答が HTTP `401` | `FrontendExceptionHandler` がセッションを破棄して `/login` へリダイレクト（未ログイン: `ログインしてください。` / 401: `セッションが切れました。再度ログインしてください。`）。<br>※ `createVersion` / `upsertMember` で `401` が返った場合は一度 `GET /projects/{id}` へリダイレクトされ、その初期表示 API 呼び出しの `401` により `/login` へ遷移する。 |
| **フラッシュメッセージ** | 各種操作の成功・失敗時 | 成功メッセージ一覧:<br>・`プロジェクトを作成しました。`（`SCR-07` から遷移）<br>・`プロジェクトを更新しました。`（`SCR-07` から遷移）<br>・`バージョンを追加しました。`<br>・`メンバーを更新しました。`<br>・`メンバーを削除しました。` |
| **空データ表示** | 説明未設定、バージョン 0 件、メンバー 0 件 | それぞれ `説明はありません。`、`バージョンはまだありません。`、`メンバーはまだいません。` を表示し、一覧テーブルは非表示とする。 |
| **CSRF トークン保護** | 全 POST フォーム（プロジェクト削除、バージョン追加、メンバー追加・変更、メンバー削除） | Spring Security の CSRF 保護が有効であり、各 `<form th:action=... method="post">` に自動埋め込みされる `_csrf` トークンが必須。 |


> 補足（2026-12-18 追記）: ヘッダー操作ボタン群に「リポジトリ」（`/projects/{id}/repository`、SCR-18）への遷移ボタンを追加。
