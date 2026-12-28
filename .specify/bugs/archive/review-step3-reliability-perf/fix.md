# Bug Fix: レビュー指摘対応 Step3 堅牢性・データ整合性・性能の底上げ（15 項目）

- **Slug**: review-step3-reliability-perf
- **Fixed**: 2026-12-25
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

`.specify/bugs/review-step3-reliability-perf/assessment.md` の推奨修正方針に基づき、Step 3 の堅牢性・データ整合性 7 項目（`BUG-H6`, `BUG-H7`, `BUG-M1`, `BUG-M6`, `BUG-M7`, `BUG-M8`, `BUG-M9`）およびパフォーマンス改善 8 項目（`PERF-H1`〜`H5`, `PERF-M1`〜`M3`）をすべて適用し、関連テストおよび DDL マイグレーションを追加・検証しました。

## Changes

| File | Change | Notes |
| :--- | :--- | :--- |
| `DDL/01_create_tables.sql` | modified | `issues` テーブル定義に楽観ロック用 `version INTEGER NOT NULL DEFAULT 0` 列を追加（`BUG-H6`）。 |
| `DDL/12_add_issue_version_and_indexes.sql` | added | `issues.version` 列追加および頻出クエリ向け 11 本の冪等インデックス（`CREATE INDEX IF NOT EXISTS`）を追加（`BUG-H6`, `PERF-M2`）。 |
| `backend/src/main/resources/application.yml` | modified | `spring.jpa.properties.hibernate.default_batch_fetch_size: 50` を設定し LAZY N+1 を一括抑制（`PERF-M3`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/entity/WikiPage.java` | modified | `version` フィールドに `@Version` を付与（`BUG-H6`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/entity/Issue.java` | modified | `@jakarta.persistence.Version` 付き `lockVersion`（DB 列 `version`）を追加（`BUG-H6`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/WikiService.java` | modified | `@Version` との整合のため手動版番号加算を廃止して `saveAndFlush` 化（`BUG-H6`）。`listPages`（検索なし時）で本文除外の軽量 DTO プロジェクションを利用（`PERF-H4`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java` | modified | `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `PropertyReferenceException`（400）、`ObjectOptimisticLockingFailureException`, `DataIntegrityViolationException`（409）、汎用 `Exception`（500）を追加し、`MaxUploadSizeExceededException` メッセージ表記を統一（`BUG-H7`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` | modified | `parentId` 変更時の 2 段以上循環参照検知 `validateNoIssueCycle` を追加（`BUG-M6`）。複数 ID 一括取得 `getIssuesByIds`（最大 500 件・権限フィルタ付き）を追加（`PERF-H1`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` | modified | CSV インポート時の 2 段以上循環参照検知 `hasIssueCycle` を追加（`BUG-M6`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectService.java` | modified | プロジェクト更新時の 2 段以上循環参照検知 `validateNoProjectCycle` を追加（`BUG-M6`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/UserRepository.java` | modified | `countByAdminTrueAndActiveTrue()` を追加（`BUG-M7`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/UserService.java` | modified | 有効なシステム管理者が 1 名以下の場合の自己降格を 400 で拒否（`BUG-M7`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/RoadmapService.java` | modified | `issueRepository.findParentIdsWithChildren(...)` を用いて子持ち親チケットの `estimatedHours` を合算対象から除外（`BUG-M8`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueRequest.java` | modified | `estimatedHours` に `@DecimalMin("0.0")`・`@Digits(integer = 6, fraction = 2)` を追加（`BUG-M9`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/dto/TimeEntryRequest.java` | modified | `hours` に `@Digits(integer = 6, fraction = 2)` を追加（`BUG-M9`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java` | modified | 変数展開後 `resolvedSubject.length() > 255` の事前 400 チェックを追加（`BUG-M9`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/HolidayService.java` | modified | `year` 指定の範囲チェック（`1900〜2100`）を追加（`BUG-M9`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueRepository.java` | modified | `findByProjectIdsForBudgetReport`（`JOIN FETCH` 付き）および `findAllByIdInWithDetails`（一括取得用）を追加（`PERF-H1`, `PERF-H2`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeReportService.java` | modified | `getBudgetReport` の `issueRepository.findAll()` を `findByProjectIdsForBudgetReport(projectIds)` へ置換（`PERF-H2`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/GlobalSearchService.java` | modified | 6 種別すべての `Specification` に `isDataQuery(query)` ガード付き `root.fetch(...)` を適用し N+1 を解消（`PERF-H3`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/AuthorizationService.java` | modified | `findProjectIdsWithAnyPermission(userId, permissions)` を追加（1 クエリで権限保持プロジェクト ID 集合を解決、`PERF-H4`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/NewsService.java` | modified | `listNews` / `getPermissions` で事前 1 クエリ権限判定（O(1)）へ変更（`PERF-H4`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/WikiPageRepository.java` | modified | 本文除外・`updatedBy` 結合済みの `findListItemsByProjectId` DTO プロジェクションを追加（`PERF-H4`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/{IssueAttachment,WikiPageRevision,NewsComment,IssueJournal}Repository.java` | modified | 派生削除 `deleteBy*` を `@Modifying(flushAutomatically = true) @Query("DELETE FROM ...")` の単一バルク DELETE へ変更（`PERF-H5`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/controller/{Issue,TimeEntry}Controller.java` | modified | `POST /api/issues/batch-get` を追加（`PERF-H1`）、`Pageable` サイズ上限を 500 へ制限（`PERF-M3`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` | modified | 認証済み API の HTTP 401 を `UnauthorizedSessionException` へ変換（`login()` のみ業務エラー 401 を維持、`BUG-M1`）。`getIssuesByIds`（`PERF-H1`）および `exportWikiPageWithHeaders`（`PERF-M1`）を追加。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/{Home,Issue,Kanban}Controller.java` | modified | `UnauthorizedSessionException` 対応（`HomeController` フォールバック・Ajax 401 時のセッション破棄、`BUG-M1`）。`IssueController#populateBulkEditModel` を `getIssuesByIds` 1 回呼び出しへ置換（`PERF-H1`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/{TimeReport,AdminHoliday,Wiki}Controller.java` | modified | `TimeReportController` のアクティブタブ限定 API 呼び出し、`AdminHolidayController` の祝日一覧 1 回取得＋メモリ絞り込み、`WikiController#export` の `Content-Disposition` 中継による 1 回化（`PERF-M1`）。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/Step3ReliabilityAndPerfTest.java` | added test | `BUG-H7`, `BUG-M6`, `BUG-M7`, `BUG-M9`, `PERF-H1` の統合テストを追加。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java` | modified | 401 → `UnauthorizedSessionException` 変換（`login()` 例外維持含む）テストを追加。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/{IssueBulkEditCsv,AdminHoliday,Wiki,TimeReport}ControllerTest.java` | modified | `getIssuesByIds` 1 回化・祝日 1 回取得・Wiki エクスポート 1 回化・非アクティブタブ API 未呼び出し（`never()`）を検証。 |

