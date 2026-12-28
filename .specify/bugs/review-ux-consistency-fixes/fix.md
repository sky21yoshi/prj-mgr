# Bug Fix: 既存機能の「決定的な穴」と整合性バグ修正（BUG-H1, BUG-M2〜M8）

- **Slug**: review-ux-consistency-fixes
- **Fixed**: 2026-12-28
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

既存機能で欠落していた工数一覧のページング・編集 UI（`BUG-M7`）およびマイルストーン（バージョン）編集・完了／ロック UI（`BUG-M8`）を追加し、Wiki 復元およびチケット更新の楽観ロック整合性（`BUG-H1`）、フォーム送信エラー時の入力値保持統一（`BUG-M4`）、工数レポートのタブ別セッションキー分離（`BUG-M5`）、予定工数バリデーション・DB CHECK 制約統一（`BUG-M2`）、CSV 同一バッチ相互循環検知（`BUG-M3`）、フィルタ分断時の親予定工数過小計上修正（`BUG-M6`）の計 8 項目を一括適用しました。

## Changes

| File | Change | Notes |
|------|--------|-------|
| `DDL/01_create_tables.sql` | modified | `issues.estimated_hours` に `CHECK (estimated_hours >= 0)` を追加（`BUG-M2`） |
| `DDL/13_add_issue_estimated_hours_check.sql` | added | 既存 DB 向けの冪等な非負 `CHECK` 制約追加スクリプト（`BUG-M2`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/entity/Issue.java` | modified | `getLockVersion()` / `setLockVersion(int)` を追加（`BUG-H1`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueRequest.java` | modified | `Integer lockVersion` 追加・既存コンストラクタ互換維持（`BUG-H1`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueResponse.java` | modified | `int lockVersion` をレスポンスへ追加（`BUG-H1`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/dto/BulkIssueItemOverride.java` | modified | `estimatedHours` に `@DecimalMin("0.0")`・`@Digits(integer=6, fraction=2)` 追加（`BUG-M2`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueBulkEditRequest.java` | modified | `estimatedHours` に `@Digits(integer=6, fraction=2)` 追加（`BUG-M2`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueTemplateItemRequest.java` | modified | `estimatedHours` に `@Digits(integer=6, fraction=2)` 追加（`BUG-M2`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/controller/WikiController.java` | modified | `restoreRevision` に `@RequestParam(required = false) Integer expectedVersion` 追加（`BUG-H1`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/WikiService.java` | modified | `restoreRevision` で `expectedVersion` 検証と同一内容時の `unchanged=true` 返却を実装（`BUG-H1`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` | modified | `updateIssue` で `lockVersion` 不一致時に `ConflictException` (409) を送出（`BUG-H1`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java` | modified | 解決済み `estimatedHours` の負値および整数部 6 桁・小数部 2 桁超過チェックを追加（`BUG-M2`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` | modified | `plannedParentById` 合成グラフによる同一バッチ相互循環検知（`BUG-M3`）と予定工数桁数チェック（`BUG-M2`）を追加 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeReportService.java` | modified | `getBudgetReport` でフィルタ通過後集合から `parentIdsWithChildren` を構築し過小計上を解消（`BUG-M6`） |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/RoadmapService.java` | modified | `buildVersionItem` 内で同一バージョン内非却下チケット集合から `parentIdsInVersion` を構築（`BUG-M6`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` | modified | `IssueDto` / `IssueRequest` に `lockVersion` 追加（既存互換コンストラクタ維持）（`BUG-H1`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` | modified | `updateTimeEntry` / `updateVersion` 追加、`restoreWikiRevision` に `expectedVersion` 引数追加（`BUG-M7`, `BUG-M8`, `BUG-H1`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/web/SearchFilterSessionStore.java` | modified | `SCREEN_TIME_REPORT_SUMMARY` / `SCREEN_TIME_REPORT_BUDGET` 定数追加（`BUG-M5`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeEntryController.java` | modified | `POST /time-entries/{id}/edit` 追加（`BUG-M7`）、作成エラー時の入力値フラッシュ保持（`BUG-M4`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProjectController.java` | modified | `POST /projects/{id}/versions/{versionId}/edit` 追加（`BUG-M8`）、作成・更新エラー時の入力値保持再描画（`BUG-M4`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/WikiController.java` | modified | 作成・更新エラー時の入力値保持再描画（`BUG-M4`）、復元時 `expectedVersion` 連携および `unchanged` 応答対応（`BUG-H1`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` | modified | `lockVersion` 受け渡し（`BUG-H1`）、作成・更新エラー時の入力値保持再描画（`BUG-M4`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueTemplateController.java` | modified | 作成・更新エラー時に送信値を保持した一時 DTO でフォーム再描画（`BUG-M4`） |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeReportController.java` | modified | `summary` / `budget` タブ別セッション保存キー分離と `fromDate`/`toDate` フォールバック修正（`BUG-M5`） |
| `frontend/src/main/resources/templates/time-entries/list.html` | modified | ページング UI・行単位インライン編集フォーム・`min="0.01"`・エラー時入力値復元を追加（`BUG-M7`, `BUG-M4`） |
| `frontend/src/main/resources/templates/projects/detail.html` | modified | バージョン一覧に編集・状態変更（`OPEN`/`LOCKED`/`CLOSED`）インラインフォームを追加（`BUG-M8`） |
| `frontend/src/main/resources/templates/issues/form.html` | modified | `lockVersion` hidden 項目と `notes` エラー時保持を追加（`BUG-H1`, `BUG-M4`） |
| `frontend/src/main/resources/templates/wiki/revisions.html` | modified | 復元フォーム 2 箇所へ `expectedVersion` hidden 項目を追加（`BUG-H1`） |
| `frontend/src/main/resources/templates/wiki/form.html` | modified | `changeComment` のエラー時入力値保持を追加（`BUG-M4`） |
| `frontend/src/main/resources/templates/time-entries/report.html` | modified | タブ切替リンクを `?tab=summary` / `?tab=budget` へ簡素化しタブ別セッション復元を有効化（`BUG-M5`） |
| `backend/src/test/java/org/parfait/prjmgr/backend/UxConsistencyFixesTest.java` | added test | `BUG-H1`, `BUG-M2`, `BUG-M3`, `BUG-M6` の統合テスト追加 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/UxConsistencyFrontendTest.java` | added test | `BUG-M7`, `BUG-M8`, `BUG-H1`, `BUG-M4` の MockMvc テスト追加 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/WikiControllerTest.java` | updated test | 409 競合時の `wiki/form` 再描画・入力保持および `expectedVersion` 付き復元を検証 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/TimeReportControllerTest.java` | updated test | `summary` / `budget` タブ切替時の独立セッション復元（`BUG-M5`）を検証 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueUnifiedAssigneeControllerTest.java` | updated test | チケット作成エラー時の `issues/form` 再描画・入力保持（`BUG-M4`）に合わせてアサーション更新 |

