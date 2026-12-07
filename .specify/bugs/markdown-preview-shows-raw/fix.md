# Bug Fix: プレビュー切替時にマークダウン入力欄が非表示にならずプレビューと同時表示される

- **Slug**: markdown-preview-shows-raw
- **Fixed**: 2026-12-07
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

`.md-editor textarea.form-control` に指定された `display: block;` が HTML の `[hidden]` 属性による非表示を上書きしていた問題を解消するため、`style.css` に `.md-editor [hidden] { display: none !important; }` を追加しました。これにより「プレビュー」タブ選択時は `<textarea>` が非表示となりプレビュー領域のみが表示され、同時に `disabled` にはしないためフォーム送信時の原文保持も維持されます。

## Changes

| File | Change | Notes |
| --- | --- | --- |
| `frontend/src/main/resources/static/css/style.css` | modified | `.md-editor [hidden] { display: none !important; }` を追加し、プレビュー時に `<textarea>`、編集時にプレビュー領域が確実に非表示になるよう修正 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueMarkdownViewTest.java` | added test | `/css/style.css` に `.md-editor [hidden]` の `display: none !important;` ルールが含まれることを検証する回帰テストを追加 |

## Diff Highlights

```css
.md-editor textarea.form-control {
  border: none;
  border-radius: 0;
  width: 100%;
  min-height: 140px;
  resize: vertical;
  display: block;
}

.md-editor [hidden] {
  display: none !important;
}
```

## Tests Added or Updated

- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueMarkdownViewTest.java::styleCssHidesHiddenMarkdownEditorElements` — 静的配信される `/css/style.css` に `.md-editor [hidden]` を非表示にするルールが含まれていることを保証する回帰テスト。

## Local Verification

- Commands run: `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` → `Tests run: 35, Failures: 0, Errors: 0, Skipped: 0`, `0 Checkstyle violations`, `Spotless clean`, `BUILD SUCCESS`
- Manual checks: `/speckit-bug-test slug=markdown-preview-shows-raw` にて追加検証可能。

## Deviations from Assessment

なし（アセスメントの推奨修正案どおりに適用済み）。

## Follow-ups

- Docker コンテナで稼働中の場合は `docker compose up -d --build frontend`（または `docker compose up -d --build`）で最新の静的 CSS を反映し、ブラウザで説明欄・コメント欄のプレビュー切替を確認してください。
