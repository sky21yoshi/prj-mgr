# Data Model: チケットテンプレート説明欄プレースホルダー変数の複数行入力対応

**Feature**: `011-template-var-textarea` | **Date**: 2026-12-11

## 1. データベース・Backend DTO への影響

- データベーススキーマ変更: **なし**
- Backend REST API / DTO 変更: **なし**（既存の `BulkIssueCreateRequest.variables: Map<String, String>` および `IssueRequest.description: String` は複数行テキストをそのままサポート済み）

## 2. クライアント側 UI 変数モデル（JavaScript）

両画面（`issues/bulk-form.html`, `issues/form.html`）で抽出する変数記述子の構造：

| プロパティ | 型 | 説明 |
| :--- | :--- | :--- |
| `name` | `string` | プレースホルダー変数名（`{{変数名}}` の内側文字列、初出順を保持） |
| `multiline` | `boolean` | 説明欄のみに出現する場合は `true`（`<textarea>` 生成）、題名に 1 回以上出現する場合は `false`（`<input type="text">` 生成） |
