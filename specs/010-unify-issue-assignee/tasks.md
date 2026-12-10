# Tasks: チケット・チケットテンプレートの担当者欄と担当グループ欄の統合

**Input**: Design documents from `/specs/010-unify-issue-assignee/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/unify-issue-assignee-api.md`, `quickstart.md`

**Tests**: プロジェクト憲法（Constitution Principle III）に従い、各ユーザーストーリーの統合テスト・MockMvc テストを必須タスクとして含める。

**Organization**: ユーザーストーリー単位（P1 → P2 → P3）で独立して実装・テスト可能なインクリメントとして構成する。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（別ファイルで未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`US1`, `US2`, `US3`）
- 各タスクに対象ファイルパスを明記する

---

## Phase 1: Setup & DB Migration (Shared Infrastructure)

**Purpose**: データベース層の完全排他制約および既存環境向け冪等マイグレーション SQL を整備する

- [x] T001 [P] `data-model.md` §1 に基づき、`issues.assignee_id` と `issues.assignee_group_id` の排他 CHECK 制約 `chk_issues_assignee_exclusive` を `DDL/01_create_tables.sql` の `issues` テーブル定義に追加する
- [x] T002 [P] `data-model.md` §1 に基づき、既存二重設定データ（`issues.assignee_id` と `issues.assignee_group_id` が共に非 NULL）の個人ユーザー優先整理 `UPDATE` および制約未存在時のみ `chk_issues_assignee_exclusive` を追加する冪等マイグレーションを `DDL/04_enforce_exclusive_issue_assignee.sql` に新規作成する

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: 全 5 画面で共通利用する統合 `assignee` パラメータの解析ヘルパーを準備する

**⚠️ CRITICAL**: すべてのフロントエンド画面更新の前に本フェーズを完了すること

- [x] T003 `data-model.md` §3 の統合 `assignee` フォーマット（`""`, `user:<id>`, `group:<id>`, `unassigned`, `__CLEAR__`）を安全に解析・検証し、不正値判定を行う共通ヘルパーメソッドを `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` に追加する

**Checkpoint**: DB 制約 SQL およびフロントエンドの統合担当者解析基盤が完了し、US1〜US3 の実装に着手可能

---

## Phase 3: User Story 1 - チケット起票・編集・詳細における担当者欄の統合 (Priority: P1) 🎯 MVP

**Goal**: チケット新規起票・編集・詳細画面の担当者を 1 つの「担当者」欄へ統合し、個人ユーザーとグループの完全排他および変更履歴差分記録を保証する。

**Independent Test**: チケット起票・編集でユーザー・グループ・未割り当てを選択して保存でき、同時指定が 400 エラーで拒否されること、およびユーザー↔グループ切替時に変更履歴へ前後差分が記録されることを自動テストで検証する。

### Implementation for User Story 1

