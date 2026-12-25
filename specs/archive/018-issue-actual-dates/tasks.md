---

description: "チケット日付項目の名称変更および開始日・完了日の追加と自動入力の実装タスクリスト"
---

# Tasks: チケット日付項目の名称変更および開始日・完了日の追加と自動入力

**Input**: Design documents from `/specs/018-issue-actual-dates/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/api-and-csv-contract.md`, `quickstart.md`

**Tests**: 憲法 III（テスト・品質ゲートの遵守）に従い、各ユーザーストーリーの単体テスト・統合テストおよび Checkstyle / Spotless 検証タスクを含めています。

**Organization**: タスクはユーザーストーリー単位（US1 → US2 → US3）で構成されており、各ストーリーを独立して実装・検証できます。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`US1`, `US2`, `US3`）
- すべてのタスクに具体的なファイルパスを含めています

## Path Conventions

- **DDL**: `DDL/`
- **Backend**: `backend/src/main/java/org/parfait/prjmgr/backend/`, `backend/src/test/java/org/parfait/prjmgr/backend/`
- **Frontend**: `frontend/src/main/java/org/parfait/prjmgr/frontend/`, `frontend/src/main/resources/templates/`, `frontend/src/test/java/org/parfait/prjmgr/frontend/`
- **Docs**: `docs/`

---

## Phase 1: Setup (DDL・マイグレーション準備)

**Purpose**: データベーススキーマ定義の更新および既存環境向け冪等マイグレーション SQL の整備

- [X] T001 `DDL/01_create_tables.sql` の `issues` テーブルに `specs/018-issue-actual-dates/data-model.md` の `Issue.actualStartDate`（`actual_start_date`）および `Issue.actualEndDate`（`actual_end_date`）カラムを追加する
- [X] T002 [P] 既存 PostgreSQL 18 環境向けの冪等マイグレーション SQL（`ALTER TABLE issues ADD COLUMN IF NOT EXISTS actual_start_date DATE;` および `actual_end_date DATE;`）を `DDL/05_add_issue_actual_dates.sql` に新規作成する

---

## Phase 2: Foundational (共通エンティティ・DTO・自動入力＆検証サービス基盤)

**Purpose**: 全ユーザーストーリーの前提となるエンティティ、主要 DTO、およびステータス連動自動入力・日付前後検証の共通ロジックを構築する

**⚠️ CRITICAL**: 本フェーズ完了後に各ユーザーストーリーの実装を開始する

