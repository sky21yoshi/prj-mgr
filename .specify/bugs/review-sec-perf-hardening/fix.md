# Bug Fix: セキュリティ残存 Medium 完遂＋DB 集計・N+1 性能ボトルネック解消（13 項目）

- **Slug**: review-sec-perf-hardening
- **Fixed**: 2026-12-28
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

`.specify/bugs/review-sec-perf-hardening/assessment.md` の推奨修正方針に基づき、セキュリティ残存 Medium 7 項目（`SEC-M1〜M5`, `SEC-M7`, `SEC-M8`）および DB 集計・N+1 性能改善 6 項目（`PERF-H2`, `PERF-M2〜M5`, `PERF-M1` 即効部）の全 13 項目を適用し、再発防止用の単体・統合テストおよび両モジュールの品質ゲート（Spotless / Checkstyle / Test / SpotBugs）をすべて通過しました。

## Changes

| File | Change | Notes |
| :--- | :--- | :--- |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/LikePatternUtils.java` | added | LIKE ワイルドカード（`\`, `%`, `_`）エスケープ共通ユーティリティを新設（`SEC-M4`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` | modified | CSV `UPSERT` 時の非公開プロジェクト識別子露出を除去し統一エラーメッセージ化（`SEC-M1`）。更新対象・親チケット ID を `findAllById` で事前一括ロードしてループ内個別クエリを削減（`PERF-M5`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectService.java` | modified | `createProject` / `updateProject` の `parentId` 指定時に親プロジェクトの `requireProjectView` 検証を追加（`SEC-M2`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` | modified | `findRelations` に相手側プロジェクトの閲覧権限フィルタを追加（`SEC-M3`）。キーワード検索に `LikePatternUtils` を適用（`SEC-M4`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeEntryService.java` | modified | 本人更新・削除時にも移動元プロジェクトの `TIME_LOG` 権限を必須検証（`SEC-M7`）。`summarizeTimeEntries` を Criteria API の SQL `SUM`/`COUNT` 1 クエリ集計へ移行（`PERF-H2`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtTokenProvider.java` | modified | `dev`/`test` プロファイル明示時のみ緩和し、プロファイル未指定を含むそれ以外を厳格検証（フェイルクローズ）化（`SEC-M8`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/SecretCryptoService.java` | modified | `JwtTokenProvider` と同様に `dev`/`test` 以外をフェイルクローズ化（`SEC-M8`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/TimeEntryRepository.java` | modified | `findForSummaryReport` / `findForBudgetReport` 全件ロードを廃止し、予実比較・多軸集計・作業日別推移用の SQL `GROUP BY`/`SUM`/`COUNT` クエリ 7 本を追加（`PERF-H2`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeReportService.java` | modified | `getSummary` / `getBudgetReport` を DB 側 SQL 集計クエリ利用へ移行し、全 `TimeEntry` エンティティのメモリロードおよび Java 側フィルタを廃止（`PERF-H2`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/GlobalSearchService.java` | modified | 選択中種別は `Page#getTotalElements()` をファセット件数へ流用して二重 `COUNT(*)` を解消、`buildNewsSpec`/`buildNewsCommentSpec` の `Fetch` を `Join` へ再利用して二重 `LEFT JOIN` を解消（`PERF-M2`）。`escapeLike` を `LikePatternUtils` へ委譲（`SEC-M4`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/WikiPageRepository.java` | modified | キーワード検索時にも本文を返却しない `searchListItemsByProjectId` DTO プロジェクション（`ESCAPE '\\'` 付き）を追加（`PERF-M3`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/WikiService.java` | modified | `listPages` キーワード検索あり時を `searchListItemsByProjectId` プロジェクション呼び出しへ置換（`PERF-M3`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/ProjectRepository.java` | modified | 管理者権限解決用の軽量 ID 取得クエリ `findAllIds()` を追加（`PERF-M3`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/NewsService.java` | modified | `listNews` に `isDataQuery` ガード付き `project`/`author` fetch（`Join` 再利用）と `LikePatternUtils` を適用、`getPermissions` 管理者時を `findAllIds()` へ置換（`SEC-M4`, `PERF-M3`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/{IssueCommit,RepositoryCommit,UserGroupMember}Repository.java` | modified | 残り 3 件の派生削除メソッドを `@Modifying(flushAutomatically = true) @Query("DELETE FROM ...")` の単一バルク DELETE へ変更（`PERF-M4`）。 |
| `frontend/src/main/resources/application.yml` | modified | `server.servlet.session.timeout: ${SESSION_TIMEOUT:24h}` および `server.servlet.session.cookie.secure: ${SESSION_COOKIE_SECURE:false}` を追加（`SEC-M5`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeReportController.java` | modified | `budget` タブ表示時は不要な `apiClient.listUsers(token)` を呼び出さないよう修正（`PERF-M1`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` | modified | `getMasters` にインスタンス単位の短期 TTL キャッシュ（60 秒）を導入（`PERF-M1`）。 |
| `compose.yaml` | modified | `backend` サービスへ `SPRING_PROFILES_ACTIVE: ${SPRING_PROFILES_ACTIVE:-dev}` を追加し、フェイルクローズ化後のローカル Docker 開発起動互換性を維持（`SEC-M8`）。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/SecPerfHardeningTest.java` | added test | `SEC-M1`, `SEC-M2`, `SEC-M3`, `SEC-M4`, `SEC-M7`, `PERF-H2`, `PERF-M3` の統合テストを追加。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/SecretCryptoAndCommitParserTest.java` | modified | プロファイル未指定（デフォルト）でのフェイルクローズおよび `dev` プロファイル緩和テストを追加（`SEC-M8`）。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/TimeReportControllerTest.java` | modified | `tab=budget` 時に `apiClient.listUsers` が呼ばれない（`never()`）検証を追加（`PERF-M1`）。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java` | added test | `getMastersCachesResponseWithinTtl` を追加し、連続 2 回呼び出しが HTTP 1 回になることを検証（`PERF-M1`）。 |

## Diff Highlights (optional)

`TimeEntryRepository` の SQL 集計クエリ（`PERF-H2`）：

```java
@Query(
    "SELECT t.issue.id, COALESCE(SUM(t.hours), 0) FROM TimeEntry t"
        + " WHERE t.project.id IN :projectIds AND t.issue IS NOT NULL"
        + " GROUP BY t.issue.id")
