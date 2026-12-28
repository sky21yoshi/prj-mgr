# Bug Verification: プレビュー切替時にマークダウン入力欄が非表示にならずプレビューと同時表示される

- **Slug**: markdown-preview-shows-raw
- **Tested**: 2026-12-07
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: partial

## Summary

追加した回帰テスト（`IssueMarkdownViewTest.styleCssHidesHiddenMarkdownEditorElements`）および `frontend` モジュールの全テスト（35 件）・Checkstyle・Spotless はすべてエラー・違反なしでパスし、リグレッションは検出されませんでした。ただし、`assessment.md` に記載したブラウザ上での実画面操作（プレビュータブ切替時の目視確認）は本実行環境では未実施のため、判定は `partial` としています。

## Checks Performed

| Check | Command / Action | Result | Notes |
| --- | --- | --- | --- |
| Reproduction (post-fix) | ブラウザで `/issues/new`, `/issues/{id}/edit`, `/issues/{id}` のプレビュータブ切替を目視確認 | not-run | 本検証では稼働中のアプリ画面・ブラウザ操作を実施していない（静的 CSS 配信とルール適用は自動テストで確認済み） |
| New / updated tests | `mvn -f frontend/pom.xml test checkstyle:check spotless:check` (`IssueMarkdownViewTest#styleCssHidesHiddenMarkdownEditorElements`) | pass | `/css/style.css` に `.md-editor [hidden]` と `display: none !important;` が含まれることを確認 |
| Regression suite | `mvn -f frontend/pom.xml test checkstyle:check spotless:check` | pass | 全 35 件成功（Failures: 0, Errors: 0, Skipped: 0） |
| Lint / type-check | `mvn -f frontend/pom.xml test checkstyle:check spotless:check` | pass | Checkstyle 違反 0 件、Spotless 28 ファイル clean |

## Output Excerpts

```text
[INFO] Results:
[INFO]
[INFO] Tests run: 35, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] --- checkstyle:3.6.0:check (default-cli) @ frontend ---
[INFO] You have 0 Checkstyle violations.
[INFO]
[INFO] --- spotless:2.44.0:check (default-cli) @ frontend ---
[INFO] Spotless.Java is keeping 28 files clean - 0 needs changes to be clean, 0 were already clean, 28 were skipped because caching determined they were already clean
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
```

## Residual Risks

- 実ブラウザ上での表示確認（説明欄・コメント欄のプレビュータブ切替時に `<textarea>` が消えてプレビューのみ表示されること、およびブラウザキャッシュされた旧 `style.css` が残らないこと）は未実施。
- コメント欄の `textarea#j-notes` には `required` 属性が付与されているため、空のままプレビュー表示中に「投稿する」を押下した際のブラウザ標準バリデーション挙動は実機確認時にあわせて確認しておくと安心。

## Recommendation

Hold（実機最終確認後にクローズ推奨） — 自動テスト・回帰テスト・Lint はすべて合格しており、CSS ルール上も根本原因は解消されています。`docker compose up -d --build frontend` で最新 CSS を反映し、ブラウザで強制再読み込み（Ctrl+F5）のうえ、チケット説明欄およびコメント欄の「プレビュー」タブ切替でプレビュー領域のみが表示されることを目視確認でき次第クローズしてください。
