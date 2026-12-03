---

description: "チケットテンプレート登録およびテンプレート一括チケット登録機能タスクリスト"
---

# Tasks: チケットテンプレート登録およびテンプレート一括チケット登録

**Input**: Design documents from `/specs/004-issue-template-bulk-create/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/issue-template-contract.md, quickstart.md

**Tests**: プロジェクト憲法（原則 III）に基づき、バックエンドおよびフロントエンドの統合テスト・品質ゲート（JUnit / Checkstyle / Spotless）を含みます。

**Organization**: ユーザーストーリー単位（US1: テンプレート登録・管理、US2: 一括チケット登録、US3: アクセス制御）で独立して実装・テストできるよう構成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（対象ファイルが異なり、未完了タスクへの依存がない）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）
- 各タスクに対象ファイルの正確なリポジトリ相対パスを記載

## Phase 1: Setup（事前確認）

**Purpose**: 既存ビルド・テストベースラインの確認

- [x] T001 既存のバックエンド・フロントエンドビルドおよびテストベースラインを確認する（`backend/pom.xml`, `frontend/pom.xml`）

---

## Phase 2: Foundational（DDL・エンティティ・リポジトリ・DTO 基盤）

**Purpose**: 全ユーザーストーリーの土台となるテーブル定義、JPA エンティティ、リポジトリ、DTO を整備する

**⚠️ CRITICAL**: ユーザーストーリーのサービス・画面実装より先に完了させること

- [x] T002 [P] `issue_templates` および `issue_template_items` テーブル定義・インデックスを追記する（`DDL/01_create_tables.sql`）
- [x] T003 [P] 既存 DB 向けの冪等なマイグレーション SQL を新規作成する（`DDL/03_create_issue_templates.sql`）
- [x] T004 [P] `IssueTemplate` エンティティ（`data-model.md` の `IssueTemplate.project`, `IssueTemplate.name`, `IssueTemplate.description`, `IssueTemplate.active`, `IssueTemplate.createdBy`, `IssueTemplate.items` を定義）を作成する（`backend/src/main/java/org/parfait/prjmgr/backend/entity/IssueTemplate.java`）
- [x] T005 [P] `IssueTemplateItem` エンティティ（`data-model.md` の `IssueTemplateItem.template`, `IssueTemplateItem.displayOrder`, `IssueTemplateItem.tracker`, `IssueTemplateItem.status`, `IssueTemplateItem.priority`, `IssueTemplateItem.subject`, `IssueTemplateItem.description`, `IssueTemplateItem.estimatedHours` を定義）を作成する（`backend/src/main/java/org/parfait/prjmgr/backend/entity/IssueTemplateItem.java`）
- [x] T006 `IssueTemplateRepository` を作成する（T004 完了後、`backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueTemplateRepository.java`）
- [x] T007 [P] バックエンド DTO 群（`IssueTemplateRequest`, `IssueTemplateItemRequest`, `IssueTemplateResponse`, `IssueTemplateItemResponse`, `BulkIssueCreateRequest`, `BulkIssueCreateResponse`）を作成する（`backend/src/main/java/org/parfait/prjmgr/backend/dto/`）
- [x] T008 [P] フロントエンド `ApiDtos` にテンプレート・一括起票 DTO レコードを追加する（`frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`）

**Checkpoint**: DB スキーマ・エンティティ・DTO 基盤が完了

---

## Phase 3: User Story 1 - チケットテンプレートの登録・管理 (Priority: P1) 🎯 MVP

**Goal**: グローバルおよびプロジェクト専用のチケットテンプレート（複数明細付き）を新規登録・一覧・編集・削除できるようにする

**Independent Test**: 権限を持つユーザーがテンプレート管理画面または API からテンプレートと複数明細を登録・一覧表示・編集・削除でき、必須項目欠落時はエラーとなることを確認できる

### Tests for User Story 1

- [x] T009 [P] [US1] グローバルおよびプロジェクト専用テンプレートの作成・一覧・詳細・更新・削除および必須バリデーションを検証する統合テストを追加する（`backend/src/test/java/org/parfait/prjmgr/backend/BackendApiIntegrationTest.java`）
- [x] T010 [P] [US1] `/issue-templates`, `/issue-templates/new`, `/issue-templates/{id}/edit` の表示とテンプレート作成 POST を検証するテストを追加する（`frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java`）

### Implementation for User Story 1

- [x] T011 [US1] `IssueTemplateService` にテンプレート一覧・詳細取得・作成・更新・削除ロジックを実装する（`backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java`）
- [x] T012 [US1] `IssueTemplateController` に `GET/POST/PUT/DELETE /api/issue-templates` エンドポイントを実装する（T011 完了後、`backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueTemplateController.java`）
- [x] T013 [P] [US1] `BackendApiClient` にテンプレート CRUD および一括起票 API 呼び出しを追加する（`frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`）
- [x] T014 [US1] `IssueTemplateController`（`/issue-templates` 一覧・新規・編集・削除画面）を実装する（T013 完了後、`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueTemplateController.java`）
- [x] T015 [P] [US1] テンプレート一覧画面および登録・編集フォーム（明細行の動的追加・削除対応）を作成する（`frontend/src/main/resources/templates/issue-templates/list.html`, `frontend/src/main/resources/templates/issue-templates/form.html`）
- [x] T016 [P] [US1] 共通ヘッダーテンプレートに「テンプレート」リンクを追加する（`frontend/src/main/resources/templates/fragments/layout.html`）

**Checkpoint**: User Story 1（テンプレート登録・管理）が単体で動作・テスト可能な MVP 状態

---

## Phase 4: User Story 2 - テンプレートを使用したチケットの一括登録 (Priority: P2)

**Goal**: 選択したテンプレートと対象プロジェクト、および任意の共通条件（対象バージョン、担当者ユーザー、担当グループ、親チケット）から複数チケットを単一トランザクションで一括起票できるようにする

**Independent Test**: 一括起票画面または API からテンプレートと対象プロジェクト・共通条件を指定して実行すると、全明細分のチケットが作成され作成件数と導線が表示されること、および途中失敗時に全件ロールバックされることを確認できる

### Tests for User Story 2

- [x] T017 [P] [US2] `POST /api/issue-templates/{id}/bulk-create` による複数チケット一括生成（共通条件反映）と途中失敗時の全件ロールバックを検証する統合テストを追加する（`backend/src/test/java/org/parfait/prjmgr/backend/BackendApiIntegrationTest.java`）
- [x] T018 [P] [US2] `/issues/bulk-new` 画面表示・一括登録 POST・作成件数とチケットリンク表示・エラー時通知を検証するテストを追加する（`frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java`）

### Implementation for User Story 2

- [x] T019 [US2] `IssueTemplateService#bulkCreateIssues`（単一 `@Transactional`、共通条件・バージョン/親チケット整合検証、`IssueService#createIssue` 再利用）と `IssueTemplateController#bulkCreate` を実装する（`backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java`, `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueTemplateController.java`）
- [x] T020 [US2] `IssueController` に `/issues/bulk-new`（`GET`/`POST`、対象プロジェクト・テンプレート・共通条件入力、PRG + Flash 結果返却）を追加する（`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java`）
- [x] T021 [P] [US2] 一括チケット起票画面テンプレート（親チケットプレビュー、テンプレート 0 件時案内、作成結果リンク一覧）およびチケット一覧からの導線ボタンを追加する（`frontend/src/main/resources/templates/issues/bulk-form.html`, `frontend/src/main/resources/templates/issues/list.html`）

