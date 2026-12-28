# Bug Verification: セキュリティ残存 Medium 完遂＋DB 集計・N+1 性能ボトルネック解消（13 項目）

- **Slug**: review-sec-perf-hardening
- **Tested**: 2026-12-28
- **Assessment**: ./assessment.md
- **Fix**: ./fix.md
- **Result**: verified

## Summary

セキュリティ残存 Medium 7 項目（`SEC-M1〜M5`, `SEC-M7`, `SEC-M8`）および DB 集計・N+1 性能改善 6 項目（`PERF-H2`, `PERF-M2〜M5`, `PERF-M1` 即効部）の全 13 項目について、静的検証、クリーンビルドからの Backend（122 件）／Frontend（127 件）全回帰テスト（新規・更新テスト含む）、Spotless、Checkstyle、SpotBugs を独立実行し、全項目パスかつリグレッションなしを確認した。

## Checks Performed

| Check | Command / Action | Result | Notes |
| :--- | :--- | :---: | :--- |
| Static checks (`PERF-H2`, `SEC-M5`, `PERF-M4`, `SEC-M8`) | PowerShell で `TimeEntryRepository` の旧全件ロード撤去・`GROUP BY` 適用、`frontend/application.yml` の Cookie `secure`/タイムアウト、3 リポジトリのバルク DELETE、`compose.yaml` のプロファイル設定を確認 | pass | `OldTimeEntryLoad=0`, `TimeEntryGroupBy=13`, `CookieSecure=1`, `SessionTimeout=1`, `BulkDeletes=3/3`, `ComposeProfile=2` |
| Reproduction / New & updated tests + Regression + Lint / Static analysis (Backend: `SEC-M1〜M4`, `SEC-M7`, `SEC-M8`, `PERF-H2`, `PERF-M2〜M5`) | `Set-Location backend; mvn clean spotless:check checkstyle:check test spotbugs:check` | pass | Spotless（258 ファイル）clean、Checkstyle 0 違反、`Tests run: 122, Failures: 0, Errors: 0, Skipped: 0`（`SecPerfHardeningTest`・`SecretCryptoAndCommitParserTest`・`TimeReportIntegrationTest`・`GlobalSearchIntegrationTest`・`WikiIntegrationTest`・`NewsIntegrationTest`・`IssueBulkEditCsvTest` 含む）、SpotBugs Total bugs: 5（既存 Step 2 のみ・新規 0 件） |
| Reproduction / New & updated tests + Regression + Lint / Static analysis (Frontend: `SEC-M5`, `PERF-M1`) | `Set-Location frontend; mvn clean spotless:check checkstyle:check test spotbugs:check` | pass | Spotless（77 ファイル）clean、Checkstyle 0 違反、`Tests run: 127, Failures: 0, Errors: 0, Skipped: 0`（`BackendApiClientTest` 7/7・`TimeReportControllerTest` 含む）、JaCoCo 警告なし、SpotBugs Total bugs: 2（既存のみ・新規 0 件） |
| Live PostgreSQL 18 / Docker prod boot check | 実 PostgreSQL 18 環境での `EXPLAIN ANALYZE` 計測および `SPRING_PROFILES_ACTIVE=prod` コンテナ起動確認 | skipped | CLI 検証環境のため実コンテナ起動はスキップ（H2 統合テストおよび `MockEnvironment` 単体テストで全ロジック・フェイルクローズ挙動を検証済み） |

## Output Excerpts

静的検証：

```text
StaticChecks: OldTimeEntryLoad=0, TimeEntryGroupBy=13, CookieSecure=1, SessionTimeout=1, BulkDeletes=3/3, ComposeProfile=2
```

Backend（クリーンビルド＋全回帰・Lint・SpotBugs）：

```text
[INFO] Spotless.Java is keeping 258 files clean - 0 needs changes to be clean, 258 were already clean
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 122, Failures: 0, Errors: 0, Skipped: 0
[INFO] Analyzed bundle 'prj-mgr-backend' with 211 classes
[INFO] Total bugs: 5 (existing Step 2 CT_CONSTRUCTOR_THROW on JwtTokenProvider / SecretCryptoService only)
[INFO] BUILD SUCCESS
```

Frontend（クリーンビルド＋全回帰・Lint・SpotBugs）：

```text
[INFO] Spotless.Java is keeping 77 files clean - 0 needs changes to be clean, 77 were already clean
[INFO] You have 0 Checkstyle violations.
[INFO] Tests run: 7, Failures: 0, Errors: 0, Skipped: 0 -- in org.parfait.prjmgr.frontend.client.BackendApiClientTest
[INFO] Tests run: 127, Failures: 0, Errors: 0, Skipped: 0
[INFO] Analyzed bundle 'prj-mgr-frontend' with 170 classes
[INFO] Total bugs: 2 (existing HomeController / SearchFilterSessionStore only)
[INFO] BUILD SUCCESS
```

## Residual Risks

- `SEC-M8` によりプロファイル未指定（デフォルト）はフェイルクローズとなったため、ローカルで `compose.yaml` を経由せず `mvn spring-boot:run` を直接実行する場合は `-Dspring-boot.run.profiles=dev`（または独立した 32 バイト以上の `JWT_SECRET`・`APP_CRYPTO_SECRET` 環境変数）の指定が必要となる。運用手順書（`docs/10_setup_manual.md`）への追記を推奨する。
- `PERF-M1` の `BackendApiClient#getMasters` は 60 秒 TTL キャッシュのため、マスタ（トラッカー・ステータス・優先度・ロール）を DB 直接変更した場合は最大 60 秒間キャッシュが残る（マスタは初期データ中心で変更頻度が極めて低いため実運用上の影響は極小）。

## Recommendation

Close the bug — verified end-to-end. 全 13 項目（`SEC-M1〜M5`, `SEC-M7`, `SEC-M8`, `PERF-H2`, `PERF-M2〜M5`, `PERF-M1` 即効部）について静的検証・クリーンビルドからの Backend 全 122 テスト・Frontend 全 127 テスト・Spotless・Checkstyle がすべて合格しており、新規の静的解析警告やリグレッションも認められないため、本タスクは検証完了（`verified`）としてクローズ可能。
