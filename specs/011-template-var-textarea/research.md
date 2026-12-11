# Research: チケットテンプレート説明欄プレースホルダー変数の複数行入力対応

**Feature**: `011-template-var-textarea` | **Date**: 2026-12-11

## 1. 変更範囲とバックエンド／DB 影響確認

- **Decision**: 変更は `frontend` の 2 テンプレート（`issues/bulk-form.html`, `issues/form.html`）およびフロントエンドテスト・設計書同期に限定する。`backend` および DB スキーマの変更は不要。
- **Rationale**:
  - 既存の `IssueController.extractVariables`（frontend）は `request.getParameterValues("varValue")` でそのまま文字列配列を受信しており、`<textarea name="varValue">` の改行を含む値も追加変更なしで正しくバックエンドへ送信される。
  - バックエンドの `IssueTemplateService.replaceVariables` は `Map<String, String>` の値をそのまま `description` へ置換・永続化するため、改行（`\n` / `\r\n`）を含む複数行テキストも欠落せずに保存される。
  - 通常の新規起票画面（`form.html`）はクライアント側 JS で `#description` テキストエリアへ展開し `md:refresh` イベントを発火してマークダウンプレビューへ連動しているため、変数入力を `<textarea>` に変えても既存の送信・プレビュー機構をそのまま再利用できる。

## 2. 変数の「説明のみ」判定ロジック

- **Decision**: 変数抽出関数（`extractVariables(items)` および `extractSingleVars(subject, description)`）において、各変数名に対して「題名に出現したか（`inSubject`）」と「説明に出現したか（`inDescription`）」を走査し、`!inSubject && inDescription` の変数を `multiline = true`（`<textarea>`）、それ以外（題名のみ、または題名・説明の両方に出現）を `multiline = false`（`<input type="text">`）と判定する。
- **Rationale**:
  - 複数明細を持つテンプレート一括起票では、明細 1 の説明と明細 2 の題名の両方に同一変数 `{{X}}` が出現するケースもあり得る。全明細を走査してから判定することで、いずれかの明細の題名に使われている変数への改行混入を確実に防止できる（FR-003）。

## 3. DOM セレクタ更新とレイアウト配慮

- **Decision**:
  - `bulk-form.html` の `getCurrentVariableMap()` セレクタを `#template-variables-inputs input[name="varValue"]` から `#template-variables-inputs [name="varValue"]` へ更新する。
  - `form.html` の `getSingleVarMap()` セレクタを `#singleTemplateVarsInputs input[data-var-name]` から `#singleTemplateVarsInputs [data-var-name]` へ更新する。
  - `<textarea>` は `rows="3"`、`class="form-control"`、`style="resize:vertical;"` を付与し、2 カラムグリッド内で `gridColumn = '1 / -1'`（全幅表示）とすることで複数行テキストの視認性と編集性を確保する（FR-005）。
- **Alternatives considered**:
  - 2 カラムのまま狭い幅に `<textarea>` を配置する案：複数行のコードブロックや箇条書きが折り返されて読みにくくなるため、説明用 `<textarea>` のみ全幅（`1 / -1`）とする方が実用性が高い。