**Checkpoint**: User Story 1 および User Story 2 が独立して動作・テスト可能な状態

---

## Phase 5: User Story 3 - テンプレート操作および一括登録のアクセス制御 (Priority: P3)

**Goal**: 非管理者・無権限ユーザーによるテンプレート改ざんや他プロジェクト専用テンプレート流用・無権限一括起票を確実に防止する

**Independent Test**: 一般ユーザーや権限不足メンバー、未認証ユーザーがグローバル／他プロジェクトテンプレートの作成・編集・削除・一括起票を試行した際に拒否され、データ変更が起きないことを確認できる

### Tests for User Story 3

- [x] T022 [P] [US3] 非管理者によるグローバルテンプレート操作拒否、権限外ユーザーによるプロジェクトテンプレート操作・他プロジェクト専用テンプレート流用・`ISSUE_CREATE` 権限なしユーザーの一括登録・無効テンプレート利用拒否を検証するテストを追加する（`backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java`）
- [x] T023 [P] [US3] テンプレート管理および一括登録画面への未認証アクセスがログイン画面へリダイレクトされることを検証するテストを追加する（`frontend/src/test/java/org/parfait/prjmgr/frontend/security/FrontendSecurityTest.java`）

### Implementation for User Story 3

- [x] T024 [US3] `IssueTemplateService` の全操作で `AuthorizationService`（システム管理者／`PROJECT_MANAGE`／`ISSUE_CREATE`／プロジェクト閲覧権限）および有効・スコープ整合性チェックを厳密に適用・検証する（`backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java`）

