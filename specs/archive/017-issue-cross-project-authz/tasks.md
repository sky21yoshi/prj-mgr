# Tasks: チケットの親チケット・バージョン・関連チケット指定におけるプロジェクト認可チェック強化

**Input**: Design documents from `/specs/017-issue-cross-project-authz/`

**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/cross-project-authz-api.md`, `quickstart.md`

**Tests**: Constitution Principle III に従い、全 4 経路の `parentId` IDOR 拒否・`versionId` 所属一致・`addRelation` 閲覧権限を検証する Backend 統合テストを追加する。

**Organization**: DB スキーマ・DTO・Frontend の変更は不要なため、ユーザーストーリー（US1: P1, US2: P2）ごとにフェーズ分割し、US1 単独で MVP として検証可能な構成とする。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイルかつ未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`）
- すべてのタスクに対象ファイルの正確なリポジトリ相対パスを記載

---

## Phase 1: User Story 1 - 権限のない親チケットへの紐付けおよび自動ロールアップ改ざんの防止 (Priority: P1) 🎯 MVP

**Goal**: 単体作成・単体更新・テンプレート一括起票・CSV インポートの全 4 経路で、`parentId` が新規設定または変更される際に親チケット所属プロジェクトの `ISSUE_EDIT` 権限を検証し、権限不足時は `403 Forbidden` で拒否してロールアップ改ざん（Cross-Project IDOR）を完全に防止する。

**Independent Test**: 権限のない非公開プロジェクトのチケット ID を `parentId` に指定した単体作成・単体更新・テンプレート一括起票・CSV インポートがすべて `403 Forbidden` で拒否され、非公開親チケットが一切変更されないこと、および権限あり親指定・既存親維持更新は正常成功することで独立検証できる。

### Implementation for User Story 1

- [X] T001 [US1] `data-model.md` の `IssueRequest.parentId` 不変条件に従い、`createIssue` での `parentId` 指定時および `updateIssue` での `parentId` 新規設定・変更時に、親チケット所属プロジェクトの `ISSUE_EDIT` 権限を `AuthorizationService` で検証する（既存親維持更新は許可、非公開題名等はエラーに含めない） in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T002 [P] [US1] `data-model.md` の `BulkIssueCreateRequest.parentId` 不変条件に従い、`bulkCreateIssues` の全件作成ループ前で、指定された親チケット所属プロジェクトの `ISSUE_EDIT` 権限を検証し、権限不足時は 0 件登録で `403 Forbidden` を返す in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueTemplateService.java`
- [X] T003 [P] [US1] `data-model.md` の `IssueCsvImportRow.parentId` 不変条件に従い、`importIssues` で新規行の `parentId` 指定時および UPSERT 更新行の `parentId` 新規設定・変更時に親チケット所属プロジェクトの `ISSUE_EDIT` 権限を検証し、権限不足時は全件ロールバックで `403 Forbidden` を返す in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java`

### Tests for User Story 1

- [X] T004 [US1] `IssueCrossProjectAuthzTest` を新規作成し、権限のない非公開プロジェクト親チケットへの単体作成・単体更新・テンプレート一括起票・CSV インポートがすべて `403 Forbidden` で拒否され非公開親のステータス/工数/進捗率/履歴が変わらないこと（エラー本文に非公開題名を含まないこと）、および権限あり親指定・既存親維持更新が成功することを検証する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueCrossProjectAuthzTest.java`

**Checkpoint**: User Story 1（MVP）により全 4 経路の Cross-Project IDOR が完全に遮断され、統合テストで検証済みとなる。

---

## Phase 2: User Story 2 - 対象バージョン所属プロジェクト整合チェックと関連チケット閲覧権限チェックの徹底 (Priority: P2)

**Goal**: 単体チケット作成・更新時の `versionId` 所属プロジェクト一致チェック（プロジェクト移動含む・管理者含む）、および関連チケット追加時の関連先チケット閲覧権限チェックを実装し、全経路の認可・データ整合性境界を統一する。

**Independent Test**: 単体作成・単体更新（プロジェクト移動含む）での別プロジェクト `versionId` 指定が `400 Bad Request` で拒否されること、および関連チケット追加での非公開関連先指定が `403 Forbidden` で拒否され閲覧権限あり関連先は成功することで独立検証できる。

### Implementation & Verification for User Story 2

- [X] T005 [US2] `data-model.md` の `IssueRequest.versionId` および `IssueRelationRequest.issueToId` 不変条件に従い、`applyIssueFields` にバージョンの対象プロジェクト所属一致検証（不一致時は `IllegalArgumentException` → `400 Bad Request`）、`addRelation` に関連先チケット所属プロジェクトの閲覧権限検証（`requireProjectView` → `403 Forbidden`）を追加する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T006 [US2] `IssueCrossProjectAuthzTest` に、単体作成・更新（プロジェクト移動含む、システム管理者含む）での別プロジェクト `versionId` 拒否（`400 Bad Request`）、および `addRelation` での権限なし非公開関連先拒否（`403 Forbidden`）・閲覧権限あり関連先成功のテストを追加する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueCrossProjectAuthzTest.java`

**Checkpoint**: User Story 1・2 の全認可・整合性チェックが完了し、既存機能との互換性が確認できる。

---

## Phase 3: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質ゲート）

**Purpose**: プロジェクト規約（`AGENTS.md` / Constitution Principles I〜III）に基づき設計書を同期し、全モジュールのテスト・Checkstyle・Spotless ゲートを検証する。

- [X] T007 [P] `POST/PUT /api/issues`、`POST /api/issue-templates/{id}/bulk-create`、`POST /api/issues/import`、`POST /api/issues/{id}/relations` の `parentId`・`versionId`・関連先閲覧権限の認可・整合性仕様を追記する in `docs/03_interface.md`
- [X] T008 [P] 親子チケット・関連チケット・バージョンのプロジェクト横断認可チェック強化（`017-issue-cross-project-authz`）の実装状況を追記する in `docs/99_implement.md`
- [X] T009 `backend` および `frontend` の両モジュールで `mvn clean spotless:apply test checkstyle:check spotless:check`（frontend は回帰確認）を実行し、全テスト PASS・Checkstyle 0 違反・Spotless clean および `specs/017-issue-cross-project-authz/quickstart.md` の検証基準を確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1: User Story 1 (`T001`–`T004`)**: 即時開始可能。`T001`, `T002`, `T003` は異なるファイルのため並列実行可能、完了後に `T004`。
- **Phase 2: User Story 2 (`T005`–`T006`)**: `T001`（同一ファイル `IssueService.java`）完了後に `T005`、`T004` 完了後に `T006`。
- **Phase 3: Polish (`T007`–`T009`)**: Phase 1・2 完了後に開始。`T007` と `T008` は並列実行可能、`T009` は最終品質ゲート。

### Parallel Opportunities

- **Phase 1**: `T001`（`IssueService`）, `T002`（`IssueTemplateService`）, `T003`（`IssueBulkCsvService`）
- **Phase 3**: `T007`（`docs/03_interface.md`）と `T008`（`docs/99_implement.md`）

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（`T001`–`T004`）で全 4 経路の `parentId` 認可チェックとセキュリティ統合テストを完了し、Cross-Project IDOR を即時遮断する。

### Incremental Delivery

1. MVP 完了後、Phase 2（`T005`–`T006`）で `versionId` 所属一致チェックと `addRelation` 閲覧権限チェックを追加・検証する。
2. Phase 3（`T007`–`T009`）で設計書同期と両モジュールの品質ゲート（テスト・Checkstyle・Spotless）を確認する。