List<Object[]> sumHoursGroupedByIssueForProjects(@Param("projectIds") Collection<Long> projectIds);
```

`GlobalSearchService` の二重 `COUNT(*)` 回避（`PERF-M2`）：

```java
if (selectedTypes.contains(TYPE_ISSUE)) {
  PageRequest req =
      capPage.withSort(Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id")));
  Page<Issue> resultPage = issueRepository.findAll(issueSpec, req);
  facetCounts.put(TYPE_ISSUE, resultPage.getTotalElements());
  for (Issue issue : resultPage.getContent()) {
    merged.add(toIssueItem(issue, terms));
  }
} else {
  facetCounts.put(TYPE_ISSUE, issueRepository.count(issueSpec));
}
```

## Tests Added or Updated

- `SecPerfHardeningTest::enforcesPrivateProjectBoundariesAcrossCsvParentProjectRelationsAndTimeEntries` — `SEC-M1`（CSV 非公開識別子秘匿）、`SEC-M2`（非公開親プロジェクト 403）、`SEC-M3`（非公開関連除外）、`SEC-M7`（除名後本人更新・削除 403）、`PERF-H2`（`summarizeTimeEntries` DB 集計）を検証。
- `SecPerfHardeningTest::escapesLikeWildcardsInIssueNewsAndWikiSearch` — `SEC-M4`（チケット・ニュース LIKE エスケープ）および `PERF-M3`（Wiki 検索プロジェクション＋LIKE エスケープ）を検証。
- `SecretCryptoAndCommitParserTest::strictModeRejectsMissingDefaultShortOrSharedSecrets` — `SEC-M8`（プロファイル未指定フェイルクローズ、`dev` プロファイル緩和）を検証。
- `TimeReportControllerTest::rendersSummaryAndBudgetTabsPersistsFiltersAndExportsCsv` — `budget` タブで `listUsers` が未呼び出し（`never()`）であることを検証。
- `BackendApiClientTest::getMastersCachesResponseWithinTtl` — `getMasters` の TTL キャッシュ動作を検証。

## Local Verification

- Backend:
  - `Set-Location backend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 258 files clean
    - Checkstyle: `0 violations`（初回 `TimeReportService` の `switch` 式インデント違反および `GlobalSearchService` のローカル変数 `page` 衝突を修正後に全通過）
    - Tests: `Tests run: 122, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 5`（既存 Step 2 の `CT_CONSTRUCTOR_THROW` のみ、新規警告 0 件）
- Frontend:
  - `Set-Location frontend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 77 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 127, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 2`（既存 `HomeController` / `SearchFilterSessionStore` のみ、新規警告 0 件）

## Deviations from Assessment

- なし（アセスメントの推奨修正方針どおりに全 13 項目を適用）。

## Follow-ups

- `/speckit-bug-test slug=review-sec-perf-hardening` を実行し、最終検証レポート（`test.md`）を作成する。
- 本番デプロイ手順書（`docs/10_setup_manual.md`）に `SPRING_PROFILES_ACTIVE=prod` 時の必須シークレット（`JWT_SECRET` / `APP_CRYPTO_SECRET`）および `SESSION_COOKIE_SECURE=true` / `SESSION_TIMEOUT` 設定を追記することを推奨。
