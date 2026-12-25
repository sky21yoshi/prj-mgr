# Tasks: チケット一覧フィルタへの「未クローズ」オプション追加とデフォルト設定

**Input**: Design documents from `/specs/008-issue-open-status-filter/`  
**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/issue-open-status-filter-api.md](contracts/issue-open-status-filter-api.md), [quickstart.md](quickstart.md)

**Tests**: プロジェクト憲法（III. テスト・品質ゲートの遵守）に従い、`backend` および `frontend` の自動テストタスクを含めています。

**Organization**: タスクはユーザーストーリー単位（優先度順: P1 → P2）に整理しており、各ストーリーを独立して実装・検証できます。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`US1`〜`US3`）
- 各タスクに対象ファイルパスを明記

## Path Conventions

- バックエンド Java ソース: `backend/src/main/java/org/parfait/prjmgr/backend/`
- バックエンド テスト: `backend/src/test/java/org/parfait/prjmgr/backend/`
- フロントエンド Java ソース: `frontend/src/main/java/org/parfait/prjmgr/frontend/`
- フロントエンド テンプレート: `frontend/src/main/resources/templates/`
- フロントエンド テスト: `frontend/src/test/java/org/parfait/prjmgr/frontend/`
- ドキュメント: `docs/`（`DDL/`, `DML/` は変更なし）

---

## Phase 1: Foundational（Backend 検索 API 拡張 & Frontend クライアント基盤）

**Purpose**: 全ユーザーストーリーの土台となる `GET /api/issues` の任意 `openOnly` 絞り込みと `BackendApiClient` 連携を整備する

**⚠️ CRITICAL**: ユーザーストーリーの画面実装・結合テストは本フェーズ完了後に着手する

- [x] T001 `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` の `searchIssues` に `data-model.md` §2.1 の `openOnly` パラメータ（`Boolean`、`true` 時に `issue.status.closed = false` を動的 AND 結合、`null`/`false` 時は未絞り込みで後方互換維持）を追加する
- [x] T002 `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java` の `listIssues`（`GET /api/issues`）に `contracts/issue-open-status-filter-api.md` §1 および `data-model.md` §2.1 の任意クエリパラメータ `openOnly` を追加し、`IssueService.searchIssues` へ引き渡す
- [x] T003 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` の `searchIssues` に `data-model.md` §2.1 の `openOnly` を受け取るオーバーロードを追加し、`Boolean.TRUE.equals(openOnly)` 時に `openOnly=true` クエリパラメータを付与する（既存の 8 引数・10 引数オーバーロードは後方互換で維持）

**Checkpoint**: `GET /api/issues?openOnly=true` および `BackendApiClient` 連携が利用可能（`openOnly` 未指定時は従来どおり全件対象）

---

## Phase 2: User Story 1 - デフォルトで未クローズのチケット一覧を表示する (Priority: P1) 🎯 MVP

**Goal**: チケット一覧画面の初回アクセス時・他画面からの一覧遷移時・リセット実行時に、デフォルトで「未クローズ」が選択され未クローズのチケットのみが表示されるようにする

**Independent Test**: ステータス条件を指定せずに `/issues` を開いた際、ステータスセレクトが「未クローズ」選択状態かつ `openOnly=true` で検索され、クローズ済みチケットが除外されることで単独検証できる

- [x] T004 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` の `list` メソッドで `data-model.md` §2.2 の `statusId` を `String` として受け取り、未指定・空白時はデフォルト `"open"`（`openOnly=true`, `statusIdFilter=null`）として `BackendApiClient.searchIssues` を呼び出しモデルへ `statusId="open"` を渡す
- [x] T005 [US1] `frontend/src/main/resources/templates/issues/list.html` のステータスセレクトボックス（`#f-status`）先頭に `value="open"`（`未クローズ`）を配置し、デフォルト選択および「リセット」時の未クローズ復帰を実現する
- [x] T006 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/IssueOpenStatusFilterTest.java` を新規作成し、`GET /api/issues?openOnly=true` で複数クローズステータス（完了・却下等）を除外した未クローズ取得、`openOnly` 未指定時の全件後方互換（FR-010）、および他条件併用を検証する

**Checkpoint**: チケット一覧のデフォルト「未クローズ」表示（MVP）およびバックエンド API テストが単独で動作・検証可能

---

## Phase 3: User Story 2 - 「未クローズ」「すべて」「個別ステータス」を切り替えて絞り込む (Priority: P1)

**Goal**: ステータスフィルタで「未クローズ」「すべて」「任意の個別ステータス（クローズ済み含む）」を正確に切り替えられ、ページング遷移後も選択状態を維持し、不正値指定時は安全に 0 件表示できるようにする

**Independent Test**: `statusId=open`、`statusId=all`、個別ステータス ID、ページングリンク、および不正 `statusId` の各ケースで期待どおりの検索条件・画面選択状態・0 件表示になることで単独検証できる

- [x] T007 [US2] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` の `list` メソッドで `data-model.md` §2.2 の `statusId` における `"all"`（全件対象）、正の整数文字列（個別ステータス ID）、および不正値（0 以下・非数値文字列 → エラーにせず空ページ 0 件返却、FR-009）の分岐を実装する
- [x] T008 [US2] `frontend/src/main/resources/templates/issues/list.html` のステータスセレクトボックスに `value="all"`（`すべて`）および各個別ステータス（`statusId == s.id.toString()` 選択判定）を配置し、ページングリンク（`前へ` / `次へ`）で `statusId` が引き継がれることを確認・整備する
- [x] T009 [US2] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueOpenStatusFilterControllerTest.java` を新規作成し、`GET /issues` のデフォルト `"open"`、`statusId=all`、個別 `statusId`、ページングリンクへの `statusId` 引き継ぎ、および不正 `statusId` 時の安全な 0 件表示を MockMvc で検証する

**Checkpoint**: ステータスフィルタの全選択肢切替・ページング維持・異常系処理が完了

---

## Phase 4: User Story 3 - 他のフィルタ条件と組み合わせて未クローズチケットを絞り込む (Priority: P2)

**Goal**: 「未クローズ」条件と既存のプロジェクト・トラッカー・優先度・担当グループ・キーワード条件を組み合わせた絞り込みおよびリセット動作を自動テストで保証する

**Independent Test**: `statusId=open` と他の任意フィルタ条件を併用した検索で全パラメータが正しく連携され、リセットリンクが `/issues`（デフォルト未クローズ）へ戻ることを単独検証できる

- [x] T010 [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueOpenStatusFilterControllerTest.java` に、プロジェクト・トラッカー・優先度・担当グループ（`unassigned` 含む）・キーワードと `statusId=open` の組み合わせ検索および「リセット」リンク検証テストを追加する

