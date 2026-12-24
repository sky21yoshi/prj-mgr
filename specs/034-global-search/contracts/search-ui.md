# Frontend UI Contract: 横断検索

**Feature**: `034-global-search`

## 1. 画面ルート一覧

| URL | HTTP | 画面 / 処理概要 | 備考 |
| :--- | :--- | :--- | :--- |
| `/search` | GET | 横断検索画面 | `q`, `types`, `projectId`, `titleOnly`, `page`, `reset` を受付。`SearchFilterSessionStore.SCREEN_SEARCH` で条件を保存・復元・`?reset=1` でクリア |

## 2. 共通ヘッダー導線（`templates/fragments/layout.html`）

- ログイン中ユーザー向けに以下を配置：
  - ナビゲーションリンク「検索」（`GET /search`）
  - コンパクトなクイック検索フォーム（`<form th:action="@{/search}" method="get">` + `<input type="search" name="q" placeholder="横断検索...">`）：Enter で即座に `/search?q=...` へ遷移。

## 3. 検索画面構成（`templates/search/index.html`）

- **検索フォーム**:
  - キーワード入力欄（`name="q"`, `maxlength="200"`）
  - プロジェクト選択ドロップダウン（閲覧可能プロジェクト一覧＋「すべてのプロジェクト」）
  - 対象 6 種別チェックボックス（チケット／Wiki／チケットコメント／コミット／お知らせ／お知らせコメント）
  - 「タイトルのみ検索」チェックボックス（`name="titleOnly" value="true"`）
  - 「検索」ボタンおよび「クリア」（`/search?reset=1`）ボタン
- **結果サマリー・ファセット件数**:
  - 未検索時（`!result.executed`）: 「キーワードを入力して検索してください。」
  - 検索実行時: 全件数および 6 種別ごとのヒット件数バッジを表示
  - 200 件超過時（`result.truncated`）: 「最新 200 件のみ表示しています。キーワードや種別・プロジェクトで絞り込んでください。」の案内バナーを表示
- **検索結果リスト**:
  - 各行に種別バッジ・プロジェクト名（または「システム全体」）・ハイライト済みタイトルリンク・ハイライト済みスニペット・作成／更新者・日時を表示
  - 遷移先リンク:
    - `ISSUE`: `/issues/{id}`
    - `WIKI`: `/projects/{projectId}/wiki/{id}`
    - `COMMENT`: `/issues/{parentId}#journal-{id}`
    - `COMMIT`: `/projects/{projectId}/repository`
    - `NEWS`: `/news/{id}`
    - `NEWS_COMMENT`: `/news/{parentId}#comment-{id}`
  - ページング（1 ページ 20 件、条件維持で前後ページ移動）
