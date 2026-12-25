---
description: "工数集計・予実レポートの実装（032-time-report）タスクリスト"
---

# Tasks: 工数集計・予実レポートの実装

**Input**: Design documents from `/specs/032-time-report/`
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/time-report-api.md`, `quickstart.md`

**Tests**: 本リポジトリの憲法（Constitution III）に基づき、Backend 統合テスト・Frontend MockMvc テスト・CSV エクスポータ単体テストを含めます。

**Organization**: ユーザーストーリー単位（P1 → P2 → P3）で独立実装・独立検証できるよう構成しています（DDL 変更なし）。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）
- すべてのタスクに対象ファイルパスを明記

---

## Phase 1: Foundational (DTO・検索条件キー・API クライアント基盤)

**Purpose**: 全ユーザーストーリーで共通利用する Backend/Frontend DTO、セッション検索条件キー、および Frontend API クライアントを整備する

**⚠️ CRITICAL**: Phase 1 完了後にユーザーストーリー実装（Phase 2〜4）を開始する

- [X] T001 [P] Backend 工数レポート DTO 群（`TimeReportBreakdownRow`［`data-model.md` の `TimeReportBreakdownRow.ratioPercent` 準拠］、`TimeReportPeriodRow`、`TimeReportSummaryResponse`［`data-model.md` の `TimeReportSummaryResponse.fromDate`, `TimeReportSummaryResponse.toDate`, `TimeReportSummaryResponse.groupBy`, `TimeReportSummaryResponse.granularity`, `TimeReportSummaryResponse.totalHours`, `TimeReportSummaryResponse.totalEntries` 準拠］、`TimeBudgetProjectRow`［`data-model.md` の `TimeBudgetProjectRow.consumptionRate`, `TimeBudgetProjectRow.overrun` 準拠］、`TimeBudgetIssueRow`［`data-model.md` の `TimeBudgetIssueRow.consumptionRate`, `TimeBudgetIssueRow.overrun`, `TimeBudgetIssueRow.hasChildren` 準拠］、`TimeBudgetReportResponse`［`data-model.md` の `TimeBudgetReportResponse.totalEstimatedHours`, `TimeBudgetReportResponse.totalActualHours`, `TimeBudgetReportResponse.unassignedIssueActualHours`, `TimeBudgetReportResponse.totalVarianceHours`, `TimeBudgetReportResponse.totalConsumptionRate`, `TimeBudgetReportResponse.overrunIssueCount` 準拠］）を作成する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/TimeReportBreakdownRow.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/TimeReportPeriodRow.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/TimeReportSummaryResponse.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/TimeBudgetProjectRow.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/TimeBudgetIssueRow.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/TimeBudgetReportResponse.java`
- [X] T002 [P] Frontend `ApiDtos` へ工数レポート DTO 群（`TimeReportBreakdownRowDto`, `TimeReportPeriodRowDto`, `TimeReportSummaryDto`, `TimeBudgetProjectRowDto`, `TimeBudgetIssueRowDto`, `TimeBudgetReportDto`）を追加する（`data-model.md` セクション 2 準拠） in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [X] T003 [P] `SearchFilterSessionStore` へ工数レポート画面用キー `SCREEN_TIME_REPORT = "time-report"` を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/web/SearchFilterSessionStore.java`
- [X] T004 Frontend `BackendApiClient` へ `getTimeReportSummary(...)` および `getTimeBudgetReport(...)` を追加する（`contracts/time-report-api.md` セクション 1 準拠、depends on T002） in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: DTO・検索条件キー・API 通信基盤が整い、各ユーザーストーリーの実装を開始可能

---

## Phase 2: User Story 1 - 多軸の工数集計と期間推移の確認 (Priority: P1) 🎯 MVP

**Goal**: プロジェクト・作業者・作業分類・期間（既定 JST 当月月初〜月末＋クイック切替）で絞り込み、4 集計軸（プロジェクト／ユーザー／作業分類／トラッカー）と 3 期間粒度（月次／週次／日次）の集計・視覚バー表示を提供する

**Independent Test**: 複数プロジェクト・ユーザー・作業分類・月の工数データに対して各集計軸と期間粒度を切り替え、合計時間・件数・構成比が登録データと完全一致することを単独検証できる

### Implementation for User Story 1

- [X] T005 [US1] Backend `TimeReportService` に多軸集計・期間推移メソッド `getSummary(userId, projectId, targetUserId, activityName, from, to, groupBy, granularity)` を実装する（閲覧可能プロジェクト事前解決・非公開直接指定 403・期間逆転補正・JST 当月月初〜月末既定・4 集計軸［チケット未紐付けは「チケット未指定」］・3 期間粒度・不正値フォールバック、`data-model.md` セクション 3 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeReportService.java`
- [X] T006 [US1] Backend `TimeReportController` に `GET /api/time-entries/report/summary` を実装する（`contracts/time-report-api.md` セクション 1.1 準拠、depends on T005） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/TimeReportController.java`
- [X] T007 [US1] Frontend `TimeReportController`（`GET /time-entries/report` の多軸集計タブ・クイック期間リンク・セッション検索条件保存／復元／リセット）および `templates/time-entries/report.html`（多軸集計・期間推移セクション＋視覚バー）を作成し、`templates/time-entries/index.html` へ「工数レポート」導線ボタンを追加する（depends on T003, T004） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeReportController.java`, `frontend/src/main/resources/templates/time-entries/report.html`, `frontend/src/main/resources/templates/time-entries/index.html`

**Checkpoint**: User Story 1（MVP：多軸工数集計・期間推移・クイック期間切替）が動作可能

---

## Phase 3: User Story 2 - 予定工数と実績工数の予実比較レポート (Priority: P2)

