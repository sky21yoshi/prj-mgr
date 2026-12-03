---

description: "チケット一覧画面の担当グループ絞り込みフィルター実装タスクリスト"
---

# Tasks: チケット一覧画面の担当グループ絞り込みフィルター

**Input**: Design documents from `/specs/001-issue-group-filter/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/issue-group-filter-contract.md, quickstart.md

**Tests**: プロジェクト憲法（原則 III）に基づき、バックエンドおよびフロントエンドの統合テスト・品質ゲート（JUnit / Checkstyle / Spotless）を含みます。

**Organization**: ユーザーストーリー単位（US1: 担当グループ・未設定での基本絞り込み、US2: 複合検索とページング保持）で独立して実装・テストできるよう構成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（対象ファイルが異なり、未完了タスクへの依存がない）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`）
- 各タスクに対象ファイルの正確なリポジトリ相対パスを記載

## Phase 1: Setup（事前確認）

**Purpose**: 既存ベースラインと設計契約の確認

- [X] T001 既存のバックエンド・フロントエンドビルドおよびテストベースラインを確認する（`backend/pom.xml`, `frontend/pom.xml`）
- [X] T002 [P] 既存実装と設計契約の差分を確認する（`specs/001-issue-group-filter/data-model.md`, `specs/001-issue-group-filter/contracts/issue-group-filter-contract.md`）

---

## Phase 2: Foundational（共通基盤・ブロッキング前提）

**Purpose**: バックエンド API の `unassignedGroup` 対応およびフロントエンド API クライアントの拡張（US1・US2 双方の前提）

**⚠️ CRITICAL**: ユーザーストーリーの画面実装・テストより先に完了させること

- [X] T003 [P] `IssueService.searchIssues` に `Boolean unassignedGroup` 判定（`true` 時は `data-model.md` の `Issue.assigneeGroup` が `IS NULL`、それ以外は `Issue.assigneeGroup` ID 一致）を追加する（`backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`）
- [X] T004 `IssueController.listIssues` に `@RequestParam(required = false) Boolean unassignedGroup` を追加してサービスへ渡す（T003 完了後、`backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java`）
- [X] T005 [P] `BackendApiClient.searchIssues` に `Long assigneeGroupId` および `Boolean unassignedGroup` 引数とクエリパラメータ付与を追加する（`frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`）

**Checkpoint**: `GET /api/issues` および `BackendApiClient.searchIssues` が特定グループ・未設定の双方を扱える状態

---

## Phase 3: User Story 1 - 担当グループによるチケット一覧の絞り込み (Priority: P1) 🎯 MVP

**Goal**: チケット一覧画面で「すべて」「未設定」または登録済みグループを選択して絞り込み・解除でき、選択状態が保持されるようにする

**Independent Test**: 複数グループのチケットと未設定チケットが存在する状態で、`/issues` の「担当グループ」ドロップダウンから特定グループまたは「未設定」を選択して絞り込み・解除を行い、該当チケットのみが表示され選択値が維持されることを確認できる

### Tests for User Story 1

- [X] T006 [P] [US1] `GET /api/issues?assigneeGroupId={id}` および `GET /api/issues?unassignedGroup=true` の絞り込み結果を検証する統合テストを追加する（`backend/src/test/java/org/parfait/prjmgr/backend/BackendApiIntegrationTest.java`）
- [X] T007 [P] [US1] `GET /issues` で `groups` 属性・選択肢描画、グループ指定絞り込み、`unassigned` 指定絞り込み、および不正文字列時の安全な 0 件フォールバックを検証するテストを追加する（`frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java`）

### Implementation for User Story 1

- [X] T008 [US1] `IssueController.list` に `assigneeGroupId`（`String`）の受け取り、`"unassigned"`・数値文字列・不正文字列の安全な変換、および `groups`（`data-model.md` の `UserGroup.id`, `UserGroup.name`）・`assigneeGroupId` モデル設定を実装する（`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java`）
- [X] T009 [US1] チケット一覧画面の検索フォームに「担当グループ」セレクトボックス（`すべて`, `未設定`, および `groups` の各グループと `th:selected` 保持）を追加する（`frontend/src/main/resources/templates/issues/list.html`）

