# SCR-18: GitHub リポジトリ連携・コミット一覧 詳細設計書

## 1. 画面基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | SCR-18 |
| 画面名 | GitHub リポジトリ連携・コミット一覧 |
| URL | `GET /projects/{projectId}/repository`（ページング: `?page=0`） |
| テンプレート | `frontend/src/main/resources/templates/projects/repository.html` |
| コントローラ | `org.parfait.prjmgr.frontend.controller.ProjectRepositoryController` |
| 認証・権限 | ログイン必須・対象プロジェクトの閲覧権限（設定保存・接続テスト・連携解除は `PROJECT_MANAGE` 権限必須） |
| 概要 | プロジェクトに紐づく GitHub リポジトリの連携設定・接続確認・Webhook 受信先 URL 表示、および Webhook 経由で取り込んだコミット履歴のページング一覧表示を行う画面。 |

---

## 2. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 備考 |
| :--- | :--- | :--- | :---: | :--- |
| GitHub オーナー名 | `name="owner"` / `id="repo-owner"` | `<input type="text">` | 必須 | 1〜100 文字、`^[A-Za-z0-9._-]+$` |
| GitHub リポジトリ名 | `name="repoName"` / `id="repo-name"` | `<input type="text">` | 必須 | 1〜100 文字、`^[A-Za-z0-9._-]+$` |
| 対象ブランチ | `name="targetBranch"` / `id="repo-branch"` | `<input type="text">` | 必須 | 既定値 `main`（単一ブランチ） |
| Webhook シークレット | `name="webhookSecret"` / `id="repo-secret"` | `<input type="password">` | 新規時必須 | 8〜255 文字。更新時空欄は既存値維持。画面・API へ平文再表示なし |
| Personal Access Token | `name="accessToken"` / `id="repo-pat"` | `<input type="password">` | 任意 | プライベートリポジトリ向け。更新時空欄は既存値維持、`clearAccessToken` でクリア可 |
| Webhook 受信先 URL | `id="webhook-url-display"` | `<code>` | - | `app.webhook.public-base-url`（未設定時は `backend.api.base-url`）＋ `webhookPath` |
| コミット一覧テーブル | - | `<table>` | - | 短縮ハッシュ（GitHub 外部リンク）・メッセージ・作成者・コミット日時・関連チケットリンク（20 件/ページ） |

---

## 3. 連携 API

| HTTP | エンドポイント | 用途 |
| :---: | :--- | :--- |
| `GET` | `/api/projects/{projectId}/repository` | 連携設定取得（未登録時は 404 → 画面側で未設定表示） |
| `PUT` | `/api/projects/{projectId}/repository` | 連携設定登録・更新（`PROJECT_MANAGE`） |
| `POST` | `/api/projects/{projectId}/repository/test` | GitHub 接続テスト（`PROJECT_MANAGE`） |
| `DELETE` | `/api/projects/{projectId}/repository` | 連携解除（`PROJECT_MANAGE`） |
| `GET` | `/api/projects/{projectId}/repository/commits` | コミット一覧ページング取得 |
