# UI Contract: テンプレート説明欄プレースホルダー変数入力 UI

**Feature**: `011-template-var-textarea` | **Date**: 2026-12-11

## 1. テンプレート一括起票画面（`GET /issues/bulk-new`, `issues/bulk-form.html`）

- 変数抽出対象: 選択テンプレートの全明細の `item.subject` および `item.description`。
- 生成要素:
  - `multiline === true`（説明のみ出現）:
    - `<textarea name="varValue" rows="3" class="form-control" style="resize:vertical;" placeholder="<name> を入力（複数行可）"></textarea>`
    - 親ラッパー `.form-group` は `grid-column: 1 / -1` で全幅表示。
  - `multiline === false`（題名に出現）:
    - `<input type="text" name="varValue" class="form-control" placeholder="<name> を入力">`
- 値取得セレクタ: `#template-variables-inputs [name="varValue"]`
- プレビュー連動: `input` イベントで `refreshPreviewExpansion()` を発火し、明細説明プレビュー（`white-space: pre-wrap`）へ改行付きでリアルタイム反映。

## 2. 通常の新規チケット起票画面（`GET /issues/new`, `issues/form.html`）

- 変数抽出対象: 選択テンプレートの先頭（1 件目）明細の `firstItem.subject` および `firstItem.description`。
- 生成要素:
  - `multiline === true`（説明のみ出現）:
    - `<textarea rows="3" class="form-control" data-var-name="<name>" style="resize:vertical;" placeholder="<name> を入力（複数行可）"></textarea>`
    - 親ラッパー `.form-group` は `grid-column: 1 / -1` で全幅表示。
  - `multiline === false`（題名に出現）:
    - `<input type="text" class="form-control" data-var-name="<name>" placeholder="<name> を入力">`
- 値取得セレクタ: `#singleTemplateVarsInputs [data-var-name]`
- プレビュー連動: `input` イベントで `updateSingleTemplateFields(false)` を発火し、`#description` へ展開のうえ `md:refresh` カスタムイベントを発火してマークダウンプレビューへ即時反映。
