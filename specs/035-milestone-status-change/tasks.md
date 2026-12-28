---
description: "マイルストーンのステータス変更機能（035-milestone-status-change）の実装タスク一覧"
---

# Tasks: マイルストーンのステータス変更機能

**Input**: Design documents from `/specs/035-milestone-status-change/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/milestone-status-api.md`, `quickstart.md`

**Tests**: プロジェクト憲法（III. テスト・品質ゲートの遵守）に従い、Backend 統合テストおよび Frontend MockMvc テストを Phase 6 で作成・実行します。

**Organization**: ユーザーストーリー（US1〜US3）単位で独立して実装・検証できる順序に編成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイルかつ未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: 既存 2 モジュール構成（`backend/`・`frontend/`）上で確認ダイアログ用の共通静的リソースを準備する

- [X] T001 ステータス「完了（CLOSED）」変更時の確認ダイアログ（未完了件数表示対応）を実装する外部スクリプトを作成する in `frontend/src/main/resources/static/js/milestone-status.js`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: 全ユーザーストーリー（US1〜US3）の前提となる DTO・API クライアント契約を整備する

**⚠️ CRITICAL**: 本フェーズ完了後に各ユーザーストーリーの実装を開始する

- [X] T002 [P] ステータス専用更新リクエスト DTO を新規作成し、`data-model.md` の `VersionStatusUpdateRequest.status` 制約（必須・`OPEN`/`LOCKED`/`CLOSED`）を適用する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/VersionStatusUpdateRequest.java`
- [X] T003 [P] `ProjectResponse` に `data-model.md` の `ProjectResponse.canManage` フィールドを追加し、既存の 9 引数互換コンストラクタ（既定 `false`）を維持する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/ProjectResponse.java`
- [X] T004 [P] `RoadmapResponse` に `data-model.md` の `RoadmapResponse.canManageVersions` フィールドを追加し、既存の 9 引数互換コンストラクタ（既定 `false`）を維持する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/RoadmapResponse.java`
- [X] T005 [P] Frontend DTO 定義へ `VersionStatusUpdateRequest` を追加し、`ProjectDto`（`data-model.md` の `ProjectResponse.canManage` に対応）および `RoadmapResponseDto`（`data-model.md` の `RoadmapResponse.canManageVersions` に対応）へ後方互換コンストラクタ付きで管理権限フラグを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [X] T006 `BackendApiClient` へ `PATCH /api/projects/{projectId}/versions/{versionId}/status` を呼び出す `updateVersionStatus` メソッドを追加する（T005 に依存） in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: 共通 DTO・API クライアント・確認ダイアログ JS が揃い、US1〜US3 を独立して進められる状態

---

## Phase 3: User Story 1 - マイルストーンのステータスを変更して進捗管理・リリース完了を行う (Priority: P1) 🎯 MVP

**Goal**: プロジェクト管理者がマイルストーンのステータスを「進行中（OPEN）」「ロック（LOCKED）」「完了（CLOSED）」の間で相互に変更でき、他属性（名称・期日・説明）を壊さずに永続化・表示できる状態を実現する

**Independent Test**: プロジェクト管理権限ユーザーでプロジェクト詳細画面を開き、バージョン一覧から「進行中」→「ロック」→「完了」→「進行中」へ変更し、他属性が不変かつ再読込後も状態が維持されることを確認できる

### Implementation for User Story 1

- [X] T007 [US1] `ProjectService` に `updateVersionStatus` を実装し、`createVersion`・`updateVersion`・`updateVersionStatus` の全経路で `data-model.md` の `Version.status` 許可値（`OPEN`/`LOCKED`/`CLOSED`）検証を統一し、`updateVersionStatus` で `data-model.md` の `Version.name`・`Version.description`・`Version.dueDate` を変更しないことを保証する in `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectService.java`
- [X] T008 [US1] Backend `ProjectController` に `PATCH /api/projects/{projectId}/versions/{versionId}/status` エンドポイントを追加する（T002, T007 に依存） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/ProjectController.java`
- [X] T009 [US1] Frontend `ProjectController` に `POST /projects/{id}/versions/{versionId}/status` ハンドラを追加し、成功／エラーメッセージをフラッシュ属性で返却する（T006 に依存） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProjectController.java`
- [X] T010 [US1] プロジェクト詳細画面テンプレートのバージョン一覧へステータス選択＋「変更」ボタン（`data-milestone-status-form` 属性付与、`milestone-status.js` 読込）を追加し、ステータス日本語ラベルを表示する（T001, T009 に依存） in `frontend/src/main/resources/templates/projects/detail.html`

**Checkpoint**: US1（MVP）が完了し、プロジェクト詳細画面から安全にステータス変更・確認ダイアログ・他属性維持を検証可能

---

## Phase 4: User Story 2 - ロードマップ確認中にその場でマイルストーンのステータスを切り替える (Priority: P2)

**Goal**: プロジェクト管理者がロードマップ画面で進捗率や未完了件数を確認しながら、その場でマイルストーンのステータスを切り替えられ、未完了チケット残存時は確認ダイアログで未完了件数を注意喚起する

**Independent Test**: ロードマップ画面で進行中マイルストーンを「完了」へ変更すると未完了件数付き確認ダイアログが表示され、承認後に「完了」へ更新され、フィルタ状態（`includeClosed`, `trackerId`）を保持したまま再表示されることを確認できる

### Implementation for User Story 2

- [X] T011 [P] [US2] `RoadmapService` で `AuthorizationService#hasProjectPermission(projectId, userId, "PROJECT_MANAGE")` を判定し、`data-model.md` の `RoadmapResponse.canManageVersions` へ設定する（T004 に依存） in `backend/src/main/java/org/parfait/prjmgr/backend/service/RoadmapService.java`
- [X] T012 [P] [US2] Frontend `RoadmapController` に `POST /projects/{projectId}/roadmap/versions/{versionId}/status` ハンドラを追加し、`includeClosed`・`trackerId` クエリ条件を維持してリダイレクトする（T006 に依存） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/RoadmapController.java`
- [X] T013 [US2] ロードマップ画面テンプレートの各バージョンカードヘッダーに、`roadmap.canManageVersions` 判定付きのステータス選択＋「変更」フォーム（`data-milestone-status-form`, `data-current-status`, `data-version-name`, `data-open-issue-count` 付与および `milestone-status.js` 読込）を追加する（T001, T011, T012 に依存） in `frontend/src/main/resources/templates/projects/roadmap.html`

**Checkpoint**: US2 が完了し、ロードマップ画面上でのステータス切替・未完了件数確認ダイアログ・フィルタ維持が独立検証可能

---

## Phase 5: User Story 3 - 権限に応じた操作制御と安全性の確保（ロック／完了割当禁止含む） (Priority: P3)

**Goal**: 非権限者にはステータス変更・編集 UI を表示せず API でも 403 で拒否し、さらにロック（`LOCKED`）・完了（`CLOSED`）状態のマイルストーンに対する新規チケット割当・付け替えを全書き込み経路で禁止（既存割当の維持・解除と参照系フィルタでの選択は許可）する

**Independent Test**: 閲覧者権限ユーザーで詳細・ロードマップ画面を開くと変更操作が非表示かつ直接 POST/PATCH が 403 拒否されること、および `LOCKED`/`CLOSED` バージョンへの新規チケット作成・変更・一括編集・CSV 取込が 400 拒否される一方、既存割当チケットの他項目更新・解除および予実レポートのフィルタ選択が許可されることを確認できる

### Implementation for User Story 3

- [X] T014 [P] [US3] `ProjectService` のプロジェクト取得・作成・更新処理（`getProject` / `createProject` / `updateProject`）で `AuthorizationService#hasProjectPermission` を判定し、`data-model.md` の `ProjectResponse.canManage` へ設定する（T003 に依存） in `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectService.java`
- [X] T015 [P] [US3] `IssueService` のチケット作成・更新処理で `data-model.md` の `Version.status` を検証し、`LOCKED`/`CLOSED` バージョンへの新規割当および既存と異なるバージョンへの付け替えを 400 Bad Request で拒否する（既存同一バージョン維持・`null` 解除は許可） in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T016 [P] [US3] `IssueBulkCsvService` の一括編集・CSV インポート処理で `data-model.md` の `Version.status` を検証し、`LOCKED`/`CLOSED` バージョンへの新規割当・付け替えを 400 Bad Request で拒否する（既存同一バージョン維持・解除は許可） in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java`
- [X] T017 [US3] プロジェクト詳細画面テンプレートで `project.canManage` に基づきバージョン追加・編集・ステータス変更フォームを非権限者へ非表示にする（T010, T014 に依存） in `frontend/src/main/resources/templates/projects/detail.html`
- [X] T018 [P] [US3] チケット作成／編集フォームの対象バージョン選択肢（プロジェクト切替時の再取得経路を含む）で `status == 'OPEN'` のみを新規選択可能とし、編集時に既存チケットが `LOCKED`/`CLOSED` バージョンへ紐づいている場合のみ現在値を維持表示する in `frontend/src/main/resources/templates/issues/form.html`
- [X] T019 [P] [US3] テンプレート一括起票フォームおよび一括編集フォームの対象バージョン選択肢（プロジェクト切替時の再取得経路を含む）で `status == 'OPEN'` のみを表示する in `frontend/src/main/resources/templates/issues/bulk-form.html` および `frontend/src/main/resources/templates/issues/bulk-edit.html`

**Checkpoint**: 全ユーザーストーリー（US1〜US3）の機能実装および権限・割当整合性制御が完了

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: 自動テスト追加、設計ドキュメント同期、および両モジュールの品質ゲート（Spotless / Checkstyle / JUnit / SpotBugs）検証を完了する

- [X] T020 [P] Backend 統合テストを新規作成し、ステータス変更 `PATCH`（他属性不変・双方向遷移）、不正ステータス 400、非権限者 403、別プロジェクト 404、`canManage`/`canManageVersions` 判定、および `LOCKED`/`CLOSED` バージョンへの新規割当・付け替え 400（既存維持・解除 200）を検証する in `backend/src/test/java/org/parfait/prjmgr/backend/MilestoneStatusChangeIntegrationTest.java`
- [X] T021 [P] Frontend MockMvc テストを新規作成し、ロードマップ・プロジェクト詳細画面のステータス変更フォーム描画・権限非表示・POST 送信・フィルタ維持、チケットフォームの `OPEN` 絞り込み（既存 `LOCKED`/`CLOSED` 維持表示）、および予実レポート等の参照側フィルタで `LOCKED`/`CLOSED` バージョンが引き続き選択可能であることを検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/MilestoneStatusFrontendTest.java`
- [X] T022 [P] REST API 仕様書・画面一覧・対象画面詳細仕様書を同期更新する in `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/SCR-005-project-detail.md`, `docs/screens/SCR-016-roadmap.md`
- [X] T023 Backend および Frontend で `mvn spotless:apply`・`mvn spotless:check checkstyle:check test spotbugs:check` を実行し、全テスト成功・Lint 違反 0 件および `quickstart.md` の検証基準を確認する（T020, T021, T022 に依存）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし・即開始可能（T001）
- **Phase 2 (Foundational)**: T002〜T005 は並列実行可能、T006 は T005 に依存。Phase 2 完了が全 US の前提
- **Phase 3 (US1 - P1 MVP)**: Phase 1・2 完了後に開始（T007 → T008 / T009 → T010）
- **Phase 4 (US2 - P2)**: Phase 1・2 完了後に US1 と並列進行可能（T011, T012 並列 → T013）
- **Phase 5 (US3 - P3)**: Phase 2 完了後に T014〜T016, T018, T019 を並列進行可能（T017 は T010, T014 に依存）
- **Phase 6 (Polish)**: 全 US 完了後に T020〜T022 を並列実行し、最後に T023 で両モジュール一括検証

