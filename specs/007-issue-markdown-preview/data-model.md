# Data Model: チケット説明欄・コメント欄のマークダウン対応とプレビュー機能

**Feature**: `007-issue-markdown-preview`  
**Date**: 2026-12-04

## 1. データベーススキーマへの影響

- **変更なし**: PostgreSQL テーブル定義（`DDL/01_create_tables.sql`）および `backend` エンティティ（`issues.description`, `journals.notes`）のスキーマ・カラム型は一切変更しない。
- チケット説明文およびコメント本文は、従来どおりマークダウン原文テキストとして永続化される（FR-003, FR-010）。

## 2. フロントエンド内部モデル・DTO

### 2.1 `MarkdownPreviewRequest`（プレビュー要求 DTO）

`frontend` 内の `POST /markdown/preview` で受け取る JSON ペイロード。

| フィールド | 型 | 必須 | 説明・バリデーション規則 |
| --- | --- | --- | --- |
| `text` | `String` | 任意（`null` 許容） | プレビュー対象のマークダウン原文。`null` または空白のみの場合は空 HTML を返す。 |

### 2.2 `MarkdownPreviewResponse`（プレビュー応答 DTO）

`frontend` 内の `POST /markdown/preview` が返却する JSON ペイロード。

| フィールド | 型 | 必須 | 説明 |
| --- | --- | --- | --- |
| `html` | `String` | 必須 | `MarkdownRenderer` によって変換・サニタイズされた安全な HTML 文字列（空入力時は `""`）。 |

### 2.3 チケット詳細画面テンプレートモデル（`IssueController.detail` 追加属性）

既存の `issue` / `journals` モデル属性は変更せず、表示用のサニタイズ済み HTML 属性をフロントエンドのテンプレートモデルに追加する。

| モデル属性名 | 型 | 説明 |
| --- | --- | --- |
| `renderedDescription` | `String` | `issue.description()` を `MarkdownRenderer.render(...)` で変換した安全な HTML（説明が空の場合は空文字 `""`）。 |
| `renderedJournalNotes` | `Map<Long, String>` | 各 `JournalResponse.id()` をキーとし、`journal.notes()` を `MarkdownRenderer.render(...)` で変換した安全な HTML を値とするマップ（コメント本文がある履歴のみ変換）。 |

## 3. レンダリング・サニタイズ規則（`MarkdownRenderer`）

| 対象 | 変換・検証ルール | 根拠要件 |
| --- | --- | --- |
| 空文字 / `null` / 空白のみ | 空文字 `""` を返却 | FR-008 |
| 単一改行（ソフトブレーク） | `<br />` へ変換し既存プレーンテキストの改行を維持 | FR-002, FR-010 |
| GFM 拡張記法 | 見出し・強調・取り消し線・リスト・タスクリスト・コード・引用・表・水平線・リンクを HTML 変換 | FR-002 |
| 許可 HTML タグ（生 HTML） | `Safelist.none()` 起点で次の許可タグのみ有効化: `h1`〜`h6`, `p`, `br`, `hr`, `strong`, `b`, `em`, `i`, `del`, `s`, `code`, `pre`, `blockquote`, `ul`, `ol`, `li`, `table`, `thead`, `tbody`, `tr`, `th`, `td`, `a`, `img`, `input`（チェックボックス限定）, `details`（`open` 属性可）, `summary`。これら以外の危険な要素（`<script>`, `<iframe>`, `<style>` 等）およびイベントハンドラ属性・`style` 属性は除去 | FR-009 |
| タスクリスト `<input>` | `type="checkbox"` のみ許可し、`disabled` を強制付与 | FR-002, Assumptions |
| リンク `<a href>` | `http://`, `https://`, `mailto:`, または安全な相対パスのみ許可。不正スキーム（`javascript:`, `data:` 等）は `href` を除去。有効リンクには `target="_blank"` と `rel="noopener noreferrer"` を強制付与 | FR-009, FR-014 |
| 画像 `<img src>` | 同一サイト内相対パス（スキーム無し・`//` 開始不可）のみ許可し `loading="lazy"` を付与。外部 URL（`http://`, `https://`, `//...`）および危険スキームの `<img>` は除去 | FR-013 |