## Tests Added or Updated

- `backend/src/test/java/org/parfait/prjmgr/backend/UxConsistencyFixesTest.java::wikiRestoreHandlesSameContentAndExpectedVersionConflictAndIssueEnforcesLockVersion` — Wiki 同一内容復元 200 (`unchanged=true`)・`expectedVersion` 不一致 409、およびチケット `lockVersion` 不一致 409 を検証
- `backend/src/test/java/org/parfait/prjmgr/backend/UxConsistencyFixesTest.java::rejectsNegativeAndOverflowEstimatedHoursAndSameBatchCsvMutualCycle` — 一括起票の負工数・桁数超過 400、CSV 桁数超過 400、CSV 同一バッチ相互循環 400 を検証
- `backend/src/test/java/org/parfait/prjmgr/backend/UxConsistencyFixesTest.java::countsParentEstimatedHoursWhenChildIsInDifferentVersion` — 親子別バージョン分断時に予実比較・ロードマップで親予定工数が過小計上されないことを検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/UxConsistencyFrontendTest.java::timeEntriesRenderPaginationMinHoursAndEditFormAndSubmitUpdate` — 工数一覧のページング・`min="0.01"`・編集フォーム表示および更新送信を検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/UxConsistencyFrontendTest.java::projectDetailRendersVersionEditControlsAndSubmitsVersionUpdate` — プロジェクト詳細のバージョン編集／状態変更 UI と更新送信を検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/UxConsistencyFrontendTest.java::issueEditFormIncludesLockVersionAndPreservesInputOnConflictError` — チケット編集フォームの `lockVersion` 出力と 409 エラー時入力保持を検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/WikiControllerTest.java::handlesCreateUpdateUnchangedConflictRevisionsDiffRestoreDeleteAndExport` — Wiki 409 競合時の入力保持再描画と `expectedVersion` 付き復元を検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/TimeReportControllerTest.java::rendersSummaryAndBudgetTabsPersistsFiltersAndExportsCsv` — 工数レポートのタブ別セッション保存キー分離を検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueUnifiedAssigneeControllerTest.java::createIssueParsesGroupSelectionAndRejectsInvalidFormat` — チケット作成エラー時のフォーム再描画・入力保持を検証

## Local Verification

- Backend: `mvn spotless:apply; mvn spotless:check checkstyle:check test spotbugs:check` → **BUILD SUCCESS**（Spotless 0 violations, Checkstyle 0 violations, Tests 125/125 passed, SpotBugs 既存 5 件のみ・新規 0）
- Frontend: `mvn spotless:apply; mvn spotless:check checkstyle:check test spotbugs:check` → **BUILD SUCCESS**（Spotless 0 violations, Checkstyle 0 violations, Tests 130/130 passed, SpotBugs 既存 2 件のみ・新規 0）

## Deviations from Assessment

- `TimeEntryController#create` のエラー時入力値保持（`BUG-M4`）は、一覧画面下部に新規登録フォームが同居する構成のため、`redirect:/time-entries` の PRG フローを維持しつつフラッシュ属性（`draftProjectId`, `draftIssueId`, `draftActivityName`, `draftSpentOn`, `draftHours`, `draftComments`）で入力値を復元する方式としました。
- `IssueUnifiedAssigneeControllerTest` の既存エラーケースアサーションを `BUG-M4` のフォーム再描画仕様（`3xx` → `200` + `issues/form`）に合わせて更新しました。

## Follow-ups

- `/speckit-bug-test slug=review-ux-consistency-fixes` を実行して修正内容の最終検証レポート（`test.md`）を作成する。
- 既存 PostgreSQL 環境へ適用する場合は `DDL/13_add_issue_estimated_hours_check.sql` を実行する。
- 画面仕様書（`docs/screens/SCR-*.md` 等）および `docs/98_review_result.md` / `docs/99_implement.md` への反映はテスト検証後に同期する。
