# Interface Contracts: Wiki（ドキュメント・議事録管理）の実装 (`031-project-wiki`)

**Date**: 2026-12-24

## 1. Backend REST API Contracts (`/api/projects/{projectId}/wiki`)

すべてのエンドポイントは Bearer JWT 認証必須（未認証時 `401 Unauthorized`）。

| HTTP | パス | 必要権限 | 概要 / 応答 |
| :---: | :--- | :--- | :--- |
| `GET` | `/api/projects/{projectId}/wiki` | プロジェクト閲覧 | 階層ツリー順のページ一覧取得（`?q=` タイトル／本文検索対応）。`200 OK` + `WikiPageListItemResponse[]` |
| `POST` | `/api/projects/{projectId}/wiki` | `ISSUE_EDIT` | 新規 Wiki ページ作成（第 1 版自動記録）。`201 Created` + `WikiPageResponse` |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}` | プロジェクト閲覧 | ページ詳細・パンくず・子ページ・`canEdit`/`canDelete` 取得。`200 OK` + `WikiPageResponse` |
| `PUT` | `/api/projects/{projectId}/wiki/{pageId}` | `ISSUE_EDIT` | ページ更新（`expectedVersion` 楽観ロック、変更なし時 `unchanged=true`）。`200 OK` + `WikiPageResponse` |
| `DELETE` | `/api/projects/{projectId}/wiki/{pageId}` | `ISSUE_DELETE` または `PROJECT_MANAGE` | ページ削除（子ページの親設定を自動解除）。`204 No Content` |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}/revisions` | プロジェクト閲覧 | 版履歴一覧取得（版番号降順）。`200 OK` + `WikiRevisionResponse[]` |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}/revisions/{version}` | プロジェクト閲覧 | 指定過去版の詳細取得。`200 OK` + `WikiRevisionResponse` |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}/diff` | プロジェクト閲覧 | 2 版間の行単位差分取得（`?fromVersion=1&toVersion=3`）。`200 OK` + `WikiDiffResponse` |
| `POST` | `/api/projects/{projectId}/wiki/{pageId}/revisions/{version}/restore` | `ISSUE_EDIT` | 指定過去版の内容で新版を作成して復元。`200 OK` + `WikiPageResponse` |
| `GET` | `/api/projects/{projectId}/wiki/{pageId}/export` | プロジェクト閲覧 | マークダウンファイル（`.md`）ダウンロード。`200 OK` (`text/markdown; charset=UTF-8`) |

### エラーコード契約

- `400 Bad Request`: タイトル空／200 文字超過、循環参照、不正な比較版番号、`expectedVersion` 欠落
- `401 Unauthorized`: 未認証
- `403 Forbidden`: 閲覧・編集・削除権限不足（非公開プロジェクト外ユーザー含む）
- `404 Not Found`: プロジェクト・ページ・リビジョン不存在、または別プロジェクト所属ページ指定
- `409 Conflict`: 同一プロジェクト内タイトル重複、または同時編集による `expectedVersion` 不一致

### 活動タイムライン API 拡張 (`GET /api/activities`)

- `types` クエリパラメータおよびレスポンス `ActivityItem.eventType` に `WIKI_UPDATED`（`eventTypeLabel: "Wiki更新"`）を追加。

---

## 2. Frontend Web Contracts (`/projects/{projectId}/wiki`)

すべての画面はセッション認証必須、POST 操作は CSRF トークン必須。

| HTTP | パス | テンプレート / リダイレクト | 概要 |
| :---: | :--- | :--- | :--- |
| `GET` | `/projects/{projectId}/wiki` | `wiki/list.html` | 階層ツリー・検索付き Wiki ページ一覧（トップ画面） |
| `GET` | `/projects/{projectId}/wiki/new` | `wiki/form.html` | 新規作成フォーム（`?title=` / `?parentId=` プリフィル対応） |
| `POST` | `/projects/{projectId}/wiki` | `redirect:/projects/{projectId}/wiki/{newId}` | ページ新規作成 |
| `GET` | `/projects/{projectId}/wiki/{pageId}` | `wiki/detail.html` | ページ詳細（パンくず・マークダウン描画・`[[リンク]]`・子ページ一覧） |
| `GET` | `/projects/{projectId}/wiki/{pageId}/edit` | `wiki/form.html` | ページ編集フォーム（`expectedVersion`・変更コメント・プレビュー） |
| `POST` | `/projects/{projectId}/wiki/{pageId}/edit` | `redirect:/projects/{projectId}/wiki/{pageId}` | ページ更新（変更なし時は「変更はありませんでした。」、競合時はエラーフラッシュ） |
| `POST` | `/projects/{projectId}/wiki/{pageId}/delete` | `redirect:/projects/{projectId}/wiki` | 確認ダイアログ後のページ削除 |
| `GET` | `/projects/{projectId}/wiki/{pageId}/revisions` | `wiki/revisions.html` | 版履歴一覧＋2 版差分比較フォーム |
| `GET` | `/projects/{projectId}/wiki/{pageId}/revisions/{version}` | `wiki/revisions.html`（または専用詳細） | 過去版閲覧（サニタイズ済み描画＋復元ボタン） |
| `GET` | `/projects/{projectId}/wiki/{pageId}/diff` | `wiki/diff.html` | 2 版間の行単位差分比較画面 |
| `POST` | `/projects/{projectId}/wiki/{pageId}/revisions/{version}/restore` | `redirect:/projects/{projectId}/wiki/{pageId}` | 過去版復元実行 |
| `GET` | `/projects/{projectId}/wiki/{pageId}/export` | ファイル応答（`.md`） | 単一ページマークダウンダウンロード |
