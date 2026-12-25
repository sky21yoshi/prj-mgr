# Tasks: チケット一覧の親子チケット階層表示改善

**Input**: Design documents from `/specs/012-issue-list-hierarchy/`

**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/issues-hierarchy-api.md`, `quickstart.md`

**Tests**: Constitution Principle III に従い、`backend` および `frontend` の単体・統合テスト（MockMvc / H2）を追加・更新する。

**Organization**: ユーザーストーリー（US1: P1, US2: P2）ごとにフェーズ分割し、US1 単独で MVP として検証可能な構成とする。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイルかつ未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`）
- すべてのタスクに対象ファイルの正確なリポジトリ相対パスを記載

---

## Phase 1: Foundational（共通 DTO・API クライアント基盤）

**Purpose**: 全ユーザーストーリーの前提となるレスポンス DTO の `depth` 追加およびフロントエンド API クライアントの `hierarchical` パラメータ送信基盤を整備する。

**⚠️ CRITICAL**: Phase 2 以降のユーザーストーリー実装は本フェーズ完了後に開始する。

- [X] T001 [P] `data-model.md` の `IssueResponse.depth`（`>= 0`、既定 `0`）に従い、`depth` フィールドと `from(Issue, int depth)` ファクトリを追加（既存 `from(Issue)` は `depth = 0` へ委譲）する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueResponse.java`
- [X] T002 [P] `data-model.md` の `IssueDto.depth`（既定 `0`）に従い、`depth` フィールド、既存 27 引数互換コンストラクタ（`depth = 0` 委譲）、および視覚上限 5 段を返す `visualDepth()` メソッドを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [X] T003 `contracts/issues-hierarchy-api.md` に従い、`hierarchical` クエリパラメータを受け取る 14 引数 `searchIssues` オーバーロードを追加し、既存オーバーロードは `hierarchical = null`（フラット維持）へ委譲する in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: Backend / Frontend 間で `hierarchical` クエリと `depth` フィールドを後方互換を保ったまま送受信できる状態になる。

---

## Phase 2: User Story 1 - 親チケット直下への子チケット配置とインデント表示 (Priority: P1) 🎯 MVP

**Goal**: チケット一覧画面を開いたとき、親チケットの直下に紐づく子チケット（3 階層以上の孫チケットを含む）が連続配置され、階層の深さに応じたインデント（視覚上限 5 段）および `└` 記号で親子関係を一目で識別できるようにする。

**Independent Test**: 親チケット A、子チケット A-1・A-2、孫チケット A-1-1、および独立したチケット B が存在する状態でチケット一覧を取得・表示したとき、親 A（`depth=0`）の直下に子・孫が連続して配置され、`depth >= 1` の行に `issue-row-child`・`└` 記号・段階的インデントが付与されることで独立検証できる。

### Implementation for User Story 1

- [X] T004 [US1] `IssueService` に `hierarchical` パラメータ付き `searchIssues` オーバーロードを追加し、`hierarchical=true` 時は一致全件を `updatedAt DESC, id DESC` で取得して決定論的ツリー構築・反復 DFS（循環参照の安全回収を含む）および `PageImpl` スライスで返却する処理を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T005 [US1] `IssueController.listIssues` に `hierarchical` クエリパラメータ（`@RequestParam(required = false) Boolean hierarchical`）を追加し `IssueService.searchIssues` へ引き渡す in `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java`
- [X] T006 [P] [US1] 子チケット行（`.issue-row-child`）、題名セルの階層インデント（`.issue-subject-cell`、CSS 変数 `--issue-depth` による `1.25rem` 単位の左余白）、および階層記号（`.issue-hierarchy-indicator`）のスタイルを追加する in `frontend/src/main/resources/static/css/style.css`
- [X] T007 [US1] `IssueController.list` のチケット一覧取得呼び出しを `hierarchical = Boolean.TRUE` 指定の 14 引数 `apiClient.searchIssues` へ統一する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java`
- [X] T008 [US1] `list.html` のチケット行および題名セルを更新し、`depth > 0` の行に `issue-row-child` クラス・`data-depth` 属性・`--issue-depth`（`i.visualDepth()`）および `<span class="issue-hierarchy-indicator" aria-hidden="true">└</span>` を付与する in `frontend/src/main/resources/templates/issues/list.html`

### Tests for User Story 1

- [X] T009 [P] [US1] `IssueHierarchySearchTest` を新規作成し、`hierarchical=true` 時の親直下配置・3 階層（親→子→孫）・同一階層内の更新日時降順/同値時 ID 降順・`hierarchical=false`/未指定時のフラット後方互換を検証する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueHierarchySearchTest.java`
- [X] T010 [P] [US1] `IssueListHierarchyControllerTest` を新規作成し、`GET /issues` の `hierarchical=true` 送信、`depth=0` の通常表示、`depth>=1` の `issue-row-child`・`└` 記号・`--issue-depth` 設定、および 6 階層以上の視覚上限 5 段固定を検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/IssueListHierarchyControllerTest.java`

**Checkpoint**: User Story 1（MVP）が単独で動作し、Backend / Frontend の主要階層表示テストがパスする。

---

## Phase 3: User Story 2 - 絞り込み・ページング・一括操作と階層表示の両立 (Priority: P2)

**Goal**: 絞り込み検索（親チケット除外時の子トップレベル昇格）、20 件超のページング境界跨ぎ（補助表示なしのインデント維持）、循環参照・権限外親の安全表示、およびチェックボックス一括操作が階層表示と矛盾なく動作することを保証する。

