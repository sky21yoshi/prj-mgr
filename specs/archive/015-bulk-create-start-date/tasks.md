# Tasks: テンプレート一括チケット起票画面への開始日追加

**Input**: Design documents from `/specs/015-bulk-create-start-date/`

**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/bulk-create-start-date-api.md`, `quickstart.md`

**Tests**: Constitution Principle III に従い、`backend` および `frontend` の自動テスト（MockMvc / H2）を追加する。

**Organization**: ユーザーストーリー（US1: P1）を中心にフェーズ分割し、Foundational（DTO 後方互換拡張）→ US1 実装・テスト → ドキュメント同期・品質ゲートの順に構成する。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイルかつ未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`）
- すべてのタスクに対象ファイルの正確なリポジトリ相対パスを記載

---

## Phase 1: Foundational（DTO 後方互換拡張基盤）

**Purpose**: Backend / Frontend 間で共通開始日（任意 `LocalDate`）を後方互換を保ったまま送受信できるようにする。

**⚠️ CRITICAL**: Phase 2 のユーザーストーリー実装は本フェーズ完了後に開始する。

- [X] T001 [P] `data-model.md` の `BulkIssueCreateRequest.startDate`（任意 `LocalDate`、ISO-8601）に従い、`startDate` フィールドおよび既存の 5 引数・8 引数互換コンストラクタ（`startDate = null` 委譲）を追加する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/BulkIssueCreateRequest.java`
- [X] T002 [P] `data-model.md` の `ApiDtos.BulkIssueCreateRequest.startDate`（任意 `LocalDate`）に従い、`startDate` フィールドおよび既存の 5 引数・8 引数互換コンストラクタ（`startDate = null` 委譲）を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`

**Checkpoint**: Backend / Frontend の既存呼び出し元・JSON 契約を壊さずに `startDate` を送受信できる状態になる。

---

## Phase 2: User Story 1 - テンプレート一括起票時の開始日設定 (Priority: P1) 🎯 MVP

**Goal**: テンプレート一括チケット起票画面（`/issues/bulk-new`）の上部共通項目エリアに「開始日（共通・任意）」（初期値空欄）を追加し、一括起票される全対象チケット（親子セット同時起票時の親・子を含む）へ開始日を反映するとともに、不正な日付入力時は 1 件も登録せず分かりやすいエラーを通知する。

**Independent Test**: 開始日指定あり・空欄・親子セット同時起票・不正日付入力の各シナリオで、作成チケットの開始日反映・ロールバック・画面入力欄表示およびフォーム送信動作がすべて期待どおりとなることで独立検証できる。

### Implementation for User Story 1

- [X] T003 [US1] `IssueTemplateService.bulkCreateIssues` で `IssueRequest` 生成時に `request.startDate()` を引き渡し、全対象チケット（親子セット同時起票の親・子を含む）へ共通開始日を設定する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java`
- [X] T004 [P] [US1] `bulk-form.html` の上部共通項目エリアにおいて「担当者（共通・任意）」と同一 2 カラムグリッド行に「開始日（共通・任意）」（`<input id="b-start-date" name="startDate" type="date" class="form-control">`、初期値空欄、テンプレート切替時も値保持）を追加する in `frontend/src/main/resources/templates/issues/bulk-form.html`
- [X] T005 [US1] `IssueController.bulkCreate` に `@RequestParam(required = false) String startDate` を追加し、空欄は `null`、有効な `YYYY-MM-DD` は `LocalDate` へ変換して `BulkIssueCreateRequest` へ渡し、不正日付形式時は Backend API を呼ばず `errorMessage`（`開始日は YYYY-MM-DD 形式で指定してください`）を設定してリダイレクトする in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java`

### Tests for User Story 1

- [X] T006 [P] [US1] `IssueTemplateIntegrationTest` を新規作成し、`POST /api/issue-templates/{id}/bulk-create` における共通開始日指定あり（全対象チケットおよび親子セット親・子双方への反映）・未指定（空欄で開始日 `null`）・不正日付文字列（`400 Bad Request`・0 件登録）を検証する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueTemplateIntegrationTest.java`
- [X] T007 [P] [US1] `FrontendControllersTest` に、`GET /issues/bulk-new` での `name="startDate"`・`type="date"` 入力欄表示（初期空欄）、および `POST /issues/bulk-new` での有効 `startDate` 送信・空欄送信（`null`）・不正日付形式エラー（API 未呼出・`errorMessage` リダイレクト）のテストを追加する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java`

**Checkpoint**: User Story 1（MVP）が Backend / Frontend 双方で完結し、全受け入れシナリオとエッジケースが自動テストで検証済みとなる。

---

## Phase 3: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質ゲート）

**Purpose**: プロジェクト規約（`AGENTS.md` / Constitution Principles I〜III）に基づき設計書・マニュアルを同期し、全モジュールのテスト・Checkstyle・Spotless ゲートを検証する。

- [X] T008 [P] `POST /api/issue-templates/{id}/bulk-create` のリクエスト項目に `startDate`（任意・共通開始日）を追記する in `docs/03_interface.md`
- [X] T009 [P] 一括チケット起票画面（`/issues/bulk-new`）の共通項目に「開始日（共通・任意）」（初期空欄・テンプレート切替時保持）を追記する in `docs/04_display.md`
- [X] T010 [P] テンプレートから一括チケット起票する際の共通開始日指定手順を追記する in `docs/11_use_manual.md`
- [X] T011 [P] テンプレート一括チケット起票画面への開始日追加（`015-bulk-create-start-date`）の実装完了内容を追記する in `docs/99_implement.md`
- [X] T012 `backend` および `frontend` の両モジュールで `mvn clean spotless:apply test checkstyle:check spotless:check` を実行し、全テスト PASS・Checkstyle 0 違反・Spotless clean および `specs/015-bulk-create-start-date/quickstart.md` の検証基準を確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1: Foundational (`T001`–`T002`)**: 即時開始可能。2 タスク並列実行可能。
- **Phase 2: User Story 1 (`T003`–`T007`)**: Phase 1 完了後に開始。Backend ライン（`T003`→`T006`）と Frontend ライン（`T004`, `T005`→`T007`）は並列実行可能。
- **Phase 3: Polish (`T008`–`T012`)**: Phase 2 完了後に開始。`T008`〜`T011` は並列実行可能、`T012` は最終品質ゲート。

### Parallel Opportunities

- **Phase 1**: `T001`（Backend DTO）と `T002`（Frontend DTO）
- **Phase 2**: Backend（`T003`, `T006`）と Frontend（`T004`, `T005`, `T007`）
- **Phase 3**: ドキュメント 4 ファイル（`T008`〜`T011`）

---

## Implementation Strategy

### MVP First (User Story 1)

1. Phase 1（`T001`–`T002`）で Backend / Frontend の DTO を後方互換を保って拡張する。
2. Phase 2（`T003`–`T007`）で一括起票サービス・コントローラ・画面テンプレート・自動テストを実装・検証する。
3. Phase 3（`T008`–`T012`）で設計書・マニュアル 4 ファイルを同期し、両モジュールのテスト・Checkstyle・Spotless ゲートを完了する。
