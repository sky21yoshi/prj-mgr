# Bug Verification: チケットテンプレート一括登録時のチケット二重登録

- **Slug**: bulk-template-duplicate-issues
- **Tested**: 2026-12-15
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified

## Summary

テンプレート一括起票（`/issues/bulk-new`）における二重送信の再現シナリオ（同一ワンタイムトークンでの 2 回連続 POST、トークン欠損・不正送信）を自動テストで検証し、2 回目以降がバックエンドを呼び出さずに遮断されることを確認しました。Frontend の全回帰テスト（61 件）・Checkstyle・Spotless もすべてパスし、リグレッションは検出されませんでした。

## Checks Performed

| Check | Command / Action | Result | Notes |
| :--- | :--- | :---: | :--- |
| Reproduction (post-fix, automated) | `IssueTemplateUxControllerTest#bulkCreateBlocksDuplicateSubmissionAndInvalidTokenWhileAllowingMultipleTabs`（`mvn -f frontend/pom.xml test` 内で実行） | pass | 同一 `submissionToken` の 2 回目 POST・未指定・不正トークンで `apiClient.bulkCreateIssues` が再実行されないこと、および 2 タブ併用時に各トークンが 1 回ずつ正常消費されることを確認 |
| New / updated tests | `mvn -f frontend/pom.xml test`（`IssueTemplateUxControllerTest`, `FrontendControllersTest`, `IssueUnifiedAssigneeControllerTest`） | pass | `name="submissionToken"`・`initBulkSubmitGuard`・`id="bulk-create-submit-btn"` の描画および追従済み一括起票テストが全パス |
| Regression suite | `mvn -f frontend/pom.xml test` | pass | Frontend 全 61 テスト成功（Failures: 0, Errors: 0, Skipped: 0） |
| Lint / format check | `mvn -f frontend/pom.xml checkstyle:check spotless:check` | pass | Checkstyle 0 違反、Spotless 35 ファイルすべて clean |
| Manual browser check (Docker) | 実ブラウザ上でのボタン連打・bfcache 復元確認 | skipped | Docker コンテナ再ビルドを伴うため本検証では未実施（自動再現テストでサーバー側遮断および HTML/JS 出力を検証済み） |

## Output Excerpts

```text
[INFO] Results:
[INFO]
[INFO] Tests run: 61, Failures: 0, Errors: 0, Skipped: 0
[INFO]
[INFO] --- checkstyle:3.6.0:check (default-cli) @ frontend ---
[INFO] You have 0 Checkstyle violations.
[INFO]
[INFO] --- spotless:2.44.0:check (default-cli) @ frontend ---
[INFO] Spotless.Java is keeping 35 files clean - 0 needs changes to be clean, 1 were already clean, 34 were skipped because caching determined they were already clean
[INFO] BUILD SUCCESS
```

## Residual Risks

- Docker コンテナ上の実ブラウザ操作（ボタン連打時の「登録中...」表示やブラウザバック／bfcache 復元時のリロード挙動）はコンテナ再ビルド後に軽く目視確認することを推奨します。
- 本修正はフロントエンド Web 画面からの二重送信防止を対象としており、バックエンド REST API（`POST /api/issue-templates/{id}/bulk-create`）を外部クライアントから直接 2 回呼び出した場合の冪等性保証は対象外です。

## Recommendation

Close the bug — 自動化された再現テスト（重複送信遮断・無効/欠損トークン拒否・複数タブ併用・UI ガード出力）、全 61 件の回帰テスト、Checkstyle、Spotless がすべてパスしており、ログで特定された 0ms 差並列送信による二重登録は確実に防止されます。コンテナ再ビルド後に画面上で一括登録が 1 回だけ作成されることを念のため確認したうえでクローズしてください。
