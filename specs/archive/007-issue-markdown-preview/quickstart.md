# Quickstart Validation Guide: チケット説明欄・コメント欄のマークダウン対応とプレビュー機能

**Feature**: `007-issue-markdown-preview`  
**Date**: 2026-12-04

## 1. 前提条件

- Java 21、Maven、および Docker Desktop（実機確認時）が利用可能であること
- 設計詳細の参照先:
  - 仕様書: [spec.md](spec.md)
  - データ・サニタイズ規則: [data-model.md](data-model.md)
  - エンドポイント・UI 契約: [contracts/markdown-preview-api.md](contracts/markdown-preview-api.md)

## 2. 自動テスト・品質ゲート検証コマンド

実装完了後、`frontend` モジュールで以下を実行し、テスト・Checkstyle・Spotless がすべてパスすることを確認する。

```powershell
mvn -f frontend/pom.xml test checkstyle:check spotless:check
```

期待結果:

- `MarkdownRendererTest`（GFM 全記法、許可 HTML タグ `<br>`/`<details>`/`<summary>`、XSS 除去、相対パス画像のみ許可、外部画像除去、リンク `target="_blank" rel="noopener noreferrer"`、単一改行維持）が全パス
- `MarkdownPreviewControllerTest`（認証済みプレビュー変換、空文字、未認証 401、CSRF 保護）が全パス
- `IssueMarkdownViewTest`（チケット詳細画面の説明・コメントのマークダウン描画、既存プレーンテキスト互換、作成・編集画面のプレビュー UI 出力）が全パス
- Checkstyle 違反 0 件、Spotless フォーマット違反 0 件

## 3. エンドツーエンド手動検証シナリオ

Docker Compose 環境で動作確認する場合:

```powershell
docker compose up -d --build
```

ブラウザで `http://localhost:8081` にログインし、以下を確認する:

1. **説明欄プレビュー & 保存後表示（US1, US2）**:
   - チケット新規作成画面（`/issues/new`）で、見出し・太字・取り消し線・箇条書き・タスクリスト・コードブロック・引用・表・リンク・`<details><summary>` 折りたたみを含む説明を入力する。
   - 「プレビュー」タブへ切り替え、1 秒以内に書式化された結果が表示されることを確認する。
   - 「編集」タブへ戻し、入力内容が保持されていることを確認する。
   - テンプレート選択で説明欄にマークダウン文面を適用し、「プレビュー」タブで反映結果を確認する。
   - プレビュー表示のまま保存し、詳細画面でプレビューと同一の書式で表示されること、再編集時にマークダウン原文が復元されることを確認する。
2. **コメント欄プレビュー & 投稿後表示（US3, US4）**:
   - チケット詳細画面のコメント投稿欄で空のまま「プレビュー」を押し、「プレビューする内容がありません。」と表示されることを確認する。
   - マークダウン本文を入力して「プレビュー」で確認後、プレビュー表示のまま「投稿する」を実行し、履歴・コメント一覧に書式化されて表示されることを確認する。
3. **セキュリティ & リンク・画像制限（US5）**:
   - `<script>alert(1)</script>`、`<img src=x onerror=alert(1)>`、`[危険](javascript:alert(1))`、`![外部](https://example.com/a.png)` を入力し、プレビュー・詳細表示のいずれでもスクリプトが実行されず、外部画像が埋め込まれないことを確認する。
   - 通常のリンクをクリックした際に新しいタブで開くことを確認する。