### Parallel Opportunities

- **Foundational 並列例**:
  - `T002` (`VersionStatusUpdateRequest.java`) + `T003` (`ProjectResponse.java`) + `T004` (`RoadmapResponse.java`) + `T005` (`ApiDtos.java`)
- **US2 並列例**:
  - `T011` (`RoadmapService.java`) + `T012` (`RoadmapController.java`)
- **US3 並列例**:
  - `T014` (`ProjectService.java`) + `T015` (`IssueService.java`) + `T016` (`IssueBulkCsvService.java`) + `T018` (`issues/form.html`) + `T019` (`issues/bulk-form.html`, `issues/bulk-edit.html`)
- **Polish 並列例**:
  - `T020` (Backend 統合テスト) + `T021` (Frontend MockMvc テスト) + `T022` (ドキュメント同期)

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（T001）＋ Phase 2（T002〜T006）を完了
2. Phase 3（US1: T007〜T010）を実装 → プロジェクト詳細画面からの安全なステータス変更（他属性不変・確認ダイアログ）が動作
3. Phase 4（US2: T011〜T013）でロードマップ画面へ展開
4. Phase 5（US3: T014〜T019）で権限制御・ロック／完了割当禁止を全経路へ徹底
5. Phase 6（T020〜T023）でテスト・ドキュメント同期・品質ゲートを完了

---

## Phase 7: Convergence

- [X] T024 CRITICAL: `docs/04_display.md` のプロジェクト詳細（`/projects/{id}`）およびロードマップ（`/projects/{id}/roadmap`）の画面仕様記述にマイルストーンステータス変更 UI・権限制御・確認ダイアログおよびチケット画面の `OPEN` バージョン絞り込み仕様を同期追記する per Constitution I / T022 (partial)