- [X] T003 `backend/src/main/java/org/parfait/prjmgr/backend/entity/Issue.java` に `specs/018-issue-actual-dates/data-model.md` の `Issue.actualStartDate`・`Issue.actualEndDate` フィールドと getter/setter を追加する
- [X] T004 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueRequest.java` に `specs/018-issue-actual-dates/data-model.md` の `Issue.actualStartDate`・`Issue.actualEndDate` フィールドを追加する
- [X] T005 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueResponse.java` に `actualStartDate`・`actualEndDate` フィールドを追加し `from(...)` ファクトリメソッドを更新する
- [X] T006 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` の `IssueDto`・`IssueExportRowDto`・`IssueCsvImportRowDto` に `actualStartDate`・`actualEndDate` フィールドを追加する
- [X] T007 [P] `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueActualDateService.java` を新規作成し、`specs/018-issue-actual-dates/data-model.md` の `Issue.startDate`・`Issue.dueDate`・`Issue.actualStartDate`・`Issue.actualEndDate` の前後関係バリデーション、実績日付の未来日正規化（`> today` を未入力扱い）、および JST 基準のステータス連動自動入力ロジック（却下除外・再完了時上書き・手動指定優先・空欄補完）を実装する

**Checkpoint**: エンティティ・主要 DTO・共通自動入力サービスが揃い、各ユーザーストーリーの実装を開始可能

---

## Phase 3: User Story 1 - 「開始予定日」への名称変更と「開始日」「完了日」の記録・閲覧 (Priority: P1) 🎯 MVP

**Goal**: 既存「開始日」を「開始予定日」へ名称変更しつつ既存データを引き継ぎ、新たに「開始日」「完了日」を作成・編集・詳細・一覧（3 列追加）・更新履歴（日本語ラベル）で記録・閲覧できるようにする

**Independent Test**: 既存の開始日が設定されたチケットの詳細・編集・一覧画面を開いたとき「開始予定日」として既存値が表示され、「開始日」「完了日」を入力・保存・一覧表示でき、更新履歴にも「開始予定日」「開始日」「完了日」の日本語ラベルで表示されることで独立して検証できる

### Implementation for User Story 1

- [X] T008 [US1] `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` の作成・更新処理で `actualStartDate`・`actualEndDate` の永続化、`specs/018-issue-actual-dates/data-model.md` の `Issue.startDate`/`Issue.dueDate` および `Issue.actualStartDate`/`Issue.actualEndDate` の前後関係検証呼び出し、および更新履歴差分（`actualStartDate`・`actualEndDate`）の記録を実装する
- [X] T009 [P] [US1] `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueJournalFormatterService.java` の `formatFieldLabel(...)` を更新し、`startDate` → `開始予定日`、`actualStartDate` → `開始日`、`actualEndDate` → `完了日` へマッピングする
- [X] T010 [P] [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` のチケット作成・更新ハンドラで `actualStartDate`・`actualEndDate` パラメータを受け取り、バックエンド送信リクエストペイロードへ設定する
- [X] T011 [P] [US1] `frontend/src/main/resources/templates/issues/list.html` の一覧テーブルに `開始予定日`・`開始日`・`完了日` の 3 列を追加し、狭い画面幅でも崩れないよう横スクロール対応を行う
- [X] T012 [P] [US1] `frontend/src/main/resources/templates/issues/detail.html` の属性テーブルを「開始予定日 / 期日」へ名称変更し、「開始日 / 完了日」の表示行を追加する
- [X] T013 [P] [US1] `frontend/src/main/resources/templates/issues/form.html` の「開始日」ラベルを「開始予定日」へ変更し、`actualStartDate`（開始日）および `actualEndDate`（完了日）の `<input type="date">` 入力欄を追加する
- [X] T014 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/IssueJournalJapaneseLabelsTest.java` を更新し、`開始予定日`・`開始日`・`完了日` の日本語履歴ラベル表示および単体編集時の履歴記録を検証する

**Checkpoint**: User Story 1（MVP）が完了し、単体チケットでの「開始予定日」「開始日」「完了日」の記録・閲覧・一覧表示・履歴表示を独立検証可能

---

## Phase 4: User Story 2 - ステータス変更に伴う「開始日」「完了日」の当日自動入力 (Priority: P1)

**Goal**: ステータスが「新規」「却下」以外になった際の「開始日」当日自動入力、および「完了」になった際の「完了日」当日自動入力（再完了時上書き・空欄送信時自動補完・手動指定優先・画面 JS 即時反映）を単体作成・編集で確実に動作させる

**Independent Test**: 「新規」チケットを「進行中」へ変更すると開始日に当日が入り、「完了」へ変更すると完了日に当日が入り、「却下」では開始日が入らず、差し戻し後の再完了で完了日が当日上書きされることで独立して検証できる

### Implementation for User Story 2

- [X] T015 [US2] `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` の単体作成（`createIssue`）および単体更新（`updateIssue`）に `IssueActualDateService` のステータス連動自動入力を組み込み、自動入力結果の前後検証と変更履歴記録を行う
- [X] T016 [P] [US2] `frontend/src/main/resources/templates/issues/form.html` に `#statusId` 変更時およびテンプレート選択時の JavaScript 自動反映ロジックを追加し、JST 当日日付を `#actualStartDate`・`#actualEndDate` 入力欄へ即時反映する
- [X] T017 [P] [US2] `backend/src/test/java/org/parfait/prjmgr/backend/IssueActualDateServiceTest.java` を新規作成し、`specs/018-issue-actual-dates/data-model.md` の全状態遷移（新規→進行中/レビュー中/完了/却下、差し戻し、再完了上書き、手動指定優先、空欄補完、未来日の未入力扱い＆自動入力、前後逆転エラー、JST 当日算出）の単体テストを実装する
- [X] T018 [P] [US2] `backend/src/test/java/org/parfait/prjmgr/backend/IssueActualDatesIntegrationTest.java` を新規作成し、単体作成・更新 API のステータス連動自動入力・前後検証エラー・履歴記録の統合テストを実装する

**Checkpoint**: User Story 2 が完了し、単体操作におけるステータス連動自動入力の全ルールが自動テストで検証可能

---

## Phase 5: User Story 3 - 一括操作・CSV 入出力・親チケット自動反映への一貫対応 (Priority: P2)

