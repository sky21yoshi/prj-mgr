# Bug Verification: 既存機能の「決定的な穴」と整合性バグ修正（BUG-H1, BUG-M2〜M8）

- **Slug**: review-ux-consistency-fixes
- **Tested**: 2026-12-28
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified

## Summary

`assessment.md` に定義された全 8 項目（`BUG-M7`, `BUG-M8`, `BUG-H1`, `BUG-M4`, `BUG-M5`, `BUG-M2`, `BUG-M3`, `BUG-M6`）の再現条件が修正後にいずれも解消されていることを自動統合テスト・MockMvc テストで確認し、Backend（125 件）・Frontend（130 件）の全回帰スイートおよび Spotless / Checkstyle / SpotBugs をリグレッションなしで通過しました。

## Checks Performed

| Check | Command / Action | Result | Notes |
|-------|------------------|--------|-------|
| 変更差分整合性確認 | `git status --short` | pass | 36 ファイルの変更・追加がすべて `fix.md` の変更一覧と完全一致 |
| Reproduction (post-fix: BE `BUG-H1`, `BUG-M2`, `BUG-M3`, `BUG-M6`) | `mvn test` (`UxConsistencyFixesTest`) | pass | Wiki 同一内容復元 200 (`unchanged=true`)・`expectedVersion` 不一致 409、Issue `lockVersion` 不一致 409、一括起票負工数・桁あふれ 400、CSV 桁あふれ・同一バッチ相互循環 400、親子別バージョン分断時の親予定工数計上を確認 |
| Reproduction (post-fix: FE `BUG-M7`, `BUG-M8`, `BUG-H1`, `BUG-M4`, `BUG-M5`) | `mvn test` (`UxConsistencyFrontendTest`, `WikiControllerTest`, `TimeReportControllerTest`, `IssueUnifiedAssigneeControllerTest`) | pass | 工数ページング／`min="0.01"`／編集 UI、バージョン編集・完了／ロック UI、チケット `lockVersion` 出力・409 時入力保持、Wiki 409 時入力保持・`expectedVersion` 付き復元、工数レポートタブ別セッションキー分離を確認 |
| Regression suite (Backend) | `Set-Location backend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Tests run: 125, Failures: 0, Errors: 0, Skipped: 0 |
| Regression suite (Frontend) | `Set-Location frontend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Tests run: 130, Failures: 0, Errors: 0, Skipped: 0 |
| Lint / Static analysis | Backend / Frontend `spotless:check checkstyle:check spotbugs:check` | pass | Spotless 0 violations / Checkstyle 0 violations / SpotBugs 新規警告 0（既存 BE 5 件・FE 2 件のみ） |
| 実 PostgreSQL 環境での `DDL/13_add_issue_estimated_hours_check.sql` 適用確認 | 実 DB 未起動のためスキップ | skipped | H2 インメモリ DB のテストスイートで動作検証済み。実 PostgreSQL への適用はデプロイ／マイグレーション手順で実施 |

## Output Excerpts

### Backend (`mvn spotless:check checkstyle:check test spotbugs:check`)

```text
[INFO] Spotless.Java is keeping 259 files clean - 0 needs changes to be clean
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 125, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total bugs: 5
[INFO] BUILD SUCCESS
```

### Frontend (`mvn spotless:check checkstyle:check test spotbugs:check`)

```text
[INFO] Spotless.Java is keeping 78 files clean - 0 needs changes to be clean
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 130, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total bugs: 2
[INFO] BUILD SUCCESS
```

## Residual Risks

- `DDL/13_add_issue_estimated_hours_check.sql`（`CHECK (estimated_hours >= 0) NOT VALID`）は既存 PostgreSQL 実環境に対する直接実行は未実施のため、本番／ステージング反映時に PostgreSQL 18 上での適用確認を推奨します。
- 画面仕様書（`docs/screens/SCR-*.md`）および `docs/98_review_result.md` / `docs/99_implement.md` は別途ドキュメント同期が必要です。

## Recommendation

Close the bug — 全 8 項目の再現条件解消および Backend 125 件・Frontend 130 件の全テスト・Lint 検証を完了したため、本バグ修正（`review-ux-consistency-fixes`）は `verified` としてクローズ可能です。
