[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-06: プロジェクト一覧 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| **画面 ID** | `SCR-06` |
| **画面名** | プロジェクト一覧 |
| **URL・HTTP メソッド** | `GET /projects` |
| **テンプレートパス** | `frontend/src/main/resources/templates/projects/list.html` |
| **対応 Controller** | `org.parfait.prjmgr.frontend.controller.ProjectController#list` |
| **認証・権限要件** | ログイン必須（HTTP セッション上の JWT トークン必須）。<br>表示対象は、システム管理者の場合は全プロジェクト、一般ユーザーの場合は「公開プロジェクト（`publicProject = true`）」または「自身がメンバーとして所属するプロジェクト」のみ。 |
| **概要** | ログインユーザーが閲覧可能なプロジェクトを一覧テーブル形式で表示する画面。新規プロジェクト作成、各プロジェクトの詳細閲覧・編集、およびプロジェクトで絞り込んだチケット一覧への遷移起点となる。 |

---

## 2. レイアウト構成

![SCR-06: プロジェクト一覧 詳細設計書](images/SCR-06_projects_list.png)

共通レイアウト（`fragments/layout.html`）のヘッダー・フラッシュメッセージ領域の下に、単一カード構成（`main.container` / `section.card`）で一覧を表示する。

### 主要セクション解説

1. **ページヘッダー（`.page-header`）**: 画面タイトル `プロジェクト一覧` と、右端にプライマリボタン `新規プロジェクト作成` を配置する。
2. **空状態メッセージ**: `projects` が `null` または空リストの場合のみ、`登録されているプロジェクトはありません。` をミュートテキスト（`.muted`）で表示する。
3. **プロジェクト一覧テーブル**: `projects` が 1 件以上ある場合のみ `<table>` を描画し、各プロジェクトの基本属性および操作リンクを 1 行ずつ表示する。

---

## 3. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| 新規プロジェクト作成ボタン | なし | リンクボタン (`a.btn.btn-primary`) | - | - | - | 常時表示。遷移先: `/projects/new` |
| 空状態メッセージ | なし | テキスト (`p.muted`) | - | `登録されているプロジェクトはありません。` | - | `projects == null \|\| projects.isEmpty()` のときのみ表示 |
| ID | なし | 表示項目 (`td`) | - | `${p.id}` | - | テーブル行。プロジェクト ID |
| 識別子 | なし | 表示項目 (`td`) | - | `${p.identifier}` | - | テーブル行。プロジェクト識別子 |
| プロジェクト名 | なし | テキストリンク (`td > a`) | - | `${p.name}` | - | 遷移先: `/projects/{id}`（プロジェクト詳細） |
| ステータス | なし | バッジ (`span.badge`) | - | `${p.status}` | - | `ACTIVE` / `ARCHIVED` / `CLOSED` 等を表示 |
| 公開 | なし | 表示項目 (`td`) | - | `${p.publicProject ? '公開' : '非公開'}` | - | `boolean` 値を日本語ラベルへ変換して表示 |
| チケットボタン | なし | リンクボタン (`a.btn.btn-sm`) | - | `チケット` | - | 遷移先: `/issues?projectId={id}` |
| 編集ボタン | なし | リンクボタン (`a.btn.btn-sm`) | - | `編集` | - | 遷移先: `/projects/{id}/edit`。<br>※ 一覧画面上では権限による非表示制御を行わず全行に表示し、更新実行時にバックエンドで `PROJECT_MANAGE` 権限を検証する |

---

## 4. ボタン・イベント・画面動作

本画面に固有の JavaScript 処理は存在せず、すべて標準の HTML リンク遷移（`GET`）で動作する。

| 操作・イベント | トリガー要素 | HTTP メソッド / URL | 処理フロー・画面動作 | 遷移先 |
| :--- | :--- | :--- | :--- | :--- |
| 初期表示 | URL アクセス / ヘッダー「プロジェクト」リンク | `GET /projects` | 1. `SessionAuthHelper#requireToken` でセッション上の JWT を検証。<br>2. `BackendApiClient#listProjects(token)` で閲覧可能プロジェクト一覧を取得。<br>3. `currentUser`, `projects` を Model に設定し、`projects/list` をレンダリング。 | 自画面 (`projects/list.html`) |
| 新規プロジェクト作成 | 「新規プロジェクト作成」ボタン | `GET /projects/new` | プロジェクト新規作成フォーム画面へ遷移。 | `SCR-07` (`/projects/new`) |
| プロジェクト詳細表示 | 各行の「プロジェクト名」リンク | `GET /projects/{id}` | 対象プロジェクトの詳細画面へ遷移。 | `SCR-08` (`/projects/{id}`) |
| プロジェクト別チケット一覧表示 | 各行の「チケット」ボタン | `GET /issues?projectId={id}` | `projectId` で絞り込んだチケット一覧画面へ遷移。 | チケット一覧 (`/issues?projectId={id}`) |
| プロジェクト編集 | 各行の「編集」ボタン | `GET /projects/{id}/edit` | 対象プロジェクトの編集フォーム画面へ遷移。 | `SCR-07` (`/projects/{id}/edit`) |

---

## 5. 連携 API・データ入出力

### 初期表示時

| 呼び出しタイミング | メソッド | Backend エンドポイント | 認証ヘッダ | リクエストパラメータ / ボディ | 主なレスポンス項目 (`List<ProjectDto>`) |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 初期表示 (`ProjectController#list`) | `GET` | `/api/projects` | `Authorization: Bearer <token>` | なし | `id` (Long), `parentId` (Long), `identifier` (String), `name` (String), `description` (String), `status` (String), `publicProject` (boolean), `createdAt` (OffsetDateTime), `updatedAt` (OffsetDateTime) |

※ 本画面で実際に表示に利用するレスポンス項目は `id`, `identifier`, `name`, `status`, `publicProject` の 5 項目。

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | システム挙動・表示メッセージ |
| :--- | :--- | :--- |
| **未ログイン** | セッションに `PRJ_MGR_ACCESS_TOKEN` が存在しない／空文字の状態でアクセス | `SessionAuthHelper#requireToken` が `UnauthorizedSessionException` を送出し、`FrontendExceptionHandler` がセッションを破棄して `/login` へリダイレクト（フラッシュメッセージ `errorMessage`: `ログインしてください。`）。 |
| **セッション切れ（401）** | バックエンド `/api/projects` が HTTP `401` を返却（JWT 有効期限切れ・署名無効等） | `FrontendExceptionHandler#handleBackendError` がセッションを破棄して `/login` へリダイレクト（フラッシュメッセージ `errorMessage`: `セッションが切れました。再度ログインしてください。`）。 |
| **その他 API エラー（403 / 500 等）** | バックエンド `/api/projects` が 401 以外のエラー応答を返却 | `FrontendExceptionHandler#handleBackendError` がバックエンドのエラーメッセージ（解析不能時は `バックエンド API でエラーが発生しました (<status>)`）を `errorMessage` フラッシュ属性に設定し、`/`（ダッシュボード）へリダイレクト。 |
| **フラッシュメッセージ表示** | プロジェクト削除完了後（`SCR-08` からリダイレクト）等 | 共通フラグメント `fragments/layout :: alerts` により、`successMessage`（例: `プロジェクトを削除しました。`）を緑色アラート、`errorMessage` を赤色アラートで画面上部に表示する。 |
| **空データ（0 件）** | 閲覧可能なプロジェクトが 0 件の場合 | テーブルを描画せず、`登録されているプロジェクトはありません。` のメッセージを表示する。 |
| **ページネーションなし** | プロジェクトが多数登録されている場合 | `/api/projects` はページングなしで閲覧可能プロジェクト全件を返却し、一覧テーブルにすべて表示する。 |
