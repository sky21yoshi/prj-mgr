# Research: チケット説明欄・コメント欄のマークダウン対応とプレビュー機能

**Date**: 2026-12-04  
**Feature**: `007-issue-markdown-preview`

## 1. マークダウン変換・サニタイズの実行場所（単一真実源の設計）

- **Decision**: `frontend`（Spring Boot + Thymeleaf）サーバー側に共通サービス `MarkdownRenderer` を 1 箇所だけ実装し、詳細画面の SSR 表示と入力画面のプレビューエンドポイント（`POST /markdown/preview`）の双方から同一処理を呼び出す。
- **Rationale**:
  - 仕様要件 **FR-006**（「プレビュー表示は保存・投稿後の詳細画面表示と同一の変換・無害化規則を適用すること」）を構造的に 100% 保証できる。
  - `frontend` は npm/Node.js ビルドを持たない純粋な Maven + Spring Boot 構成であり、外部 CDN の JS ライブラリに依存しないため、オフライン・閉域 Docker 環境でも安定稼働する。
  - サニタイズ処理・画像制限・リンク属性付与を JUnit で網羅的に自動テストでき、憲法 III（テスト・品質ゲート）に適合する。
  - `backend` および PostgreSQL スキーマへの変更が一切不要（原文テキストをそのまま保存・取得する既存 REST API を維持）となり、憲法 IV・V の最小変更原則に合致する。
- **Alternatives considered**:
  - **クライアント側 JS（marked.js + DOMPurify）による変換**: 詳細画面も JS で後変換するか、サーバー側と二重実装する必要があり、FR-006 の一貫性維持コスト・CDN 依存・オフライン制約・FOUC（一瞬原文が見える現象）が課題となるため不採用。
  - **`backend` 側で HTML 変換して API 返却する方式**: REST API がプレゼンテーション層の HTML に依存してしまい、API の汎用性や責務分離（憲法 I）を損なうため不採用。

## 2. マークダウンパーサーライブラリの選定

- **Decision**: `org.commonmark:commonmark` (`0.24.0`) および以下の公式拡張モジュールを採用する。
  - `org.commonmark:commonmark-ext-gfm-tables`（表）
  - `org.commonmark:commonmark-ext-gfm-strikethrough`（取り消し線）
  - `org.commonmark:commonmark-ext-task-list-items`（タスクリスト）
  - `org.commonmark:commonmark-ext-autolink`（URL 自動リンク）
- **Rationale**:
  - CommonMark 準拠で軽量・高速・依存関係が少なく、Java 21 + Spring Boot 3.5 環境と高い親和性を持つ。
  - `HtmlRenderer.builder().softbreak("<br />\n")` の設定により、日本語文章や既存プレーンテキストの単一改行を自然に折り返して表示できる（FR-010）。
  - GFM 相当の主要記法（FR-002）を公式拡張の組み合わせで過不足なくサポートできる。
- **Alternatives considered**:
  - **flexmark-java**: 高機能だがモジュール数が多く設定・依存が肥大化しやすい。本機能の要件には `commonmark-java` の方がシンプルで保守性が高い。
  - **独自正規表現パーサー**: ネストしたリスト・コードブロック・エスケープ処理のエッジケースでバグや XSS の温床になりやすいため不採用。

## 3. HTML サニタイザーおよび許可リスト・画像・リンク制御方式