**Checkpoint**: 全ユーザーストーリー（US1〜US3）の実装およびテストが完了

---

## Phase 5: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: プロジェクト規約（`AGENTS.md` / 憲法 I・III）に従い設計ドキュメントを同期し、`backend`・`frontend` 両モジュールでテスト・静的解析・フォーマットチェックを最終検証する

- [x] T011 [P] `docs/01_overview.md`、`docs/03_interface.md`、`docs/04_display.md`、`docs/11_use_manual.md`、`docs/99_implement.md` を最新仕様（`GET /api/issues` の `openOnly` パラメータ、チケット一覧フィルタの「未クローズ」デフォルト化）に合わせて更新する
- [x] T012 `mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check` および `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` を実行し、両モジュールで全 JUnit テスト成功・Checkstyle 違反 0 件・Spotless 違反 0 件を確認する（`quickstart.md` §2 検証）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Foundational)**: 依存なし — 即時開始可能（`T001` → `T002`、`T003` は `T001`/`T002` と並列実行可能）
- **Phase 2 (US1)**, **Phase 3 (US2)**, **Phase 4 (US3)**: Phase 1 完了後に開始可能
  - `frontend/.../IssueController.java`（`T004` → `T007`）、`issues/list.html`（`T005` → `T008`）、`IssueOpenStatusFilterControllerTest.java`（`T009` → `T010`）は同一ファイル編集のため順番に実施
  - `T006`（Backend 統合テスト）は `T001`→`T002` 完了後に Frontend 作業と並列実行可能
- **Phase 5 (Polish)**: 全ユーザーストーリー完了後に実施（`T011` → `T012`）

### Parallel Opportunities

- **Phase 1**: `T001`→`T002`（Backend）と `T003`（Frontend `BackendApiClient`）を並列実行可能
- **Phase 2**: `T004`→`T005`（Frontend）と `T006`（Backend テスト）を並列実行可能

---

## Parallel Example: Foundational 実行

```text
# Phase 1 で以下を並列実行可能:
- Backend: T001 (IssueService.java) -> T002 (IssueController.java)
- Frontend: T003 (BackendApiClient.java)
```

---

## Implementation Strategy

### MVP First（User Story 1）

1. Phase 1（Foundational）を完了
2. Phase 2（US1: デフォルト未クローズ表示 + Backend 統合テスト）を完了
3. **STOP and VALIDATE**: Backend テストとデフォルト未クローズ表示を検証

### Incremental Delivery

1. Foundational → `GET /api/issues?openOnly=true` とクライアント連携の完成
2. + US1 → チケット一覧のデフォルト「未クローズ」表示（MVP）
3. + US2 → 「すべて」・個別ステータス切替・ページング維持・不正値 0 件表示
4. + US3 → 既存フィルタ複合検索の検証
5. + Phase 5 → ドキュメント同期・両モジュールの品質ゲート最終確認
