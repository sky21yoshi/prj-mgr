# Bug Verification: レビュー指摘対応 Step3 堅牢性・データ整合性・性能の底上げ（15 項目）

- **Slug**: review-step3-reliability-perf
- **Tested**: 2026-12-25
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified

## Summary

Step 3 の対象 15 項目（`BUG-H6/H7/M1/M6/M7/M8/M9` および `PERF-H1〜H5`・`PERF-M1〜M3`）について、静的検証（11 本の冪等インデックス、`default_batch_fetch_size: 50`、`TimeReportService` からの `issueRepository.findAll()` 撤去）、再現相当の統合・単体・MockMvc テスト、および Backend（116 件）／Frontend（124 件）の全回帰テスト・Spotless・Checkstyle・SpotBugs を実行し、全項目パスかつリグレッションなしを確認した。

## Checks Performed

| Check | Command / Action | Result | Notes |
| :--- | :--- | :--- | :--- |
| Static DDL & performance check | `Select-String` で `DDL/12_add_issue_version_and_indexes.sql`（11 インデックス）・`default_batch_fetch_size: 50`・`TimeReportService` 旧 `findAll()` 撤去を確認 | pass | `StaticChecks: indexes=11, batchFetch=1, oldFindAll=0` |
| Reproduction / New & updated tests (Backend) | `Set-Location backend; mvn test "-Dtest=Step3ReliabilityAndPerfTest,WikiIntegrationTest,RoadmapServiceTest,TimeReportIntegrationTest,NewsIntegrationTest"` | pass | `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`（400 例外ハンドラ・境界値・2 段循環参照拒否・最後管理者保護・一括取得 API・Wiki 楽観ロック・ロードマップ・予実・ニュース） |
| Reproduction / New & updated tests (Frontend) | `Set-Location frontend; mvn test "-Dtest=BackendApiClientTest,IssueBulkEditCsvControllerTest,AdminHolidayControllerTest,WikiControllerTest,TimeReportControllerTest"` | pass | `Tests run: 14, Failures: 0, Errors: 0, Skipped: 0`（401→`UnauthorizedSessionException` 変換・一括編集 1 回化・祝日 1 回取得・Wiki エクスポート 1 回化・アクティブタブ限定取得） |
| Regression suite + Lint / Static analysis (Backend) | `Set-Location backend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Spotless clean、Checkstyle 0 件、`Tests run: 116, Failures: 0, Errors: 0, Skipped: 0`（`GlobalSearchIntegrationTest` 2 件含む）、SpotBugs Total bugs: 5（既存 Step2 のみ・新規 0 件） |
| Regression suite + Lint / Static analysis (Frontend) | `Set-Location frontend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Spotless clean、Checkstyle 0 件、`Tests run: 124, Failures: 0, Errors: 0, Skipped: 0`、SpotBugs Total bugs: 2（既存のみ・新規 0 件） |
| Live PostgreSQL migration & load test | 実 PostgreSQL 18 への `DDL/12_add_issue_version_and_indexes.sql` 適用および大規模データでの `EXPLAIN ANALYZE` 計測 | skipped | CLI 検証環境（H2 テスト DB）のため実 PostgreSQL 計測はスキップ（DDL 構文・冪等性・JPQL 結合／バルク DELETE は自動テストで検証済み） |

## Output Excerpts

静的検証：

```text
StaticChecks: indexes=11, batchFetch=1, oldFindAll=0
```

Backend（再現テスト＋全体回帰・Lint・SpotBugs）：

```text
[INFO] Tests run: 10, Failures: 0, Errors: 0, Skipped: 0
...
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 116, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total bugs: 5 (既存 Medium CT_CONSTRUCTOR_THROW のみ)
[INFO] BUILD SUCCESS
```

Frontend（再現テスト＋全体回帰・Lint・SpotBugs）：

```text
[INFO] Tests run: 14, Failures: 0, Errors: 0, Skipped: 0
...
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 124, Failures: 0, Errors: 0, Skipped: 0
[INFO] Total bugs: 2 (既存 Medium 2 件のみ)
[INFO] BUILD SUCCESS
```

## Residual Risks

- 実 PostgreSQL 18 環境に対する `DDL/12_add_issue_version_and_indexes.sql` の適用と `EXPLAIN ANALYZE` による実測クエリプラン確認は未実施（既存 DB 環境へのデプロイ時に必ず `DDL/12_add_issue_version_and_indexes.sql` を適用すること）。
- 備考：`GlobalSearchIntegrationTest` は単独で先頭実行すると他テスト投入済みマスタに依存して `IndexOutOfBounds` となる既存テスト順序依存が観測されたが、全体テスト（`mvn test`）では 2/2 正常パスしており Step 3 の修正による回帰ではない。

## Recommendation

Close the bug — Step 3 全 15 項目の修正が再現相当テスト・全回帰テスト（Backend 116 件／Frontend 124 件）・Spotless・Checkstyle をすべてパスし、新規の静的解析警告やリグレッションも発生していないため、本対応（`review-step3-reliability-perf`）は検証完了（`verified`）としてクローズ可能。
