# Tasks: 親チケットへの子チケットのステータス・工数・進捗率自動反映

**Input**: Design documents from `/specs/014-parent-issue-rollup/`

**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/parent-rollup-api.md`, `quickstart.md`

**Tests**: Constitution Principle III に従い、`backend` および `frontend` の単体・統合テスト（MockMvc / H2）を追加する。

**Organization**: ユーザーストーリー（US1: P1, US2: P2）ごとにフェーズ分割し、US1 単独で MVP として検証可能な構成とする。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイルかつ未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`）
- すべてのタスクに対象ファイルの正確なリポジトリ相対パスを記載

---

## Phase 1: Foundational（リポジトリ・DTO 拡張基盤）

**Purpose**: 子チケット検索・ステータス名解決および `hasChildren` フラグ送受信の共通基盤を整備する。

**⚠️ CRITICAL**: Phase 2 以降のユーザーストーリー実装は本フェーズ完了後に開始する。

- [X] T001 [P] `IssueRepository` に `findByParentId(Long parentId)` および `existsByParentId(Long parentId)` を追加する in `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueRepository.java`
- [X] T002 [P] `IssueStatusRepository` に `findByName(String name)` を追加する in `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueStatusRepository.java`
- [X] T003 [P] `data-model.md` の `IssueResponse.hasChildren`（既定 `false`）に従い、`hasChildren` フィールドと 3 引数 `from(Issue, int, boolean)` ファクトリを追加する（既存 1/2 引数 `from` は `false` 委譲） in `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueResponse.java`
- [X] T004 [P] `data-model.md` の `IssueDto.hasChildren`（既定 `false`）に従い、`hasChildren` フィールドおよび既存 27/28 引数互換コンストラクタ（`hasChildren = false` 委譲）を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`

**Checkpoint**: Backend / Frontend 間で `hasChildren` を後方互換を保ったまま送受信でき、子チケット検索・ステータス名解決が可能な状態になる。

---

## Phase 2: User Story 1 - 子チケットのステータス・工数・進捗率の親チケットへの自動集計 (Priority: P1) 🎯 MVP

**Goal**: 子チケットの作成・更新・削除時に親チケットのステータス・予定工数・進捗率がルールどおり自動再計算・履歴記録され、子チケットを持つ親チケットの編集画面および更新処理で 3 項目が保護されるようにする。

**Independent Test**: 親チケット配下に子チケットを登録・更新した際、ステータス（全新規→新規／全完了＋却下混在→完了／その他→進行中）・予定工数合計・加重平均進捗率・履歴記録・編集画面読み取り専用およびサーバー側保護がすべて動作することで独立検証できる。

### Implementation for User Story 1

- [X] T005 [US1] `IssueRollupService` を新規作成し、`hasChildren(Long)` および親〜全祖先ボトムアップ再計算 `recalculateAncestors`（「却下」除外、全子却下時現状維持、予定工数合計小数 2 桁 `HALF_UP`、加重平均進捗率四捨五入・工数 0 時単純平均、全新規/全完了/進行中ステータス決定、循環参照防止、変化時のみ変更履歴記録）を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueRollupService.java`
- [X] T006 [US1] `IssueService` に `IssueRollupService` を注入し、`findIssue`・`updateIssue` での `hasChildren` 設定、`createIssue` 後の親再計算、`updateIssue` での子持ち親 3 項目保護（エラーにせず無視）および旧親・新親の再計算、`deleteIssue` 後の元親再計算を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T007 [P] [US1] `form.html` を更新し、`isEdit && issue != null && issue.hasChildren` の場合に `statusId` を `disabled`＋送信用 hidden input、`estimatedHours`・`doneRatio` を `readonly` とし自動集計案内文言を表示する in `frontend/src/main/resources/templates/issues/form.html`

### Tests for User Story 1

- [X] T008 [P] [US1] `IssueParentRollupTest` を新規作成し、全子新規→新規、全子完了＋却下混在→完了、混在→進行中、予定工数合計上書き、加重平均進捗率四捨五入、工数 0/未設定時のゼロ除算回避・単純平均、全子却下時現状維持、子持ち親の手動更新保護、`hasChildren` 返却、および変化時のみ変更履歴が記録されることを検証する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueParentRollupTest.java`
- [X] T009 [P] [US1] `IssueParentRollupFormControllerTest` を新規作成し、`hasChildren=true` の編集画面で `statusId` disabled＋hidden、`estimatedHours`・`doneRatio` readonly・自動集計案内が表示され、`hasChildren=false` および新規作成画面では通常編集可能であることを検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueParentRollupFormControllerTest.java`

