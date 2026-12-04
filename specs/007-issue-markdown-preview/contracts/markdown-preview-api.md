# Interface Contract: マークダウンプレビューエンドポイント & UI 契約

**Feature**: `007-issue-markdown-preview`  
**Date**: 2026-12-04

## 1. バックエンド REST API への影響

- `backend`（ポート 8080）の REST API エンドポイントおよびリクエスト／レスポンス仕様に変更はない。
- チケットの作成・更新（`POST /api/issues`, `PUT /api/issues/{id}`）およびコメント投稿（`POST /api/issues/{id}/journals`）は、従来どおりマークダウン原文テキストを `description` / `notes` として送受信する。

## 2. フロントエンド プレビューエンドポイント契約

`frontend`（ポート 8081）がブラウザ上のプレビュー切替向けに提供する内部エンドポイント。

### `POST /markdown/preview`

- **認証**: ログインセッション必須（`SessionAuthHelper` で確認。未ログイン時は `401 Unauthorized`）
- **CSRF 保護**: 必須（`FrontendSecurityConfig` により有効。`fragments/layout.html` の `<meta name="_csrf">` / `<meta name="_csrf_header">` からトークンを取得してリクエストヘッダに付与）
- **Content-Type**: `application/json; charset=UTF-8`

#### Request Body

```json
{
  "text": "## 見出し\n- **太字**と`コード`\n- [リンク](https://example.com)"
}
```

#### Response (`200 OK`)

- **Content-Type**: `application/json; charset=UTF-8`

```json
{
  "html": "<h2>見出し</h2>\n<ul>\n<li><strong>太字</strong>と<code>コード</code></li>\n<li><a href=\"https://example.com\" target=\"_blank\" rel=\"noopener noreferrer\">リンク</a></li>\n</ul>"
}
```

#### Response (`200 OK` — 空または空白のみ)

```json
{
  "html": ""
}
```

#### Error Responses

| HTTP ステータス | 発生条件 | レスポンス |
| --- | --- | --- |
| `401 Unauthorized` | セッション未認証（ログイン切れ含む） | `{"error": "認証が必要です。再度ログインしてください。"}` |
| `403 Forbidden` | CSRF トークン欠落または不一致 | Spring Security 標準の 403 応答 |

## 3. フロントエンド画面 UI 契約

### 3.1 共通マークダウンエディタ構造（説明欄・コメント欄）

- 対象画面:
  1. チケット新規作成・編集画面（`issues/form.html`）の説明欄（`textarea#description`）
  2. チケット詳細画面（`issues/detail.html`）のコメント投稿欄（`textarea#j-notes`）
- 要素構成:
  - エディタコンテナ: `data-markdown-editor`
  - タブ切替ボタン: `data-md-tab="write"`（編集、初期アクティブ） / `data-md-tab="preview"`（プレビュー）
  - 入力欄: `textarea[data-md-input]`（プレビュー表示中は非表示にするが `disabled` にはしないため、フォーム送信時に値が欠落しない）
  - プレビュー領域: `div[data-md-preview]`（`.markdown-body` クラスを適用し、詳細画面と同一のスタイルで表示）
- 状態遷移:
  - **編集 → プレビュー**: 入力テキストが空または空白のみの場合は通信せず「プレビューする内容がありません。」を表示。それ以外は `POST /markdown/preview` の結果 HTML を表示。通信エラー時はエラー案内を表示。
  - **プレビュー → 編集**: プレビュー領域を非表示にし、`textarea` を再表示して入力内容をそのまま保持。
  - **テンプレート適用連携（`issues/form.html`）**: テンプレート選択で説明欄の値が書き換わった際、現在プレビュー表示中であれば最新テキストで再プレビューし、編集表示中であれば次回プレビュー切替時に最新テキストを描画する。

### 3.2 チケット詳細画面の表示契約（`issues/detail.html`）

- 説明欄: `renderedDescription` が空でない場合は `.markdown-body` 内で `th:utext="${renderedDescription}"` として描画。空の場合は従来どおり「説明はありません。」を表示。
- コメント欄: 各履歴 `j` について `renderedJournalNotes[j.id]` が空でない場合は `.markdown-body` 内で `th:utext="${renderedJournalNotes[j.id]}"` として描画。変更差分リスト（`j.details`）の表示は従来どおり維持。