**Goal**: テンプレート一括起票・チェックボックス一括編集・CSV エクスポート／インポート・親チケット自動反映のすべてで「開始予定日」「開始日」「完了日」とステータス連動自動入力を一貫動作させる

**Independent Test**: 一括編集・CSV インポート・子チケット更新による親チケット自動反映のそれぞれでステータス変更に伴う「開始日」「完了日」の当日自動入力が動作し、CSV エクスポート 20 列・テンプレート一括起票ラベル変更が正しく機能することで独立して検証できる

### Implementation for User Story 3

- [X] T019 [P] [US3] `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueBulkEditRequest.java` に `actualStartDate`・`clearActualStartDate`・`actualEndDate`・`clearActualEndDate` フィールドを追加する
- [X] T020 [P] [US3] `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueExportRowResponse.java` および `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueCsvImportRequest.java` に `actualStartDate`・`actualEndDate` フィールドを追加する
- [X] T021 [US3] `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` を更新し、一括編集・CSV エクスポート・CSV インポートで `開始予定日`・`開始日`・`完了日` の更新・クリア、`IssueActualDateService` による自動入力・前後検証・エラーメッセージ（`開始予定日` 等）・変更履歴記録を実装する（depends on T019, T020）
- [X] T022 [US3] `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueRollupService.java` を更新し、子チケット更新に伴う親・祖先チケットのステータス自動反映時に `IssueActualDateService` を適用して未来日正規化および `actualStartDate`・`actualEndDate` の自動入力を行い、差分がある場合は親チケットの変更履歴へ記録する
- [X] T023 [P] [US3] `frontend/src/main/java/org/parfait/prjmgr/frontend/service/IssueCsvCodec.java` を更新し、エクスポート 20 列・テンプレート 17 列のヘッダー名称変更（`開始予定日`）および `開始日`・`完了日` 列のエンコード／インポートヘッダー正規化を実装する
- [X] T024 [P] [US3] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` の一括編集ハンドラで `actualStartDate`・`clearActualStartDate`・`actualEndDate`・`clearActualEndDate` を受け取りバックエンドリクエストへ送信する
- [X] T025 [P] [US3] `frontend/src/main/resources/templates/issues/bulk-edit.html` の「開始日」を「開始予定日」へ名称変更し、`開始日`・`完了日` の入力欄およびクリアチェックボックスを追加する
- [X] T026 [P] [US3] `frontend/src/main/resources/templates/issues/bulk-form.html` の共通項目ラベルを「開始予定日（共通・任意）」へ変更し、`frontend/src/main/resources/templates/issues/import.html` の列仕様リファレンス表を `開始予定日`・`開始日`・`完了日` へ更新する
- [X] T027 [P] [US3] `backend/src/test/java/org/parfait/prjmgr/backend/IssueBulkEditCsvTest.java` および `backend/src/test/java/org/parfait/prjmgr/backend/IssueActualDatesIntegrationTest.java` に一括編集・CSV 入出力・親チケット自動反映の統合テストを追加・更新する
- [X] T028 [P] [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/service/IssueCsvCodecTest.java` および `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java` を更新し、CSV 20 列・テンプレート 17 列・一覧 3 列・画面ラベル・フォーム送信を検証する

**Checkpoint**: 全 3 ユーザーストーリーの実装およびテストが完了し、すべての操作経路で仕様が一貫動作する

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: 設計書・画面定義書・利用マニュアルの同期および全体品質ゲート（テスト・Checkstyle・Spotless）の最終確認

- [X] T029 [P] `docs/01_overview.md`、`docs/02_table_design.md`、`docs/03_interface.md`、`docs/04_display.md`、`docs/06_file.md`、`docs/11_use_manual.md`、`docs/99_implement.md` を今回の変更内容に合わせて同期更新する
- [X] T030 [P] `docs/screens/` 配下の該当チケット画面定義書（`SCR-*.md`）のレイアウト・項目定義・一覧列・バリデーション・JS 動作・連携 API 記述を同期更新する
- [X] T031 `backend/` および `frontend/` 両モジュールで `mvn spotless:apply`、`mvn test`、`mvn checkstyle:check`、`mvn spotless:check` を実行し、`specs/018-issue-actual-dates/quickstart.md` の検証項目をすべて確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: 依存なし — 即時開始可能
- **Foundational (Phase 2)**: Phase 1 完了後に開始 — 全ユーザーストーリーの前提（BLOCKING）
- **User Story 1 (Phase 3 / P1)**: Phase 2 完了後に開始可能（MVP）
- **User Story 2 (Phase 4 / P1)**: Phase 2 完了後に開始可能（`IssueService.java`・`form.html` を共有するため、US1 の T008・T013 完了後の実施が競合回避上スムーズ）
- **User Story 3 (Phase 5 / P2)**: Phase 2 完了後に開始可能（T019〜T026 のうちファイルが異なるタスクは並列実行可能）
- **Polish (Phase 6)**: 全ユーザーストーリー完了後に実施