- [x] T004 [US1] `data-model.md` §2.2 の `IssueRequest.assigneeId` と `IssueRequest.assigneeGroupId` の同時指定を 400 エラー（`IllegalArgumentException`）で拒否する排他検証を `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` の `createIssue`・`updateIssue` に追加し、ユーザー↔グループ切替時の `IssueJournal` 差分記録（`assigneeId` / `assigneeGroupId`）を確認する
- [x] T005 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` のチケット起票・編集ハンドラを統合 `assignee` パラメータ受領へ更新し、`frontend/src/main/resources/templates/issues/form.html` の 2 欄を 1 つの「担当者」セレクト（`<optgroup label="ユーザー">` / `<optgroup label="グループ">`、グループ 0 件時はグループ区分非表示、既存二重設定時は個人優先選択）へ統合し、`frontend/src/main/resources/templates/issues/detail.html` の属性ラベルを「担当者」へ統一する（T003 依存）

### Tests for User Story 1

- [x] T006 [P] [US1] チケット作成・更新の同時指定 400 エラー、およびユーザー→グループ／グループ→ユーザー／未割り当て切替時の変更履歴差分記録を検証する統合テストを `backend/src/test/java/org/parfait/prjmgr/backend/IssueUnifiedAssigneeTest.java` に新規作成する（T004 依存）
- [x] T007 [P] [US1] チケット起票・編集画面の統合担当者セレクト表示（グループ 0 件ケース含む）・`user:<id>`/`group:<id>`/未割り当て送信・詳細画面表示の MockMvc テストを `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueUnifiedAssigneeControllerTest.java` に新規作成する（T005 依存）

**Checkpoint**: User Story 1（チケット起票・編集・詳細の担当者統合）が独立して動作・テスト可能（MVP 達成）

---

## Phase 4: User Story 2 - テンプレート一括起票画面における担当者欄の統合 (Priority: P2)

**Goal**: テンプレート一括起票画面の共通担当者欄および明細プレビュー表の個別担当者欄を統合し、「共通設定に従う / 未割り当て / ユーザー / グループ」を排他選択できるようにする。

**Independent Test**: テンプレート一括起票で共通担当者にグループを指定し、明細ごとに「共通設定に従う」「特定ユーザー」「未割り当て」を上書き指定して起票したとき、各チケットに排他的な担当者が設定され、同時指定が 400 エラーで拒否されることを自動テストで検証する。

### Implementation for User Story 2

- [x] T008 [P] [US2] `data-model.md` §2.1 の `BulkIssueItemOverride`（`BulkIssueItemOverride.templateItemId`, `BulkIssueItemOverride.included`, `BulkIssueItemOverride.subject`, `BulkIssueItemOverride.assigneeId`, `BulkIssueItemOverride.assigneeGroupId`, `BulkIssueItemOverride.clearAssignee`, `BulkIssueItemOverride.estimatedHours`）を `backend/src/main/java/org/parfait/prjmgr/backend/dto/BulkIssueItemOverride.java` および `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に拡張する（後方互換 5 引数コンストラクタ維持）
- [x] T009 [US2] `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java` の `bulkCreateIssues` に `data-model.md` §2.2 の `BulkIssueCreateRequest.assigneeId` / `BulkIssueCreateRequest.assigneeGroupId` 同時指定検証および明細オーバーライドの排他検証・優先解決（`clearAssignee` / `assigneeId` / `assigneeGroupId` / 共通引継）を実装する（T008 依存）
- [x] T010 [US2] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` の `/issues/bulk-new` POST ハンドラを統合 `assignee` および明細ごとの `itemAssignee`（`""` / `unassigned` / `user:<id>` / `group:<id>`）受領へ更新し、`frontend/src/main/resources/templates/issues/bulk-form.html` の共通担当者欄および明細プレビュー個別担当者欄を統合セレクトへ変更する（T003, T008 依存）

### Tests for User Story 2

- [x] T011 [P] [US2] テンプレート一括起票の共通・個別排他解決（共通引継・個人上書き・グループ上書き・未割り当て上書き）および同時指定 400 エラーの統合テストを `backend/src/test/java/org/parfait/prjmgr/backend/IssueUnifiedAssigneeTest.java` に追加し、テンプレート一括起票画面の MockMvc テストを `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueUnifiedAssigneeControllerTest.java` に追加する（T009, T010 依存）

**Checkpoint**: User Story 2（テンプレート一括起票の担当者統合）が独立して動作・テスト可能

---

## Phase 5: User Story 3 - 一括編集・一覧絞り込み・CSV 入出力との整合性維持 (Priority: P3)

**Goal**: チケット一括編集・一覧画面の絞り込みフィルタ・CSV インポートのすべてを統合担当者モデル（完全排他・自動排他切替・`unassigned` 検索・CSV 2 列互換）と整合させる。

**Independent Test**: 一括編集でのユーザー／グループ／クリア切替、一覧フィルタでの未割り当て／ユーザー／グループ（直接一致）検索、および CSV インポートでの同時指定ロールバック・部分更新自動排他切替がすべて正しく動作することを自動テストで検証する。

### Implementation for User Story 3

- [x] T012 [US3] `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java` および `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` の `GET /api/issues` に `data-model.md` §2.3 の `unassigned`（`assignee IS NULL AND assigneeGroup IS NULL`）検索条件を追加し、`backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` の `bulkEditIssues`（`IssueBulkEditRequest.assigneeId` / `IssueBulkEditRequest.assigneeGroupId` 同時指定拒否・片方指定時の反対側自動クリア＋履歴記録）および `importIssues`（`IssueCsvImportRow.assigneeUsername` / `IssueCsvImportRow.assigneeGroupName` 同時指定エラー、`UPSERT` 部分更新時の反対側自動クリア＋履歴記録）を実装する
- [x] T013 [US3] `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に `assigneeId`・`unassigned` 対応 `searchIssues` オーバーロードを追加（既存オーバーロード後方互換維持）し、`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` の一覧フィルタ（統合 `assignee` パラメータ＋旧 `assigneeGroupId` フォールバック）および一括編集（統合 `assignee` パラメータ）を更新、`frontend/src/main/resources/templates/issues/list.html` と `frontend/src/main/resources/templates/issues/bulk-edit.html` を統合「担当者」セレクトへ更新する（T003 依存）