**Checkpoint**: User Story 1（MVP）が単独で動作し、基本集計・編集保護・履歴記録が Backend / Frontend テストで検証済みとなる。

---

## Phase 3: User Story 2 - 多階層（孫→子→親）の連鎖反映と一括操作・削除・親変更への対応 (Priority: P2)

**Goal**: 3 階層以上のボトムアップ連鎖反映、循環参照安全停止、子削除・親付け替え・親解除、テンプレート一括起票・一括編集・CSV 一括インポートのすべてで一貫した自動反映と親 3 項目保護が動作することを保証する。

**Independent Test**: 3 階層構成の孫更新、循環参照データ、子削除・親付け替え、テンプレート一括起票、一括編集、CSV インポート（UPSERT）のすべてで親・祖先が正しく再計算されエラー・不整合がないことで独立検証できる。

### Implementation & Verification for User Story 2

- [X] T010 [US2] `IssueBulkCsvService` に `IssueRollupService` を注入し、`bulkEditIssues` および `importIssues`（UPSERT 更新）において子持ち親の 3 項目手動変更をエラーにせず無視しつつ他項目を適用し、処理完了後に影響する旧親・新親〜全祖先を一括再計算する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java`
- [X] T011 [US2] `IssueParentRollupTest` に、3 階層（親→子→孫）のボトムアップ連鎖再計算、循環参照の安全終了、子削除・親付け替え・親解除時の旧親/新親再計算、テンプレート一括起票（親子セット化）連携、一括編集および CSV インポート（UPSERT）での子持ち親 3 項目保護＋自動再計算テストを追加する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueParentRollupTest.java`

**Checkpoint**: User Story 1・2 の全受け入れ条件および既存機能との完全互換が確認できる。

---

## Phase 4: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質ゲート）

**Purpose**: プロジェクト規約（`AGENTS.md` / Constitution Principle I〜III）に基づき関連ドキュメントを同期し、全モジュールの自動テスト・Checkstyle・Spotless ゲートを検証する。

- [X] T012 [P] `IssueResponse.hasChildren` および親チケット自動反映・3 項目保護仕様を追記する in `docs/03_interface.md`
- [X] T013 [P] チケット編集画面における子持ち親チケット 3 項目の読み取り専用・自動集計表示仕様を追記する in `docs/04_display.md`
- [X] T014 [P] 親子チケットのステータス・予定工数・進捗率自動反映および編集制限について利用手順を追記する in `docs/11_use_manual.md`
- [X] T015 [P] 親チケット自動反映機能（`014-parent-issue-rollup`）の実装完了内容を追記する in `docs/99_implement.md`
- [X] T016 `backend` および `frontend` の両モジュールで `mvn clean spotless:apply test checkstyle:check spotless:check` を実行し、全テスト PASS・Checkstyle 0 違反・Spotless clean および `specs/014-parent-issue-rollup/quickstart.md` の検証基準を確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1: Foundational (`T001`–`T004`)**: 即時開始可能。4 タスクすべて並列実行可能。
- **Phase 2: User Story 1 (`T005`–`T009`)**: Phase 1 完了後に開始。Backend（`T005`→`T006`→`T008`）と Frontend（`T007`→`T009`）は並列実行可能。
- **Phase 3: User Story 2 (`T010`–`T011`)**: Phase 2 の `T005`・`T008` 完了後に開始。`T010`→`T011` の順に実行。
- **Phase 4: Polish (`T012`–`T016`)**: Phase 2・3 完了後に開始。`T012`〜`T015` は並列実行可能、`T016` は最終ゲート。

### Parallel Opportunities

- **Phase 1**: `T001`, `T002`, `T003`, `T004`（全 4 タスク並列）
- **Phase 2**: Backend ライン（`T005`→`T006`→`T008`）と Frontend ライン（`T007`→`T009`）
- **Phase 4**: ドキュメント 4 ファイル（`T012`〜`T015`）

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（`T001`–`T004`）を完了してリポジトリと DTO 基盤を整備する。
2. Phase 2（`T005`–`T009`）を完了して基本自動集計・親 3 項目保護・履歴記録を動作・検証する。

### Incremental Delivery

1. MVP 完了後、Phase 3（`T010`–`T011`）で一括編集・CSV インポート・多階層連鎖・エッジケースを完成・検証する。
2. Phase 4（`T012`–`T016`）でドキュメント同期と両モジュールの品質ゲート（テスト・Checkstyle・Spotless）を確認する。
