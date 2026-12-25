# Tasks: チケット更新履歴の項目名・値の日本語ラベル表示

**Input**: Design documents from `/specs/016-issue-journal-ja-labels/`

**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/issue-journal-labels-api.md`, `quickstart.md`

**Tests**: Constitution Principle III に従い、`backend` および `frontend` の自動テスト（MockMvc / H2）を追加する。

**Organization**: ユーザーストーリー（US1: P1, US2: P2）ごとにフェーズ分割し、US1 単独で MVP として検証可能な構成とする。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイルかつ未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`）
- すべてのタスクに対象ファイルの正確なリポジトリ相対パスを記載

---

## Phase 1: Foundational（DTO 後方互換拡張基盤）

**Purpose**: Backend / Frontend 間で日本語整形済み表示行リスト `displayDetails` を既存 `details` との後方互換を保ったまま送受信できるようにする。

**⚠️ CRITICAL**: Phase 2 以降のユーザーストーリー実装は本フェーズ完了後に開始する。

- [X] T001 [P] `data-model.md` の `IssueJournalResponse.displayDetails`（必須・空時 `[]`）に従い、`List<String> displayDetails` フィールド、既存 7 引数互換コンストラクタ（`List.of()` 委譲）、および 2 引数 `from(IssueJournal, List<String>)` ファクトリを追加する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueJournalResponse.java`
- [X] T002 [P] `data-model.md` の `ApiDtos.IssueJournalDto.displayDetails`（必須・空時 `[]`）に従い、`List<String> displayDetails` フィールドおよび既存 7 引数互換コンストラクタ（`List.of()` 委譲）を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`

**Checkpoint**: Backend / Frontend の既存呼び出し元・JSON 契約を壊さずに `displayDetails` を送受信できる状態になる。

---

## Phase 2: User Story 1 - 更新履歴の項目名と値の日本語ラベル表示 (Priority: P1) 🎯 MVP

**Goal**: 過去履歴を含むすべてのチケット変更履歴を、日本語項目名・マスタ名称・ユーザー表示名・グループ名（`（グループ）`付記・担当者 1 行統合）・親チケット `#ID 題名`（権限なし・削除済みは `#ID` フォールバック）・単位付き数値（`%` / `時間`）・「未設定」・「説明を更新しました」としてチケット詳細画面に表示する。

**Independent Test**: 各種フィールド変更履歴・過去履歴・削除済み参照・非公開親チケット・親自動反映履歴を持つチケットの詳細画面および履歴 API を検証し、すべての項目が日本語ラベル・安全なフォールバックで返却・描画されることで独立検証できる。

### Implementation for User Story 1

- [X] T003 [US1] `IssueJournalFormatterService` を新規作成し、履歴一覧から参照 ID（トラッカー・ステータス・優先度・ユーザー・グループ・バージョン・親チケット）を事前バッチ収集して一括解決し、閲覧ユーザー権限に基づく親チケット題名フィルタ、`assigneeId`/`assigneeGroupId` の担当者 1 行統合、`description` の「説明を更新しました」表示、空値「未設定」、単位付記（`%` / `時間`）、および削除済み・未知キーのフォールバック整形を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueJournalFormatterService.java`
- [X] T004 [US1] `IssueService.findJournals` に `IssueJournalFormatterService` を連携し、取得した履歴一覧に対して閲覧ユーザー（`userId`）の権限を考慮した `displayDetails` を付与した `IssueJournalResponse` リストを返却する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T005 [P] [US1] `detail.html` の「履歴・コメント」差分リストを更新し、`j.displayDetails` が存在する場合は日本語整形済み行をそのまま表示し、`displayDetails` が空かつ `j.details` が存在する場合のみ従来のフォールバック表示を行うようにする in `frontend/src/main/resources/templates/issues/detail.html`

### Tests for User Story 1

- [X] T006 [P] [US1] `IssueJournalJapaneseLabelsTest` を新規作成し、過去履歴・全 13 項目の日本語ラベル・マスタ/ユーザー/グループ名称解決・担当者 1 行統合（ユーザー⇔グループ切替、グループ単独）・説明の「説明を更新しました」・空値「未設定」・単位（`%`/`時間`）・閲覧権限のない非公開親チケットの `#ID` フォールバック・削除済み参照/未知キーフォールバック・親自動反映履歴の表示を検証する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueJournalJapaneseLabelsTest.java`
- [X] T007 [P] [US1] `IssueJournalDetailViewTest` を新規作成し、`GET /issues/{id}` において `displayDetails` の日本語ラベルが描画され英語キー名や生 `null` が出ないこと、および `displayDetails` 空時の後方互換フォールバックを検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueJournalDetailViewTest.java`

**Checkpoint**: User Story 1（MVP）が Backend / Frontend 双方で完結し、過去履歴を含むすべての履歴表示が日本語ラベル・権限境界付きで検証済みとなる。

---

## Phase 3: User Story 2 - 単体チケット編集時の全 13 項目の履歴記録 (Priority: P2)

**Goal**: 単体チケット編集（`PUT /api/issues/{id}`）においても、一括編集・CSV 更新と同じ全 13 項目の変更差分を漏れなく記録し、変更なし＆コメント空時は空履歴を作成しないようにする。

**Independent Test**: 単体チケット編集でトラッカー・優先度・説明・対象バージョン・親チケット・開始日・期日・予定工数などを変更した際にすべての差分が記録・日本語表示され、変更なし保存では履歴が増えないことで独立検証できる。

### Implementation & Verification for User Story 2

- [X] T008 [US2] `IssueService.updateIssue` の差分記録対象を全 13 項目（`trackerId`, `statusId`, `priorityId`, `subject`, `description`, `assigneeId`, `assigneeGroupId`, `versionId`, `parentId`, `startDate`, `dueDate`, `estimatedHours`, `doneRatio`）へ拡張し、数値スケール差による偽差分回避・子持ち親 3 項目保護維持・変更なし＆コメント空時の履歴非作成を保証する in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T009 [US2] `IssueJournalJapaneseLabelsTest` に、単体チケット編集で全 13 項目を変更した際の差分記録および日本語 `displayDetails` 出力検証、ならびに変更なし・コメント空保存時に不要な履歴が増えないことのテストを追加する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueJournalJapaneseLabelsTest.java`

