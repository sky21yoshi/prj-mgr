# Quickstart Validation Guide: チケットテンプレート説明欄プレースホルダー変数の複数行入力対応

**Feature**: `011-template-var-textarea` | **Date**: 2026-12-11

## 1. 自動テストおよび品質ゲート検証コマンド

```powershell
mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check
```

**期待結果**:

- `IssueTemplateUxControllerTest`（または新規テスト）において、`issues/bulk-form.html` および `issues/form.html` が説明専用変数の `<textarea>` 生成ロジック・`[name="varValue"]` / `[data-var-name]` セレクタを含むこと、および改行を含む `varValue` を送信した際に `BulkIssueCreateRequest.variables` へ改行付きで渡されることがすべて PASS。
- Checkstyle 0 違反、Spotless clean。

## 2. 手動確認シナリオ

1. 題名に `{{機能名}}`、説明に `{{機能名}}` と `{{詳細手順}}` を含むチケットテンプレートを作成する。
2. **テンプレート一括起票（`/issues/bulk-new`）**:
   - 当該テンプレートを選択し、`{{機能名}}` が単一行 input、`{{詳細手順}}` が複数行 textarea（全幅・リサイズ可）で表示されることを確認する。
   - `{{詳細手順}}` に Enter キーで 3 行の箇条書きを入力し、明細プレビューの説明欄に改行付きでリアルタイム展開されること、および一括登録後に各チケットの説明へ改行が保持されて保存されることを確認する。
3. **通常の新規チケット起票（`/issues/new`）**:
   - 「テンプレートから入力」で当該テンプレートを選択し、`{{詳細手順}}` が複数行 textarea で表示されることを確認する。
   - 改行を含むマークダウンを入力し、説明欄および「プレビュー」タブへ即時反映されること、およびそのまま起票できることを確認する。