- **Decision**: `org.jsoup:jsoup` (`1.18.3`) を採用し、`Safelist.none()` を起点とした厳格な許可リスト（Allowlist）方式でサニタイズしたうえで、パース済み DOM に対して以下の後処理を適用する。
  1. **許可 HTML タグ（FR-002, FR-009）**:
     - マークダウン出力要素: `h1`〜`h6`, `p`, `br`, `hr`, `strong`, `b`, `em`, `i`, `del`, `s`, `code`, `pre`, `blockquote`, `ul`, `ol`, `li`, `table`, `thead`, `tbody`, `tr`, `th`, `td`, `a`, `img`, `input`（タスクリスト用チェックボックスのみ）
     - 許可する安全な生 HTML タグ: `br`, `details`, `summary`（`details` の `open` 属性は許可）
     - 危険なタグ（`script`, `iframe`, `object`, `embed`, `style`, `form` 等）およびイベントハンドラ属性（`onclick`, `onerror` 等）・`style` 属性はすべて自動除去。
  2. **タスクリストの閲覧専用化**:
     - `input` は `type="checkbox"` のみ許可し、`disabled` 属性を強制付与する（それ以外の `input` は除去）。
  3. **リンクの安全性検証と新規タブ強制（FR-009, FR-014）**:
     - `a[href]` は `http://`, `https://`, `mailto:`, または安全な相対パス（`/`, `#`, `./`, `../` 等で始まり、プロトコル相対 URL `//` や `javascript:` / `data:` / `vbscript:` 等の危険スキームでないもの）のみ許可。不正な `href` は属性を削除して無効化。
     - 有効な `a[href]` すべてに `target="_blank"` および `rel="noopener noreferrer"` を強制付与する。
  4. **画像の同一サイト相対パス制限（FR-013）**:
     - `img[src]` は同一サイト内の相対パス（例: `/images/foo.png`, `images/foo.png`, `./foo.png` — スキームを含まず、かつ `//` で始まらないパス）のみ許可し、外部ドメイン URL（`http://`, `https://`, `//...`）や危険スキーム（`data:`, `javascript:` 等）を指定した `<img>` 要素は除去する。
     - 許可された `<img>` には `loading="lazy"` を付与し、CSS 側で `max-width: 100%; height: auto;` を適用して表示幅を制限する。
- **Rationale**:
  - `Safelist` によるベース防御と DOM 操作による細粒度検証（相対パス画像制限、タスクリスト強制 `disabled`、全リンクへの `target="_blank" rel="noopener noreferrer"` 付与）を 1 ライブラリで簡潔・安全に完結できる。
  - `org.jsoup` は長年実績があり Java 21 でも問題なく動作し、追加依存がない。
- **Alternatives considered**:
  - **OWASP Java HTML Sanitizer**: 強力なサニタイザーだが、相対パス限定の画像フィルタリングや `input[type=checkbox]` の条件付き許可など細かな DOM 変換には Jsoup の方が記述が明快でテストしやすい。

## 4. プレビュー API のセキュリティとフロントエンド UI 設計

- **Decision**:
  - `frontend` に `MarkdownPreviewController`（`POST /markdown/preview`）を追加する。
  - 既存の `SessionAuthHelper` でログインセッションを検証し、未ログイン時は `401 Unauthorized` を返す。
  - 既存の `FrontendSecurityConfig` による Spring Security CSRF 保護を活かすため、`fragments/layout.html` に `_csrf` トークンおよびヘッダ名の `<meta>` タグを出力し、共通スクリプト `/js/markdown-preview.js` からリクエストヘッダに付与して送信する。
  - UI は「編集 / プレビュー」タブ切替方式とし、プレビュー表示時は `<textarea>` を非表示（`hidden` / `display: none`）にするのみで `disabled` にしないことで、プレビュー表示中のフォーム送信でも原文が欠落しないようにする（FR-007）。
  - 説明欄・コメント欄ともに共通の HTML 属性（`data-markdown-editor`）でマークアップし、`/js/markdown-preview.js` が全エディタを一括初期化する。`issues/form.html` のテンプレート適用処理後も最新の `textarea.value` をそのままプレビューへ反映する（FR-011）。
- **Rationale**:
  - 既存の認証・CSRF 保護機構（`SessionAuthHelper`, `FrontendSecurityConfig`）をそのまま再利用でき、セキュリティ方針（憲法 V）と完全に整合する。
  - 説明欄とコメント欄で JS・CSS・HTML パターンを共通化でき、保守性が高い。
- **Alternatives considered**:
  - **プレビューエンドポイントの CSRF 例外設定**: 認証済み POST エンドポイントを安易に CSRF 除外すべきではないため不採用。`<meta>` タグ経由の標準 CSRF ヘッダ送信を採用する。