**Checkpoint**: User Story 1・2 の全受け入れ条件および既存機能との完全互換が確認できる。

---

## Phase 4: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質ゲート）

**Purpose**: プロジェクト規約（`AGENTS.md` / Constitution Principles I〜III）に基づき設計書・マニュアルを同期し、全モジュールの自動テスト・Checkstyle・Spotless ゲートを検証する。

- [X] T010 [P] `GET /api/issues/{id}/journals` の `displayDetails` 仕様および `PUT /api/issues/{id}` の全 13 項目履歴記録仕様を追記する in `docs/03_interface.md`
- [X] T011 [P] チケット詳細画面の「履歴・コメント」欄における日本語ラベル・担当者 1 行統合・説明簡潔表示仕様を追記する in `docs/04_display.md`
- [X] T012 [P] チケット変更履歴の日本語表示および単体編集での全項目記録について利用手順を更新する in `docs/11_use_manual.md`
- [X] T013 [P] チケット更新履歴の日本語ラベル表示・全項目記録（`016-issue-journal-ja-labels`）の実装完了内容を追記する in `docs/99_implement.md`
- [X] T014 `backend` および `frontend` の両モジュールで `mvn clean spotless:apply test checkstyle:check spotless:check` を実行し、全テスト PASS・Checkstyle 0 違反・Spotless clean および `specs/016-issue-journal-ja-labels/quickstart.md` の検証基準を確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1: Foundational (`T001`–`T002`)**: 即時開始可能。2 タスク並列実行可能。
- **Phase 2: User Story 1 (`T003`–`T007`)**: Phase 1 完了後に開始。Backend ライン（`T003`→`T004`→`T006`）と Frontend ライン（`T005`→`T007`）は並列実行可能。
- **Phase 3: User Story 2 (`T008`–`T009`)**: Phase 2 の `T004`・`T006` 完了後に開始。`T008`→`T009` の順に実行。
- **Phase 4: Polish (`T010`–`T014`)**: Phase 2・3 完了後に開始。`T010`〜`T013` は並列実行可能、`T014` は最終品質ゲート。

### Parallel Opportunities

- **Phase 1**: `T001`（Backend DTO）と `T002`（Frontend DTO）
- **Phase 2**: Backend（`T003`→`T004`→`T006`）と Frontend（`T005`→`T007`）
- **Phase 4**: ドキュメント 4 ファイル（`T010`〜`T013`）

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（`T001`–`T002`）で DTO を後方互換を保って拡張する。
2. Phase 2（`T003`–`T007`）で既存過去履歴を含む日本語ラベル表示・権限チェック・担当者 1 行統合・説明簡潔表示を動作・検証する。

### Incremental Delivery

1. MVP 完了後、Phase 3（`T008`–`T009`）で単体チケット編集の全 13 項目履歴記録を追加・検証する。
2. Phase 4（`T010`–`T014`）で設計書・マニュアル 4 ファイルを同期し、両モジュールのテスト・Checkstyle・Spotless ゲートを完了する。