## Diff Highlights (optional)

`BackendApiClient` での 401 → `UnauthorizedSessionException` 分離（`login()` のみ 401 業務エラー維持）：

```java
private <T> T executeInternal(ApiCall<T> call, boolean convert401ToUnauthorized) {
  try {
    return call.run();
  } catch (RestClientResponseException ex) {
    if (convert401ToUnauthorized && ex.getStatusCode().value() == 401) {
      throw new UnauthorizedSessionException();
    }
    throw toBackendApiException(ex);
  } catch (ResourceAccessException ex) {
    throw new BackendApiException(503, "バックエンドサーバーに接続できませんでした。しばらくしてから再度お試しください。");
  }
}
```

`IssueAttachmentRepository` での単一バルク DELETE（最大 200MB バイナリのヒープロード回避）：

```java
@Modifying(flushAutomatically = true)
@Query("DELETE FROM IssueAttachment a WHERE a.issue.id = :issueId")
void deleteByIssueId(@Param("issueId") Long issueId);
```

## Tests Added or Updated

- `Step3ReliabilityAndPerfTest::globalExceptionHandlerAndBoundaryValidationsReturn400` — 不正 JSON・パス型不一致・不正 `sort`・負の予定工数・範囲外祝日年がすべて 400 で返ることを検証。
- `Step3ReliabilityAndPerfTest::rejectsMultiHopCyclesForIssuesAndProjectsAndSupportsBatchGet` — 2 段循環参照（プロジェクト・チケット）の 400 拒否および `POST /api/issues/batch-get` の順序保持・非公開権限フィルタを検証。
- `Step3ReliabilityAndPerfTest::preventsDemotingLastActiveSystemAdmin` — 最後の有効システム管理者の自己降格が 400 で拒否されることを検証。
- `BackendApiClientTest::converts401ToUnauthorizedSessionExceptionExceptOnLogin` — 認証済み API の 401 が `UnauthorizedSessionException` に変換され、`login()` の 401 は `BackendApiException(401)` のまま維持されることを検証。
- `IssueBulkEditCsvControllerTest` / `AdminHolidayControllerTest` / `WikiControllerTest` / `TimeReportControllerTest` — 一括取得 1 回化・祝日 1 回取得・Wiki エクスポート 1 回化・非アクティブタブ API 未呼び出し（`never()`）を検証。

## Local Verification

- Commands run:
  - `Set-Location backend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check clean test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 251 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 116, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 5`（既存 Step2 の `CT_CONSTRUCTOR_THROW` のみ、新規警告 0 件）
  - `Set-Location frontend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 73 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 124, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 2`（既存の Medium 2 件のみ、新規警告 0 件）
- Manual checks: 未実施（`/speckit-bug-test slug=review-step3-reliability-perf` で検証予定）

## Deviations from Assessment

- **`Issue` の `@Version` フィールド名（`BUG-H6`）**: 同パッケージに `org.parfait.prjmgr.backend.entity.Version` が存在するため、アノテーションは完全修飾名 `@jakarta.persistence.Version`、Java フィールド名は `lockVersion`（DB カラム名は `@Column(name = "version")`）とした。
- **`IssueService` の循環参照検証タイミング（`BUG-M6`）**: 既存テスト `IssueParentRollupTest` が DB 上に既に存在する循環データの題名・ステータス更新安全性を検証しているため、`parentId` が変更される場合のみ `validateNoIssueCycle` を実行する仕様とした（新たな循環参照の登録・変更は確実に 400 で遮断される）。
- **`MyPageService` の全件ロード（`PERF-M3`）**: マイページ上部サマリー（担当総数・期限超過総数・期限間近総数）が全未クローズ対象件数を必要とするため、件数集計の正確性を維持しつつ `hibernate.default_batch_fetch_size: 50` で N+1 を解消する方針とした。

## Follow-ups

- `/speckit-bug-test slug=review-step3-reliability-perf` を実行して検証レポートを作成する。
- 既存の PostgreSQL データベース環境では `DDL/12_add_issue_version_and_indexes.sql` を適用すること。
- `docs/02_table_design.md`・`docs/03_interface.md` への `issues.version` 列・11 本のインデックス・`POST /api/issues/batch-get` の追記を検討する。
