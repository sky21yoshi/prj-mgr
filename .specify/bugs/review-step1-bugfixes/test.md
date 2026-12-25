# Bug Verification: レビュー指摘対応 Step1 即効性の高い実機バグ修正（7 件）

- **Slug**: review-step1-bugfixes
- **Tested**: 2026-12-25
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified

## Summary

対象 7 件（`BUG-H1`, `BUG-M2`, `BUG-H2`, `BUG-H3`, `BUG-H4`, `BUG-M3`, `BUG-H5`）すべてについて、再現手順に相当する自動テスト（HTTP `PATCH` 送信・接続拒否 503 変換・全 6 コントローラでの `currentUser` ヘッダー注入・共通 Markdown プレビュー参照・`includeClosed` の `true`/`false` 切替・`id="journal-{id}"` アンカー付与・削除済みユーザー JWT の 401/200 応答）、旧実装パターンの残存チェック、および Backend（109 件）／Frontend（120 件）の全回帰テスト・Spotless・Checkstyle・SpotBugs を実行し、全項目パスかつリグレッションなしを確認した。

## Checks Performed

| Check | Command / Action | Result | Notes |
| :--- | :--- | :--- | :--- |
| Static residual check | `Select-String` で旧 `SimpleClientHttpRequestFactory`・`switchMdTab`・`<input type="hidden" name="includeClosed"` の残存確認 | pass | `ResidualMatches: r1=0, r2=0, r3=0`（残存 0 件） |
| Reproduction / New & updated tests (Backend: `BUG-H5`) | `Set-Location backend; mvn test -Dtest=SecurityTest` | pass | `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`（削除済みユーザー有効 JWT で `/api/auth/me`・`/api/projects` が 401、`/api/health` が 200） |
| Reproduction / New & updated tests (Frontend: `BUG-H1`, `BUG-M2`, `BUG-H2`, `BUG-H3`, `BUG-H4`, `BUG-M3`) | `Set-Location frontend; mvn test "-Dtest=BackendApiClientTest,NewsControllerTest,TimeReportControllerTest,GlobalSearchControllerTest,ActivityControllerTest,RoadmapControllerTest,WikiControllerTest,IssueJournalDetailViewTest,MarkdownPreviewControllerTest"` | pass | `Tests run: 19, Failures: 0, Errors: 0, Skipped: 0`（実 TCP ループバック `PATCH`・未待ち受けポート 503 変換・6 コントローラのヘッダー表示・共通プレビュー JS 参照・`includeClosed` `<select>` と `true`/`false` 伝播・`id="journal-{id}"` 描画をすべて確認） |
| Regression suite + Lint / Static analysis (Backend) | `Set-Location backend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Spotless clean、Checkstyle 0 件、`Tests run: 109, Failures: 0, Errors: 0, Skipped: 0`、SpotBugs Total bugs: 1（既存 Medium のみ） |
| Regression suite + Lint / Static analysis (Frontend) | `Set-Location frontend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Spotless clean、Checkstyle 0 件、`Tests run: 120, Failures: 0, Errors: 0, Skipped: 0`、SpotBugs Total bugs: 2（既存 Medium のみ） |
| Live browser manual E2E check | Docker / PostgreSQL 起動環境での実ブラウザ操作（カンバン D&D・ニュースプレビュー押下・`#journal-{id}` スクロール目視） | skipped | CLI 検証環境のため実ブラウザ操作はスキップ（対応する HTTP・Thymeleaf DOM・API バインディング・Security フィルタの挙動は自動テストで網羅検証済み） |

## Output Excerpts

静的残存チェック：

```text
ResidualMatches: r1=0, r2=0, r3=0
```

Backend（再現テスト＋全体回帰・Lint・SpotBugs）：

```text
[INFO] Tests run: 9, Failures: 0, Errors: 0, Skipped: 0
...
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 109, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total bugs: 1 (Medium: SecretCryptoService.java:[line 46] CT_CONSTRUCTOR_THROW)
[INFO] BUILD SUCCESS
```

Frontend（再現テスト＋全体回帰・Lint・SpotBugs）：

```text
[INFO] Tests run: 19, Failures: 0, Errors: 0, Skipped: 0
...
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 120, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total bugs: 2 (Medium: HomeController.java:[line 49-50], SearchFilterSessionStore.java:[line 217-225])
[INFO] BUILD SUCCESS
```

## Residual Risks

- 実ブラウザ環境での目視操作（`/kanban` でのドラッグ＆ドロップ操作、`/news/new` での「プレビュー」タブ押下時のフロントエンド JS 実行、`/search` からの `#journal-{id}` スクロール位置、実バックエンド停止時のトップページフラッシュ表示）は未実施。DOM 契約・エンドポイント契約・HTTP `PATCH` 送信および例外変換は自動テストで検証済みだが、次回アプリ起動時に軽くスモーク確認することを推奨する。
- `time-entries/report.html` の `includeClosed` がチェックボックスからセレクトボックスへ変更されたため、`docs/screens/images/` 配下の該当スクリーンショットはアプリ起動環境利用可能時に差し替えを検討すること。

## Recommendation

Close the bug — 全 7 件の修正が再現相当テスト・全回帰テスト（Backend 109 件／Frontend 120 件）・Spotless・Checkstyle をすべてパスし、新規の静的解析警告も発生していないため、本バグ対応（`review-step1-bugfixes`）は検証完了（`verified`）としてクローズ可能。