### Tests for User Story 3

- [x] T014 [P] [US3] `GET /api/issues?unassigned=true` 検索、一括編集の排他自動切替・同時指定 400 エラー、および CSV インポートの同時指定ロールバック・`UPSERT` 部分更新自動排他切替＋履歴記録の統合テストを `backend/src/test/java/org/parfait/prjmgr/backend/IssueUnifiedAssigneeTest.java` に追加する（T012 依存）
- [x] T015 [P] [US3] 一覧画面の統合「担当者」フィルタ（すべて／未割り当て／ユーザー／グループ／不正値／ページング維持）・一括編集画面の統合「担当者」送信の MockMvc テストを `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueUnifiedAssigneeControllerTest.java` に追加し、既存テスト（`FrontendControllersTest.java`, `IssueOpenStatusFilterControllerTest.java`, `IssueBulkEditCsvControllerTest.java`）のモックシグネチャ・パラメータを追従更新する（T013 依存）

**Checkpoint**: User Story 3 および全 3 ストーリーが独立して動作・テスト可能

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: 設計書・マニュアルの同期更新および両モジュールのビルド・テスト・Lint 最終検証

- [x] T016 [P] 設計書・マニュアルを同期更新する（`docs/02_table_design.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/06_file.md`, `docs/11_use_manual.md`, `docs/99_implement.md`）
- [x] T017 `backend` および `frontend` の両モジュールで `mvn spotless:apply test checkstyle:check spotless:check` を実行し、全テストパス・Checkstyle 0 違反・Spotless clean および `specs/010-unify-issue-assignee/quickstart.md` の検証基準を満たすことを確認する（T001〜T016 依存）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup & DB Migration)**: 依存なし — `T001`, `T002` を並列実行可能
- **Phase 2 (Foundational)**: 依存なし — `T003` はフロントエンド全ストーリー（US1〜US3）をブロック
- **Phase 3 (US1)**: Phase 2 完了後に開始可能（MVP）
- **Phase 4 (US2)**: Phase 2 完了後に開始可能
- **Phase 5 (US3)**: Phase 2 完了後に開始可能
- **Phase 6 (Polish)**: Phase 1〜5 完了後に実施

### Parallel Opportunities

- Phase 1: `T001` と `T002` は並列実行可能
- Phase 3: `T006`（backend テスト）と `T007`（frontend テスト）は並列実行可能
- Phase 4: `T008`（DTO）完了後、`T009`（backend）と `T010`（frontend）は並列実行可能
- Phase 5: `T012`（backend）と `T013`（frontend）は並列実行可能。`T014` と `T015` も並列実行可能

---

## Parallel Example: User Story 2

```text
# DTO 拡張 (T008) 完了後、Backend と Frontend を並列実装:
Task: "T009 [US2] IssueTemplateService.bulkCreateIssues 排他解決実装"
Task: "T010 [US2] IssueController / bulk-form.html 共通・個別統合セレクト更新"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（DDL・マイグレーション）および Phase 2（共通解析ヘルパー）を完了する
2. Phase 3（User Story 1: チケット起票・編集・詳細の担当者統合）を実装・テストする
3. **STOP and VALIDATE**: US1 の単発作成・更新・履歴・表示が独立してパスすることを確認する

### Incremental Delivery

1. Setup + Foundational → 基盤完成
2. User Story 1（起票・編集・詳細）→ テスト検証（MVP）
3. User Story 2（テンプレート一括起票）→ テスト検証
4. User Story 3（一括編集・一覧フィルタ・CSV 整合）→ テスト検証
5. Phase 6（ドキュメント同期・全モジュール品質ゲート）→ 完了