**Goal**: チケット単位・プロジェクト単位の予定工数 vs 累計実績工数・差異・消化率（%）・超過強調・超過のみフィルタ、および親子チケット予定工数の二重計上防止を提供する

**Independent Test**: 超過・未超過・予定工数未設定・親子チケットを含むデータで予実比較テーブルを検証し、二重計上 0 件・ゼロ除算回避・超過フィルタ動作を単独検証できる

### Implementation for User Story 2

- [X] T008 [US2] Backend `TimeReportService` に予実比較メソッド `getBudgetReport(userId, projectId, versionId, overrunOnly, includeClosed)` を実装する（チケット単位累計実績集計・`parentIdsWithChildren` による親子予定工数二重計上防止・ゼロ除算回避・チケット未紐付け実績計上・超過優先ソート、`research.md` セクション 2・`data-model.md` セクション 3 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeReportService.java`
- [X] T009 [US2] Backend `TimeReportController` に `GET /api/time-entries/report/budget` を追加する（`contracts/time-report-api.md` セクション 1.2 準拠、depends on T008） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/TimeReportController.java`
- [X] T010 [US2] Frontend `TimeReportController` および `templates/time-entries/report.html` に「予実比較」タブ（プロジェクト別サマリー・チケット別明細・超過強調表示・超過のみ／クローズ含む／バージョン絞り込み・累計実績注記）を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeReportController.java`, `frontend/src/main/resources/templates/time-entries/report.html`

**Checkpoint**: User Story 1 + User Story 2（多軸集計＋予実比較レポート）が動作可能

---

## Phase 4: User Story 3 - レポート CSV エクスポート・権限制御・検索条件保持 (Priority: P3)

**Goal**: 集計 CSV・予実 CSV の UTF-8 BOM 付きダウンロード（数式インジェクション対策込み）を実装し、権限制御・二重計上防止・検索条件保持を含む全機能を自動テストで完全検証する

**Independent Test**: 集計 CSV／予実 CSV 出力・非公開プロジェクト分離・数式無害化・セッション検索条件復元とリセットを自動テストで検証できる

### Implementation for User Story 3

- [X] T011 [P] [US3] Frontend `TimeReportCsvExporter` を作成し、UTF-8 BOM 付き・RFC 4180 エスケープ・数式インジェクション無害化付きの「集計CSV」および「予実CSV」生成メソッドを実装する（`research.md` セクション 4 準拠） in `frontend/src/main/java/org/parfait/prjmgr/frontend/service/TimeReportCsvExporter.java`
- [X] T012 [US3] Frontend `TimeReportController` へ `GET /time-entries/report/export-summary` および `GET /time-entries/report/export-budget` を追加し、`templates/time-entries/report.html` に「集計CSV」「予実CSV」ダウンロードボタンを連携する（depends on T011） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeReportController.java`, `frontend/src/main/resources/templates/time-entries/report.html`

### Tests for User Stories 1–3

- [X] T013 [P] [US3] Backend 統合テスト `TimeReportIntegrationTest`（4 集計軸・3 期間粒度・期間逆転補正・チケット未紐付け工数・予実比較［超過／未設定ゼロ除算回避／超過のみフィルタ／親子チケット二重計上防止］・非公開 PJ 隔離＆直接指定 403・未認証 401）を作成する in `backend/src/test/java/org/parfait/prjmgr/backend/TimeReportIntegrationTest.java`
- [X] T014 [P] [US3] Frontend 単体テスト `TimeReportCsvExporterTest`（BOM・日本語列・数式インジェクション無害化・負数値維持）および MockMvc テスト `TimeReportControllerTest`（多軸集計タブ・予実比較タブ・検索条件保存／復元／リセット・集計CSV／予実CSV ダウンロード）を作成する in `frontend/src/test/java/org/parfait/prjmgr/frontend/service/TimeReportCsvExporterTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/TimeReportControllerTest.java`

**Checkpoint**: 全ユーザーストーリー（US1〜US3）の動作およびセキュリティ境界が自動テストで検証済み

---

## Phase 5: Polish & Cross-Cutting Concerns (ドキュメント同期・品質ゲート)

**Purpose**: 設計ドキュメント一式を同期し、Backend・Frontend 両モジュールのテスト・Checkstyle・Spotless 品質ゲートを通過させる

- [X] T015 [P] API 仕様書・画面レイアウト定義書・画面詳細設計書（目次・工数管理・新規 SCR-27）・利用マニュアルを更新する in `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/README.md`, `docs/screens/SCR-27_time_report.md`, `docs/11_use_manual.md`
- [X] T016 Backend・Frontend 両モジュールで `mvn spotless:apply test checkstyle:check spotless:check` を実行し、全テスト合格・Checkstyle 違反 0 件・Spotless 準拠を確認する（`quickstart.md` 検証） in `backend/pom.xml`, `frontend/pom.xml`

---

## Dependencies & Execution Order

- **Phase 1 (Foundational)**: T001・T002・T003 並列可 → T004
- **Phase 2 (US1 - P1 MVP)**: Phase 1 後（Backend T005→T006、Frontend T007）
- **Phase 3 (US2 - P2)**: Phase 2 後（Backend T008→T009、Frontend T010）
- **Phase 4 (US3 - P3)**: Phase 3 後（実装 T011→T012、テスト T013・T014 並列可）
- **Phase 5 (Polish)**: Phase 4 後（T015 → T016）

## Implementation Strategy

- **MVP First**: Phase 1〜2（T001〜T007）完了時点で多軸集計・期間推移・クイック期間切替が単独動作可能。
- **Incremental Delivery**: Phase 3（予実比較・二重計上防止）→ Phase 4（CSV 出力・全テスト）→ Phase 5（設計書同期・品質ゲート）の順に段階的に仕上げる。