**Checkpoint**: すべてのユーザーストーリーとアクセス制御が独立して動作・テスト可能な状態

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質検証）

**Purpose**: 設計ドキュメントの同期更新と憲法準拠の全自動チェック実行

- [x] T025 [P] テーブル定義書に `issue_templates`・`issue_template_items` の定義および ER 図を追記する（`docs/02_table_design.md`）
- [x] T026 [P] API 仕様書・画面レイアウト定義書・利用マニュアルにテンプレート API・管理画面・一括起票画面・利用手順を追記する（`docs/03_interface.md`, `docs/04_display.md`, `docs/11_use_manual.md`）
- [x] T027 `specs/004-issue-template-bulk-create/quickstart.md` に従い `mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check` および `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` を実行し、全テスト成功・Checkstyle 違反 0 件・Spotless クリーンを確認する（`backend/pom.xml`, `frontend/pom.xml`）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即時開始可能
- **Phase 2 (Foundational)**: Phase 1 完了後に開始 — US1・US2・US3 の全タスクをブロック
- **Phase 3 (User Story 1 - P1)**: Phase 2 完了後に開始
- **Phase 4 (User Story 2 - P2)**: Phase 3 の `IssueTemplateService` / `IssueTemplateController` / `BackendApiClient` 完了後に開始
- **Phase 5 (User Story 3 - P3)**: Phase 3・Phase 4 完了後に実施（または権限テストを並列追加）
- **Phase 6 (Polish)**: 全実装・テスト完了後に実施

### Parallel Opportunities

- **Phase 2**: `T002`, `T003`, `T004`, `T005`, `T007`, `T008` は並列実行可能
- **Phase 3**: `T009`・`T010`（テスト）、`T013`・`T015`・`T016`（クライアント・HTML テンプレート）は並列実行可能
- **Phase 4**: `T017`（Backend Test）・`T018`（Frontend Test）・`T021`（HTML テンプレート）は並列実行可能
- **Phase 5**: `T022`（Backend SecurityTest）と `T023`（Frontend SecurityTest）は並列実行可能
- **Phase 6**: `T025`（テーブル定義書）と `T026`（API/画面/マニュアル）は並列実行可能

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）および Phase 2（Foundational: `T002`〜`T008`）を完了する
2. Phase 3（User Story 1: `T009`〜`T016`）を完了し、テンプレートの登録・管理が単独で動作することを検証する

### Incremental Delivery

1. MVP（US1）完了後、Phase 4（User Story 2: `T017`〜`T021`）で一括起票・ロールバック・`/issues/bulk-new` 画面を仕上げる
2. Phase 5（User Story 3: `T022`〜`T024`）でアクセス制御の網羅テストと検証を完了する
3. Phase 6（`T025`〜`T027`）で `docs/` 同期と `backend` / `frontend` 両モジュールの全テスト・Checkstyle・Spotless をパスさせる