### Within Each User Story

- DTO / Entity / Service 基盤 → 業務サービス統合 → Frontend Controller / テンプレート → テスト追加・更新
- 同一ファイル（`IssueService.java`, `IssueController.java`, `form.html` 等）を編集するタスクは順序実行し、異なるファイルのタスク（`[P]` 付き）は並列実行可能

### Parallel Opportunities

- **Phase 1**: `T001` と `T002` は並列実行可能
- **Phase 2**: `T004`, `T005`, `T006`, `T007` は `T003` と独立して並列実行可能
- **Phase 3 (US1)**: `T009`, `T010`, `T011`, `T012`, `T013`, `T014` はすべて異なるファイルのため並列実行可能
- **Phase 4 (US2)**: `T016`, `T017`, `T018` は並列実行可能
- **Phase 5 (US3)**: `T019`, `T020`, `T023`, `T024`, `T025`, `T026` は並列実行可能。`T021` 完了後に `T027`, `T028` を並列実行可能
- **Phase 6**: `T029` と `T030` は並列実行可能

---

## Parallel Example: User Story 1

```text
# Phase 3 (US1) で並列実行できるタスク群:
Task: "T009 [P] [US1] IssueJournalFormatterService.java の項目名ラベルマップ更新"
Task: "T010 [P] [US1] IssueController.java の作成・更新ハンドラ更新"
Task: "T011 [P] [US1] list.html に開始予定日・開始日・完了日の 3 列追加"
Task: "T012 [P] [US1] detail.html に開始予定日 / 期日、開始日 / 完了日表示追加"
Task: "T013 [P] [US1] form.html のラベル変更および開始日・完了日入力欄追加"
```

---

## Implementation Strategy

### MVP First (User Story 1 + User Story 2)

1. Phase 1（Setup: DDL・マイグレーション）完了
2. Phase 2（Foundational: Entity・DTO・`IssueActualDateService`）完了
3. Phase 3（US1: 名称変更・項目追加・一覧 3 列・履歴ラベル）完了 → 単体画面で基本動作を検証
4. Phase 4（US2: ステータス連動の当日自動入力＋JS 反映＋単体/統合テスト）完了 → コア要求を完全達成

### Incremental Delivery

5. Phase 5（US3: 一括編集・CSV 入出力・テンプレート一括起票・親チケット自動反映）完了 → 全経路で一貫動作
6. Phase 6（Polish: `docs/` 同期・Checkstyle・Spotless・全テストパス）完了 → PR 作成準備完了

---

## Phase 7: Convergence

- [X] T032 `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueActualDateService.java` の `resolveForStatusTransition` において、ステータス変更を伴わない更新時（`oldStatusName != null && Objects.equals(oldStatusName, newStatusName)`）は `actualStartDate` の自動補完を行わず未設定へのクリアを許可するよう修正し、`backend/src/test/java/org/parfait/prjmgr/backend/IssueActualDateServiceTest.java`・`IssueActualDatesIntegrationTest.java`・`IssueJournalJapaneseLabelsTest.java` に回帰テストを追加・調整する per FR-007 (partial)
- [X] T033 `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java` にチケット一覧の 3 列（`開始予定日`・`開始日`・`完了日`）表示、詳細画面表示、単体作成・編集の `actualStartDate`/`actualEndDate` 送信、および一括編集の `actualStartDate`/`clearActualStartDate`/`actualEndDate`/`clearActualEndDate` 送信の検証テストを追加する per T028, Constitution III (partial)
- [X] T034 `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` および `backend/src/main/java/org/parfait/prjmgr/backend/dto/BulkIssueCreateRequest.java` の Javadoc における旧「開始日」記述を「開始予定日」へ更新し、`actualStartDate`・`actualEndDate` の `@param` 記述を補完する per FR-001, Constitution II (partial)
