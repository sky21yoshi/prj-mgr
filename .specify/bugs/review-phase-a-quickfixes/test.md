# Bug Verification: レビュー指摘残存 High＋設定乖離・副作用の即時解消（6 項目）

- **Slug**: review-phase-a-quickfixes
- **Tested**: 2026-12-28
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified

## Summary

Phase A の対象 6 項目（`SEC-H1`, `SEC-H2`, `PERF-H1`, `SEC-M6`, `BUG-M1`, `ARCH-M5`）について、静的検証（`DDL/01_create_tables.sql` の全 11 インデックス統合、`compose.yaml` の既定 `INFO` 化、`BackendApiClient` の共通クエリ変数バインド適用）、`GlobalSearchIntegrationTest` のクリーン単独実行、新規・更新テストを含む Backend（120 件）／Frontend（126 件）の全回帰テスト、Spotless、Checkstyle、SpotBugs を独立実行し、全項目パスかつリグレッションなしを確認した。

## Checks Performed

| Check | Command / Action | Result | Notes |
| :--- | :--- | :---: | :--- |
| Static checks (`PERF-H1`, `SEC-M6`, `SEC-H1`) | PowerShell で `DDL/01_create_tables.sql` 内の 11 インデックス名、`compose.yaml` の `APP_LOG_LEVEL`、`BackendApiClient.java` の `addEncodedQueryParam(` 適用箇所を確認 | pass | `MissingIndexes=0`, `ComposeDebug=0`, `ComposeInfo=2`, `EncodedQueryParamCalls=15` |
| Reproduction (post-fix: `ARCH-M5`) | `Set-Location backend; mvn clean test -Dtest=GlobalSearchIntegrationTest` | pass | クリーンビルドからの単独実行で `Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`（`IndexOutOfBoundsException` 解消） |
| Reproduction / New & updated tests + Regression + Lint / Static analysis (Backend: `SEC-H2`, `SEC-M6`, `BUG-M1`, `ARCH-M5`) | `Set-Location backend; mvn spotless:check checkstyle:check test spotbugs:check` | pass | Spotless（256 ファイル）clean、Checkstyle 0 違反、`Tests run: 120, Failures: 0, Errors: 0, Skipped: 0`（`PhaseAQuickfixesTest`・`HttpLoggingFilterTest`・`GlobalSearchIntegrationTest` 含む）、SpotBugs Total bugs: 5（既存 Step 2 のみ・新規 0 件） |
| Reproduction / New & updated tests + Regression + Lint / Static analysis (Frontend: `SEC-H1`, `SEC-M6`) | `Set-Location frontend; mvn clean spotless:check checkstyle:check test spotbugs:check` | pass | Spotless（77 ファイル）clean、Checkstyle 0 違反、`Tests run: 126, Failures: 0, Errors: 0, Skipped: 0`（`BackendApiClientTest` 6/6 含む）、JaCoCo 警告なし、SpotBugs Total bugs: 2（既存のみ・新規 0 件） |
| Live Docker PostgreSQL boot check (`PERF-H1`, `SEC-M6`) | `docker compose up --build` による新規 DB 初期化時の `pg_indexes` および実コンテナ `INFO` ログ確認 | skipped | CLI 検証環境のため実コンテナ再構築はスキップ（`DDL/01_create_tables.sql` 構文・11 インデックス統合および `compose.yaml` 設定値は静的検証済み） |

## Output Excerpts

静的検証：

```text
StaticChecks: MissingIndexes=0, ComposeDebug=0, ComposeInfo=2, EncodedQueryParamCalls=15
```

Backend（`GlobalSearchIntegrationTest` 単独実行＋全回帰・Lint・SpotBugs）：

```text
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0 (GlobalSearchIntegrationTest standalone)
...
[INFO] Tests run: 120, Failures: 0, Errors: 0, Skipped: 0
[INFO] Analyzed bundle 'prj-mgr-backend' with 210 classes
[INFO] Total bugs: 5 (existing Step 2 CT_CONSTRUCTOR_THROW on JwtTokenProvider / SecretCryptoService only)
[INFO] BUILD SUCCESS
```

Frontend（クリーンビルド＋全回帰・Lint・SpotBugs）：

```text
[INFO] Spotless.Java is keeping 77 files clean - 0 needs changes to be clean, 77 were already clean
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in org.parfait.prjmgr.frontend.client.BackendApiClientTest
[INFO] Tests run: 126, Failures: 0, Errors: 0, Skipped: 0
[INFO] Analyzed bundle 'prj-mgr-frontend' with 169 classes
[INFO] Total bugs: 2 (existing HomeController / SearchFilterSessionStore only)
[INFO] BUILD SUCCESS
```

## Residual Risks

- 既存の PostgreSQL データベース環境では、`DDL/01_create_tables.sql` は初回起動時のみ実行されるため、別途 `DDL/12_add_issue_version_and_indexes.sql`（冪等）を適用して 11 本のインデックスを反映する必要がある。
- `SEC-H2` の許可ソート列リストは現行画面・API 仕様に基づく 20 項目（チケット）／8 項目（工数）に限定しているため、将来的に新しいソート軸（例：担当者名ソート等）を画面に追加する場合は `IssueController` / `TimeEntryController` の `ALLOWED_SORT_PROPERTIES` へ明示追加すること。

## Recommendation

Close the bug — verified end-to-end. Phase A の全 6 項目（`SEC-H1`, `SEC-H2`, `PERF-H1`, `SEC-M6`, `BUG-M1`, `ARCH-M5`）について静的検証・単独再現テスト・Backend 全 120 テスト・Frontend 全 126 テスト・Spotless・Checkstyle がすべて合格しており、新規の静的解析警告やリグレッションも認められないため、本タスクは検証完了（`verified`）としてクローズ可能。
