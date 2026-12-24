# SCR-28: ニュース（お知らせ）画面

## 1. 画面概要

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | SCR-28 |
| 画面名 | ニュース（お知らせ）一覧・詳細・作成／編集 |
| URL | `GET /news`, `GET /projects/{projectId}/news`, `GET /news/new`, `GET /projects/{projectId}/news/new`, `GET /news/{id}`, `GET /news/{id}/edit` |
| テンプレート | `templates/news/list.html`, `templates/news/detail.html`, `templates/news/form.html` |
| 認証・権限 | ログイン必須。閲覧・コメント投稿はプロジェクト閲覧権限（システム全体のお知らせは全ログインユーザー）、作成・編集は `ISSUE_EDIT`（システム全体はシステム管理者）、削除・他者コメント削除は `ISSUE_DELETE` または `PROJECT_MANAGE`（システム全体はシステム管理者） |

## 2. 主な機能・項目

- **一覧画面（`news/list.html`）**:
  - 対象スコープ（すべて／システム全体のみ／プロジェクトのみ）、プロジェクト、キーワード（タイトル・要約・本文）による絞り込み検索と検索条件のセッション保持（`SearchFilterSessionStore.SCREEN_NEWS`, `project-news:{projectId}`）。
  - ピン留め優先・投稿日時降順で 20 件ページング表示。ピン留めバッジ、「全体」またはプロジェクト名バッジ、要約、投稿者、投稿日時、コメント件数を表示。
  - 作成権限がないユーザーには「新規投稿」ボタンを非表示。
- **詳細画面（`news/detail.html`）**:
  - サニタイズ済み Markdown 本文描画、編集／削除ボタン（権限に応じて表示・削除時確認ダイアログ）。
  - コメント一覧（Markdown 描画・編集済みバッジ・投稿者本人または管理者によるインライン編集・確認ダイアログ付き削除）およびコメント投稿フォーム。
- **作成・編集画面（`news/form.html`）**:
  - 投稿先選択（管理者は「システム全体のお知らせ」選択可、プロジェクト固定時は読み取り専用、編集時は所属変更不可）、タイトル（必須・200 文字）、要約（任意・500 文字）、本文（Markdown 編集／`/markdown/preview` プレビュー切替）、ピン留めチェックボックス。

## 3. 連携 API

- `GET /api/news`, `GET /api/news/permissions`, `GET /api/news/{id}`, `POST /api/news`, `PUT /api/news/{id}`, `DELETE /api/news/{id}`
- `POST /api/news/{id}/comments`, `PUT /api/news/{id}/comments/{commentId}`, `DELETE /api/news/{id}/comments/{commentId}`
- `POST /markdown/preview`
