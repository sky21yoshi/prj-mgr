# Bug Assessment: プレビュー切替時にマークダウン入力欄が非表示にならずプレビューと同時表示される

- **Slug**: markdown-preview-shows-raw
- **Created**: 2026-12-07
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: medium

## Report (verbatim or summarized)

> プレビュー時に通常のMarkdown記法の下にプレビューが表示されており、プレビュー表示のみにする

## Symptom

チケット作成・編集画面の説明欄およびチケット詳細画面のコメント投稿欄で「プレビュー」タブへ切り替えた際、マークダウン原文を入力する `<textarea>` が非表示にならず、その直下にプレビュー領域が表示されてしまう。本来はプレビュータブ選択時に `<textarea>` を非表示とし、プレビュー表示のみを表示するべきである。

## Reproduction

1. チケット新規作成画面（`/issues/new`）、チケット編集画面（`/issues/{id}/edit`）、またはチケット詳細画面（`/issues/{id}`）のコメント投稿欄を開く。
2. マークダウン記法を含むテキストを入力する。
3. 「プレビュー」タブをクリックする。
4. マークダウン原文の `<textarea>` が消えず、その下に書式化されたプレビュー領域が並んで表示される。

## Suspected Code Paths

- `frontend/src/main/resources/static/css/style.css:316-323` — `.md-editor textarea.form-control` に `display: block;` が明示指定されており、ブラウザ既定の `[hidden] { display: none; }` を上書きしている。
- `frontend/src/main/resources/static/js/markdown-preview.js:83-93` — `showPreview()` は `input.hidden = true;` により HTML の `hidden` 属性のみで入力欄を非表示にしようとしているため、上記 CSS ルールに負けて非表示にならない。
- `frontend/src/main/resources/templates/issues/form.html:72-84` — 説明欄の `.md-editor` 構造で `<textarea class="form-control" data-md-input>` と `<div class="md-preview-pane" data-md-preview hidden>` を縦に配置している。
- `frontend/src/main/resources/templates/issues/detail.html:148-159` — コメント投稿欄でも同一の `.md-editor` 構造を使用しているため同様に発生する。

## Root Cause Hypothesis

CSS カスケードの仕様上、作者スタイルシート（author stylesheet）の `.md-editor textarea.form-control { display: block; }` は、ユーザーエージェントスタイルシート（UA stylesheet）の `[hidden] { display: none; }` より優先度が高い。`markdown-preview.js` の `showPreview()` は `input.hidden = true` を設定して非表示化を意図しているが、`display: block` が上書きするため `<textarea>` が可視のまま残り、直下の `.md-preview-pane` と同時に表示される。**Confidence: high**（コード上で確実に再現する決定的な CSS 優先度競合）。

## Proposed Remediation

**Preferred**: `frontend/src/main/resources/static/css/style.css` に `.md-editor [hidden] { display: none !important; }`（または `.md-editor textarea.form-control[hidden], .md-editor .md-preview-pane[hidden] { display: none; }`）を追加し、`hidden` 属性が付与された要素（編集タブ時のプレビュー領域、プレビュータブ時の `<textarea>`）が確実に非表示になるようにする。`textarea` は引き続き `disabled` にしないため、プレビュー表示のままフォーム送信しても原文が欠落しない要件（FR-007）も維持される。

**Alternatives**:

- `markdown-preview.js` 側で `input.style.display = 'none'` / `''` を直接切り替える案: CSS 変更なしで動作するが、`hidden` 属性とインラインスタイルが二重管理になりやすく、CSS 側で `[hidden]` の挙動を保証する方が宣言的で保守性が高い。

**Files likely to change**:

- `frontend/src/main/resources/static/css/style.css`
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueMarkdownViewTest.java`（または CSS 読み込み・スタイル規則を検証するテスト）

**Tests to add or update**:

- 静的アセット `/css/style.css` に `.md-editor` 配下の `[hidden]` を `display: none` とするルールが含まれ、プレビュー時に `<textarea>` が非表示化されることを検証する回帰テストを追加する。

## Risks & Considerations

- **フォーム送信への影響**: `display: none` による非表示であれば `<textarea>` の値はフォーム送信時に問題なく送信される（`disabled` にしないこと）。ただし、コメント欄の `textarea#j-notes` には `required` 属性が付いているため、未入力のままプレビュー表示中に「投稿する」を押した場合のブラウザ標準バリデーション（不可視要素に対する `An invalid form control with name='notes' is not focusable` 警告）が起きないか、`speckit-bug-fix` 時に確認または必要に応じた配慮を検討するとより安全。
- **影響範囲**: `.md-editor` クラス配下のみに限定するため、他画面のレイアウトや既存コンポーネントへの副作用はない。

## Open Questions

- なし（原因・修正方針ともに明確）。
