[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-26: プロジェクト Wiki 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-26` |
| 画面名 | プロジェクト Wiki（一覧・詳細・作成/編集・版履歴・差分比較） |
| URL・HTTP メソッド | 一覧: `GET /projects/{projectId}/wiki`<br>新規: `GET /projects/{projectId}/wiki/new`, `POST /projects/{projectId}/wiki`<br>詳細: `GET /projects/{projectId}/wiki/{pageId}`<br>編集: `GET/POST /projects/{projectId}/wiki/{pageId}/edit`<br>削除: `POST /projects/{projectId}/wiki/{pageId}/delete`<br>版履歴・過去版: `GET /projects/{projectId}/wiki/{pageId}/revisions`, `GET .../revisions/{version}`<br>差分: `GET /projects/{projectId}/wiki/{pageId}/diff`<br>復元: `POST /projects/{projectId}/wiki/{pageId}/revisions/{version}/restore`<br>出力: `GET /projects/{projectId}/wiki/{pageId}/export` |
| テンプレート | `templates/wiki/{list,detail,form,revisions,diff}.html` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.WikiController` |
| 権限要件 | ログイン必須。閲覧: プロジェクト閲覧権限、作成/編集/復元: `ISSUE_EDIT`、削除: `ISSUE_DELETE` または `PROJECT_MANAGE`（システム管理者は全操作可）。 |

## 2. 画面構成

1. **一覧 (`list.html`)**: プロジェクト名、新規作成ボタン、キーワード検索（`?q=`）、階層インデント付きページ一覧（タイトル・版・最終更新者・更新日時）。
2. **詳細 (`detail.html`)**: パンくず、版/作成者/更新者メタ情報、権限に応じた「編集」「削除」ボタン、「版履歴」「Markdown出力」、`WikiLinkPreprocessor`＋`MarkdownRenderer` による安全描画（`[[ページタイトル]]` リンク解決）、子ページ一覧・作成導線。
3. **作成/編集 (`form.html`)**: タイトル（必須・200文字）、親ページ選択（編集時は自身・子孫除外）、既存 `data-markdown-editor`（編集/プレビュー）、編集時のみ `expectedVersion` hidden と変更コメント（255文字）。
4. **版履歴/過去版 (`revisions.html`)**: 過去版選択時はプレビュー＋復元ボタン、2版差分比較フォーム、履歴一覧テーブル。
5. **差分比較 (`diff.html`)**: 旧行番号・新行番号・種別（`+`/`-`/空白）・行内容の色分け表示。

## 3. 連携 API

- `GET /api/projects/{projectId}/wiki/permissions`
- `GET/POST /api/projects/{projectId}/wiki`
- `GET/PUT/DELETE /api/projects/{projectId}/wiki/{pageId}`
- `GET /api/projects/{projectId}/wiki/{pageId}/revisions` / `.../revisions/{version}`
- `GET /api/projects/{projectId}/wiki/{pageId}/diff`
- `POST /api/projects/{projectId}/wiki/{pageId}/revisions/{version}/restore`
- `GET /api/projects/{projectId}/wiki/{pageId}/export`
