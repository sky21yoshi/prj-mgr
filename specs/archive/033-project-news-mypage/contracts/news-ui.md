# Frontend UI Contract: ニュース（お知らせ）＋マイページ連携

**Feature**: `033-project-news-mypage`

## 1. 画面ルート一覧

| URL | HTTP | 画面 / 処理概要 | 備考 |
| :--- | :--- | :--- | :--- |
| `/` | GET | マイページ（トップページ） | 上部サマリー直下に「最新のお知らせ」セクション追加（最大 5 件、0 件時は空状態表示、「すべて見る」リンク付き） |
| `/news` | GET | ニュース横断一覧画面 | スコープ（すべて／システム全体／プロジェクト別）・プロジェクト・キーワード検索、ページング（20 件）、検索条件保持（`SearchFilterSessionStore.SCREEN_NEWS`） |
| `/projects/{projectId}/news` | GET | プロジェクトニュース一覧画面 | 対象プロジェクトのニュース一覧、キーワード検索、ページング、検索条件保持（`project-news:{projectId}`） |
| `/news/new` | GET | ニュース新規作成画面（横断） | システム管理者は「システム全体」または作成可能プロジェクトを選択可。一般ユーザーは作成可能プロジェクトから選択 |
| `/projects/{projectId}/news/new` | GET | ニュース新規作成画面（プロジェクト固定） | 対象プロジェクトを初期選択した状態で表示 |
| `/news` | POST | ニュース新規作成実行 | 成功時 `/news/{id}` へリダイレクト |
| `/news/{id}` | GET | ニュース詳細画面 | マークダウンサニタイズ描画、編集／削除ボタン（権限に応じて表示）、コメント一覧（編集・削除対応）、コメント投稿フォーム |
| `/news/{id}/edit` | GET | ニュース編集画面 | マークダウン編集／プレビュー切替、ピン留めチェックボックス |
| `/news/{id}` | POST | ニュース更新実行 | 成功時 `/news/{id}` へリダイレクト |
| `/news/{id}/delete` | POST | ニュース削除実行 | 確認ダイアログ後削除、プロジェクトニュースは `/projects/{projectId}/news`（全体は `/news`）へリダイレクト |
| `/news/{id}/comments` | POST | コメント投稿実行 | 成功時 `/news/{id}#comments` へリダイレクト |
| `/news/{id}/comments/{commentId}/edit` | POST | コメント編集実行 | 成功時 `/news/{id}#comment-{commentId}` へリダイレクト |
| `/news/{id}/comments/{commentId}/delete` | POST | コメント削除実行 | 確認ダイアログ後削除、`/news/{id}#comments` へリダイレクト |

## 2. ナビゲーション導線

- **共通ヘッダー**（`templates/fragments/layout.html`）: 「お知らせ」リンク（`/news`）を追加（ログイン中ユーザー向け）。
- **プロジェクト詳細画面**（`templates/projects/detail.html`）: 「お知らせ」リンク（`/projects/{projectId}/news`）を追加。
- **マイページ**（`templates/index.html`）: 上部サマリーカード直下に「最新のお知らせ」カードを配置し、各タイトルから `/news/{id}`、「すべて見る」から `/news` へ遷移。
- **活動タイムライン**（`templates/activities/list.html` およびマイページ最近の活動）: `NEWS_CREATED` イベント種別のフィルタ選択肢および `/news/{sourceId}` へのリンク・バッジ表示を追加。

## 3. 権限に基づく UI 表示制御

- **閲覧専用ユーザー**: 「新規投稿」「編集」「削除」ボタンを非表示にし、コメント投稿および自分のコメント編集・削除のみ表示。
- **編集権限ユーザー（`ISSUE_EDIT`）**: 対象プロジェクトの「新規投稿」「編集」を表示。削除権限がなければニュース削除・他者コメント削除は非表示。
- **削除・管理権限ユーザー（`ISSUE_DELETE` / `PROJECT_MANAGE` / システム管理者）**: ニュース削除・他者コメント削除も表示。
- **システム管理者のみ**: 新規作成画面の投稿先選択肢に「システム全体のお知らせ」を表示し、システム全体のお知らせの編集・削除ボタンを表示。
