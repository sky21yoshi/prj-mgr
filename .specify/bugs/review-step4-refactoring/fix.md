# Bug Fix: レビュー指摘対応 Step 4 中長期リファクタリング（ARCH-M1〜M5 / ARCH-L1）

- **Slug**: review-step4-refactoring
- **Fixed**: 2026-12-25
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

レビュー指摘 Step 4（`ARCH-M1`〜`ARCH-M5`、`ARCH-L1`）に基づき、既存 URL・REST API 契約・既存テストとの後方互換性を 100% 維持したまま、バックエンドの共通ロジック集約（閲覧可能プロジェクト解決、変更履歴差分記録、ステータス名定数、権限チェック重複解消、Javadoc 整合）と、フロントエンドの責務分離（HTTP 実行基盤、添付ファイルコントローラ、フィルタ解析、セッション保存順序修正、確認ダイアログの外部 JS 化によるインラインイベントハンドラ除去）を実施した。

## Changes

| File | Change | Notes |
|------|--------|-------|
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueStatusNames.java` | added | `ARCH-L1`: チケットステータス名定数（`NEW` / `IN_PROGRESS` / `COMPLETED` / `REJECTED`）を集約 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueJournalRecorder.java` | added | `ARCH-M3`: チケット変更履歴の差分記録・日付／数値フォーマット・空文字正規化ヘルパーを共通化 |
| `backend/src/main/java/org/parfait/prjmgr/backend/repository/ProjectRepository.java` | modified | `ARCH-M2`: `findByPublicProjectTrueOrderByIdAsc` / `findAccessibleProjects` を追加し、DB 側で公開・参加プロジェクトを直接取得 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/AuthorizationService.java` | modified | `ARCH-M2`: `findAccessibleProjects(Long)` / `findAccessibleProjectIds(Long)` を新設し閲覧可能プロジェクト解決を一元化 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectService.java` | modified | `ARCH-M2`: `AuthorizationService#findAccessibleProjects` へ委譲し `findAll()` 全件走査を除去 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/ActivityService.java` | modified | `ARCH-M2` / `ARCH-L1`: `AuthorizationService#findAccessibleProjectIds` へ委譲し、古い「4データソース／全4種別」Javadoc を最新仕様へ更新 |
| `backend/src/main/java/org/parfait/prjmgr/backend/controller/ActivityController.java` | modified | `ARCH-L1`: 古い「全4種別」Javadoc を最新仕様へ更新 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/GlobalSearchService.java` | modified | `ARCH-M2`: `AuthorizationService#findAccessibleProjectIds` へ委譲 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeReportService.java` | modified | `ARCH-M2`: `AuthorizationService#findAccessibleProjects` へ委譲 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/CalendarService.java` | modified | `ARCH-M2`: `AuthorizationService#findAccessibleProjectIds` へ委譲 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` | modified | `ARCH-M3`: 履歴差分記録・フォーマット処理を `IssueJournalRecorder` へ委譲 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` | modified | `ARCH-M3`: `formatDecimal` を `IssueJournalRecorder` へ委譲し、`try-catch` ベースの権限チェックを `authorizationService.hasProjectPermission` に統一 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueRollupService.java` | modified | `ARCH-L1`: ステータス名リテラルを `IssueStatusNames` 定数へ置換 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/GitHubWebhookService.java` | modified | `ARCH-L1`: ステータス名リテラルを `IssueStatusNames` 定数へ置換 |
| `backend/src/test/java/org/parfait/prjmgr/backend/service/IssueJournalRecorderTest.java` | added test | `ARCH-M3`: `recordDiff`・`formatDate`・`formatDecimal`・`normalizeBlankToNull`・`buildJournal` の単体テストを追加 |
| `backend/src/test/java/org/parfait/prjmgr/backend/service/ActivityServiceTest.java` | modified | `ARCH-M2`: `authorizationService.findAccessibleProjectIds` のモック設定へ更新 |
| `backend/src/test/java/org/parfait/prjmgr/backend/service/CalendarServiceTest.java` | modified | `ARCH-M2`: `authorizationService.findAccessibleProjectIds` のモック設定へ更新 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientExecutor.java` | added | `ARCH-M1`: `RestClient` 呼び出し・401→`UnauthorizedSessionException`・503→`BackendApiException`・`ErrorResponse` 解析を共通基盤として分離 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` | modified | `ARCH-M1`: 公開ファサードの互換性を維持しつつ実行・エラー処理を `RestClientExecutor` へ委譲 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueAttachmentController.java` | added | `ARCH-M1`: `IssueController` から添付ファイル関連 4 エンドポイント（`/issues/{id}/attachments/**`）およびリレー処理を分離 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` | modified | `ARCH-M1` / `ARCH-M4`: 添付ファイル処理を `IssueAttachmentController` へ移譲し、フィルタ解析を `IssueFilterParser` へ統一 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/web/IssueFilterParser.java` | added | `ARCH-M4`: 担当者フィルタ（`user:` / `group:` / `__UNASSIGNED__` / `__UNASSIGNED_GROUP__`）および正の `Long` 解析を共通化 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/NewsController.java` | modified | `ARCH-M4`: `listAll` でバックエンド API 成功後にのみ `SearchFilterSessionStore` へ保存するよう順序を修正 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/GlobalSearchController.java` | modified | `ARCH-M4`: `index` でバックエンド API 成功後にのみ `SearchFilterSessionStore` へ保存するよう順序を修正 |
| `frontend/src/main/resources/static/js/confirm-action.js` | added | `ARCH-M5`: `[data-confirm]` 属性を監視する委譲イベントリスナー（`submit` / `click`）を外部 JS として新設 |
| `frontend/src/main/resources/templates/fragments/layout.html` | modified | `ARCH-M5`: 共通レイアウトで `/js/confirm-action.js` を `defer` 読み込み |
| `frontend/src/main/resources/templates/admin/groups.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/admin/holidays.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/admin/users.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/issue-templates/list.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/issues/detail.html` | modified | `ARCH-M5`: インライン `onclick` / `onsubmit` の `confirm(...)` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/news/detail.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/projects/detail.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/projects/repository.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/time-entries/list.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/wiki/detail.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/main/resources/templates/wiki/revisions.html` | modified | `ARCH-M5`: インライン `onsubmit="return confirm(...)"` を `data-confirm` へ置換 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueAttachmentFrontendTest.java` | modified | `ARCH-M1`: `@WebMvcTest({IssueController.class, IssueAttachmentController.class})` へ更新 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/web/IssueFilterParserTest.java` | added test | `ARCH-M4`: `parseAssigneeFilter` および `parsePositiveLong` の境界値・異常系を含む単体テストを追加 |

## Diff Highlights (optional)

- **閲覧可能プロジェクト解決の一元化（`AuthorizationService` / `ProjectRepository`）**:
  - 5 サービスに散在していた `projectRepository.findAll()`＋メモリフィルタを廃止し、`AuthorizationService#findAccessibleProjects(Long)` / `findAccessibleProjectIds(Long)` 経由で DB クエリにより直接取得するよう統一。
- **HTTP 実行基盤の分離（`RestClientExecutor` / `BackendApiClient`）**:
  - `BackendApiClient` の公開メソッドシグネチャを維持したまま、`RestClient` 呼び出し・認証切れ（401）・通信障害（503）・エラー JSON 解析を `RestClientExecutor` へ抽出。
- **確認ダイアログの外部 JS 化（`confirm-action.js`）**:
  - 11 テンプレート全 16 箇所のインライン `onclick`/`onsubmit="return confirm(...)"` を `data-confirm="..."` に置換し、`layout.html` から読み込む `/js/confirm-action.js` の委譲リスナーで一括処理。

## Tests Added or Updated

- `backend/src/test/java/org/parfait/prjmgr/backend/service/IssueJournalRecorderTest.java` — 変更差分の記録・同一値スキップ・空文字正規化・日付／小数フォーマット・`IssueJournal` 生成を検証
- `backend/src/test/java/org/parfait/prjmgr/backend/service/ActivityServiceTest.java` — `AuthorizationService#findAccessibleProjectIds` 委譲後の動作を検証
- `backend/src/test/java/org/parfait/prjmgr/backend/service/CalendarServiceTest.java` — `AuthorizationService#findAccessibleProjectIds` 委譲後の動作を検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/web/IssueFilterParserTest.java` — `user:<id>` / `group:<id>` / `__UNASSIGNED__` / `__UNASSIGNED_GROUP__` / 不正値・空白の解析、および `parsePositiveLong` を検証
- `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueAttachmentFrontendTest.java` — `IssueAttachmentController` 分離後も既存の添付ファイル取得・アップロード・削除ルートが同一に動作することを検証

## Local Verification

- Commands run:
  - Backend: `Set-Location backend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check clean test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 254 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 118, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 5`（Step 2 由来の既存 `CT_CONSTRUCTOR_THROW` のみ、新規警告 0）
  - Frontend: `Set-Location frontend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 77 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 125, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 2`（既存 `HomeController` / `SearchFilterSessionStore` のみ、新規警告 0）
- Manual checks:
  - `git status --short` にて変更対象ファイルがすべて Step 4 のスコープ内であることを確認済み。

## Deviations from Assessment

- **`ARCH-M1` の段階的分割**: 30 件以上の `@MockitoBean BackendApiClient` 既存テストや複数コントローラとの後方互換性を崩さないため、`BackendApiClient` はファサードとして維持しつつ HTTP 実行・エラー変換基盤を `RestClientExecutor` へ抽出する段階的分割とした。また `IssueController` からは独立性の高い添付ファイル 4 エンドポイントを `IssueAttachmentController` へ抽出した。
- **`ARCH-M4` / `ARCH-M5` のスコープ調整**:
  - `ARCH-M4` では影響と重複の大きい担当者フィルタ解析（`IssueFilterParser`）および `NewsController` / `GlobalSearchController` のセッション保存順序修正を優先適用した。
  - `ARCH-M5` では CSP 導入の最大の障壁となる全 11 テンプレート・16 箇所のインライン `onclick`/`onsubmit` 確認ダイアログを外部 JS（`confirm-action.js` + `data-confirm`）へ移行した。各画面固有の `<style>` / `<script>` ブロック（約 28 箇所）の完全外出しおよび `Content-Security-Policy` ヘッダー有効化は、視覚回帰テストを伴う別フェーズとして切り出している。

## Follow-ups

- `/speckit-bug-test slug=review-step4-refactoring` を実行して回帰検証・受入確認を実施する。
- 次フェーズで `BackendApiClient` のドメイン別クライアント分割、および残存する画面固有 `<style>` / `<script>` の外部ファイル化＋CSP ヘッダー段階導入を検討する。