**Independent Test**: フィルタによる親除外・20 件超のページ跨ぎ・循環参照データ・チェックボックス一括操作を含むシナリオで、重複・欠落・エラーがなく既存機能すべてが回帰なく動作することで独立検証できる。

### Verification & Regression Updates for User Story 2

- [X] T011 [P] [US2] `IssueHierarchySearchTest` に、フィルタ条件で親が除外された子のトップレベル（`depth=0`）表示、20 件超のページ境界跨ぎ（次ページ先頭子の `depth` 維持・全件重複/欠落なし）、循環参照（`A -> B -> A`）・自己参照・閲覧権限外プロジェクトの親参照の安全表示テストを追加する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueHierarchySearchTest.java`
- [X] T012 [P] [US2] `FrontendControllersTest` のチケット一覧検索モックおよび検証呼び出しを `hierarchical=Boolean.TRUE` 対応の 14 引数 `searchIssues` へ追従更新し、あわせて `HomeController` 経由の `searchIssues` がフラット維持（既存 8 引数オーバーロード）であることを確認する in `frontend/src/test/java/org/parfait/prjmgr/frontend/FrontendControllersTest.java`
- [X] T013 [P] [US2] `IssueOpenStatusFilterControllerTest` のチケット一覧検索モックおよび検証呼び出しを `hierarchical=Boolean.TRUE` 対応の 14 引数 `searchIssues` へ追従更新する in `frontend/src/test/java/org/parfait/prjmgr/frontend/IssueOpenStatusFilterControllerTest.java`
- [X] T014 [P] [US2] `IssueUnifiedAssigneeControllerTest` のチケット一覧検索モックおよび検証呼び出しを `hierarchical=Boolean.TRUE` 対応の 14 引数 `searchIssues` へ追従更新する in `frontend/src/test/java/org/parfait/prjmgr/frontend/IssueUnifiedAssigneeControllerTest.java`
- [X] T015 [US2] `IssueListHierarchyControllerTest` に、ページ境界跨ぎ子チケットで親補助表示を行わずインデント・記号のみ維持すること、チェックボックス（`.issue-select-checkbox`, `#issue-select-all`）・一括編集／CSV エクスポートフォームおよびページングリンクが階層表示と共存することを検証するテストを追加する in `frontend/src/test/java/org/parfait/prjmgr/frontend/IssueListHierarchyControllerTest.java`

**Checkpoint**: User Story 1・2 の全受け入れ条件および既存テストとの完全互換が確認できる。

---

## Phase 4: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質ゲート）

**Purpose**: プロジェクト規約（`AGENTS.md` / Constitution Principle I〜III）に基づき関連ドキュメントを同期し、全モジュールの自動テスト・Checkstyle・Spotless ゲートを検証する。

- [X] T016 [P] `GET /api/issues` の `hierarchical` クエリパラメータ仕様およびレスポンスの `depth` フィールドを追記する in `docs/03_interface.md`
- [X] T017 [P] チケット一覧画面の親子階層表示（親直下配置・インデント・`└` 記号・上限 5 段・フィルタ親除外時/ページ跨ぎ時挙動）を追記する in `docs/04_display.md`
- [X] T018 [P] チケット一覧の親子階層表示の見方および絞り込み・ページング・一括操作時の挙動を追記する in `docs/11_use_manual.md`
- [X] T019 [P] チケット一覧の親子階層表示改善（`012-issue-list-hierarchy`）の実装完了内容を追記する in `docs/99_implement.md`
- [X] T020 `backend` および `frontend` の両モジュールで `mvn spotless:apply test checkstyle:check spotless:check` を実行し、全テスト PASS・Checkstyle 0 違反・Spotless clean および `specs/012-issue-list-hierarchy/quickstart.md` の検証基準を確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1: Foundational (`T001`–`T003`)**: 即時開始可能。`T001` と `T002` は並列実行可能、`T003` は `T002` 完了後に実行。
- **Phase 2: User Story 1 (`T004`–`T010`)**: Phase 1 完了後に開始。
  - Backend: `T004` → `T005` → `T009`
  - Frontend: `T006`（並列可）, `T007` → `T008` → `T010`
- **Phase 3: User Story 2 (`T011`–`T015`)**: Phase 2 完了後に開始。`T011`, `T012`, `T013`, `T014` は並列実行可能、`T015` は `T010` 完了後に実行。
- **Phase 4: Polish (`T016`–`T020`)**: Phase 3 完了後に開始。`T016`–`T019` は並列実行可能、`T020` は全タスク完了後の最終ゲート。

### Parallel Opportunities

- **Phase 1**: `T001`（Backend DTO）と `T002`（Frontend DTO）を並列実行可能。
- **Phase 2**: Backend 側（`T004`→`T005`→`T009`）と Frontend 側（`T006`, `T007`→`T008`→`T010`）を並列実行可能。
- **Phase 3**: `T011`（Backend エッジケーステスト）と `T012`・`T013`・`T014`（Frontend 既存テスト追従）を並列実行可能。
- **Phase 4**: `T016`〜`T019` のドキュメント更新 4 ファイルを並列実行可能。

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（`T001`–`T003`）を完了して DTO と API クライアント基盤を整備する。
2. Phase 2（`T004`–`T010`）を完了し、親子・3 階層表示とインデント表示を動作させテストする。
3. **STOP & VALIDATE**: Backend・Frontend の基本階層テストがパスすることを確認する。

### Incremental Delivery

1. MVP（Phase 1 + Phase 2）完了後、Phase 3（`T011`–`T015`）でエッジケース検証および既存テスト追従を完了する。
2. Phase 4（`T016`–`T020`）でドキュメント同期と全モジュールのテスト・Lint 最終確認を行う。