**Checkpoint**: User Story 1 が単体で動作・テスト可能な MVP 状態

---

## Phase 4: User Story 2 - 他のフィルター条件との組み合わせおよびページング保持 (Priority: P2)

**Goal**: 担当グループ条件を既存の検索条件と AND 結合でき、複数ページの遷移時にも担当グループ条件が維持されるようにする

**Independent Test**: 担当グループとステータス等を同時に指定した検索で AND 結合された結果のみが表示され、「前へ」「次へ」リンクの URL および遷移後画面に `assigneeGroupId` が保持されることを確認できる

### Tests for User Story 2

- [X] T010 [P] [US2] 担当グループ・`unassignedGroup` と既存条件（`statusId` 等）の複合検索、および非管理者ユーザーの閲覧権限フィルタ維持を検証するテストを追加する（`backend/src/test/java/org/parfait/prjmgr/backend/BackendApiIntegrationTest.java`）
- [X] T011 [P] [US2] 複合条件指定時の `BackendApiClient.searchIssues` 呼び出しおよびページネーションリンク（前へ・次へ）への `assigneeGroupId` 引き継ぎを検証するテストを追加する（`frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java`）

### Implementation for User Story 2

- [X] T012 [US2] チケット一覧画面のページネーションリンク（「前へ」「次へ」）の `th:href` に `assigneeGroupId=${assigneeGroupId}` を追加する（`frontend/src/main/resources/templates/issues/list.html`）

**Checkpoint**: User Story 1 および User Story 2 の双方が独立して動作・テスト可能な状態

---

## Phase 5: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質検証）

**Purpose**: 設計ドキュメントの同期更新と憲法準拠の全自動チェック実行

- [X] T013 [P] API 仕様書の `GET /api/issues` クエリパラメータ一覧に `unassignedGroup` の仕様を追記する（`docs/03_interface.md`）
- [X] T014 [P] 画面レイアウト定義書および利用マニュアルにチケット一覧の担当グループフィルター（「すべて」「未設定」・グループ選択）を追記する（`docs/04_display.md`, `docs/11_use_manual.md`）
- [X] T015 `specs/001-issue-group-filter/quickstart.md` に従い `mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check` および `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` を実行し、全テスト成功・Checkstyle 違反 0 件・Spotless クリーンを確認する（`backend/pom.xml`, `frontend/pom.xml`）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即時開始可能
- **Phase 2 (Foundational)**: Phase 1 完了後に開始 — US1・US2 の全タスクをブロック
- **Phase 3 (User Story 1 - P1)**: Phase 2 完了後に開始
- **Phase 4 (User Story 2 - P2)**: Phase 2 完了後に開始（`list.html` の編集のみ T009 の後が望ましい）
- **Phase 5 (Polish)**: Phase 3・Phase 4 完了後に実施（ドキュメント T013・T014 は実装と並列でも可能だが、最終検証 T015 は全変更完了後に実行）

### Parallel Opportunities

- **Phase 2**: `T003`（Backend Service）と `T005`（Frontend Client）は別モジュールのため並列実行可能
- **Phase 3**: `T006`（Backend Test）と `T007`（Frontend Test）は並列実行可能
- **Phase 4**: `T010`（Backend Test）と `T011`（Frontend Test）は並列実行可能
- **Phase 5**: `T013`（API 仕様書）と `T014`（画面定義書・利用マニュアル）は並列実行可能

---

## Parallel Example: Foundational & User Story 1

```text
# Phase 2 の並列実行例:
Task: T003 backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java
Task: T005 frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java

# Phase 3 テストの並列実行例:
Task: T006 backend/src/test/java/org/parfait/prjmgr/backend/BackendApiIntegrationTest.java
Task: T007 frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）および Phase 2（Foundational: `T003`〜`T005`）を完了する
2. Phase 3（User Story 1: `T006`〜`T009`）を完了し、単体グループおよび「未設定」での絞り込みが動作することを検証する

### Incremental Delivery

1. MVP（US1）完了後、Phase 4（User Story 2: `T010`〜`T012`）で複合検索・ページング保持を仕上げる
2. Phase 5（`T013`〜`T015`）で `docs/` 同期と `backend` / `frontend` 両モジュールの全テスト・Checkstyle・Spotless をパスさせる
