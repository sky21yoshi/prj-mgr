# Tasks: チケット一括編集・CSVエクスポート／インポート機能

**Input**: Design documents from `/specs/009-issue-bulk-edit-csv/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/issue-bulk-edit-csv-api.md`, `quickstart.md`

**Tests**: プロジェクト憲法（Constitution Principle III）に従い、各ユーザーストーリーの単体テスト・統合テスト（JUnit / MockMvc / H2）を必須タスクとして含める。

**Organization**: ユーザーストーリー単位（P1 → P2 → P3）で独立して実装・テスト可能なインクリメントとして構成する。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（別ファイルで未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`US1`, `US2`, `US3`）
- 各タスクに対象ファイルパスを明記する

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: CSV アップロード上限など共通設定の準備

- [x] T001 マルチパートアップロード上限（`spring.servlet.multipart.max-file-size: 6MB`, `max-request-size: 6MB`）を `frontend/src/main/resources/application.yml` に追加する

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: 全ユーザーストーリーが依存する共通例外ハンドリングおよび一覧画面の選択 UI 基盤を構築する

**⚠️ CRITICAL**: すべてのユーザーストーリー実装の前に本フェーズを完了すること

- [x] T002 [P] 複数行・複数チケット分のエラー詳細リスト（`List<String> details`）を保持する例外クラスを `backend/src/main/java/org/parfait/prjmgr/backend/exception/BulkValidationException.java` に新規作成する
- [x] T003 `BulkValidationException` を HTTP 400 の共通 `ErrorResponse`（`details` 付き）へ変換するハンドラを `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java` に追加する（T002 依存）
- [x] T004 [P] チケット一覧の個別選択・全選択チェックボックス、選択件数表示、未選択時の「一括編集」「CSVエクスポート」ボタン無効化、およびフォーム送信制御を `frontend/src/main/resources/static/js/issue-list-selection.js` に新規作成する
- [x] T005 チケット一覧画面のテーブルへチェックボックス列、選択件数・操作アクションバー（「一括編集」「CSVエクスポート」）、ヘッダーの「CSVインポート」導線、および `issue-list-selection.js` 読込を `frontend/src/main/resources/templates/issues/list.html` に追加する（T004 依存）

**Checkpoint**: 共通エラー基盤およびチケット一覧の選択 UI 基盤が完了し、US1〜US3 の実装に着手可能

---

## Phase 3: User Story 1 - チェックボックス選択によるチケット一括編集 (Priority: P1) 🎯 MVP

**Goal**: チケット一覧でチェックボックス選択した複数チケットに対し、「変更しない / 値指定 / クリア」を指定して一括更新し、変更履歴を記録する（All-or-Nothing 検証）。

**Independent Test**: 複数チケットを選択して一括編集を実行し、指定項目のみ更新・任意項目クリア・未指定項目維持・変更履歴記録が行われること、および不正値・日付逆転・権限不足・プロジェクト跨ぎバージョン指定時に全件ロールバックされることを自動テストで検証する。

### Implementation for User Story 1

- [x] T006 [P] [US1] `data-model.md` の `IssueBulkEditRequest`（`IssueBulkEditRequest.issueIds`, `IssueBulkEditRequest.trackerId`, `IssueBulkEditRequest.statusId`, `IssueBulkEditRequest.priorityId`, `IssueBulkEditRequest.assigneeId`, `IssueBulkEditRequest.clearAssignee`, `IssueBulkEditRequest.assigneeGroupId`, `IssueBulkEditRequest.clearAssigneeGroup`, `IssueBulkEditRequest.versionId`, `IssueBulkEditRequest.clearVersion`, `IssueBulkEditRequest.startDate`, `IssueBulkEditRequest.clearStartDate`, `IssueBulkEditRequest.dueDate`, `IssueBulkEditRequest.clearDueDate`, `IssueBulkEditRequest.estimatedHours`, `IssueBulkEditRequest.clearEstimatedHours`, `IssueBulkEditRequest.doneRatio`, `IssueBulkEditRequest.notes`）および `IssueBulkEditResponse`（`IssueBulkEditResponse.updatedCount`, `IssueBulkEditResponse.issues`）を `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueBulkEditRequest.java` と `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueBulkEditResponse.java` に新規作成する
- [x] T007 [US1] `@Transactional` の `bulkEditIssues` メソッド（All-or-Nothing 全件検証、`ISSUE_EDIT` 権限検証、対象バージョンと所属プロジェクト一致検証、適用後の開始日 > 期日検証、クリアフラグ適用、変更対象全属性の `IssueJournal` 差分・コメント記録）を `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` に新規作成する（T002, T006 依存）
- [x] T008 [US1] `POST /api/issues/bulk-edit` エンドポイント（`contracts/issue-bulk-edit-csv-api.md` §1.1 準拠）を `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java` に追加する（T007 依存）
- [x] T009 [P] [US1] 一括編集用 DTO（`IssueBulkEditRequest`, `IssueBulkEditResponseDto`）を `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に追加し、`bulkEditIssues` 呼び出しメソッドを `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に追加する
- [x] T010 [US1] `GET /issues/bulk-edit` および `POST /issues/bulk-edit` ハンドラ（未選択ガード、単一プロジェクト判定によるバージョン候補取得、エラー時フォーム再表示、成功時 `/issues` リダイレクト）を `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` に追加し、一括編集画面（選択チケットサマリー、変更しない／値指定／クリア UI、複数プロジェクト混在時の対象バージョン無効化表示）を `frontend/src/main/resources/templates/issues/bulk-edit.html` に新規作成する（T005, T009 依存）

### Tests for User Story 1

- [x] T011 [P] [US1] 一括編集の統合テスト（正常一括更新・未指定維持・任意項目クリア・変更履歴差分・コメント記録・日付逆転ロールバック・権限不足 403 ロールバック・プロジェクト跨ぎバージョン指定エラー・変更項目未指定エラー）を `backend/src/test/java/org/parfait/prjmgr/backend/IssueBulkEditCsvTest.java` に新規作成する（T008 依存）
- [x] T012 [P] [US1] 一括編集画面表示・未選択時リダイレクト・複数プロジェクト混在時のバージョン無効化・正常送信リダイレクト・API エラー再表示の MockMvc テストを `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueBulkEditCsvControllerTest.java` に新規作成する（T010 依存）

**Checkpoint**: User Story 1（チケット一括編集）が独立して動作・テスト可能（MVP 達成）

---

## Phase 4: User Story 2 - 選択したチケットの CSV エクスポート (Priority: P2)

**Goal**: チケット一覧でチェックボックス選択したチケットを、UTF-8 BOM 付き・日本語ヘッダー・RFC 4180 準拠・数式インジェクション対策済みの CSV ファイルとしてダウンロードできるようにする。

**Independent Test**: 選択チケットの CSV エクスポートを実行し、UTF-8 BOM・18 列の日本語ヘッダー・カンマ/改行/ダブルクォートの正しいエスケープ・先頭 `=`, `+`, `-`, `@` への `'` 付与・権限チェックが機能することを自動テストで検証する。

### Implementation for User Story 2

- [x] T013 [P] [US2] `data-model.md` の `IssueExportRequest`（`IssueExportRequest.issueIds`）および `IssueExportRowResponse`（`IssueExportRowResponse.id`, `projectIdentifier`, `projectName`, `trackerName`, `statusName`, `priorityName`, `subject`, `description`, `assigneeUsername`, `assigneeGroupName`, `versionName`, `parentId`, `startDate`, `dueDate`, `estimatedHours`, `doneRatio`, `authorUsername`, `createdAt`, `updatedAt`）を `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueExportRequest.java` と `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueExportRowResponse.java` に新規作成する
- [x] T014 [US2] `exportIssues` メソッド（存在チェック・`AuthorizationService.requireProjectView` 権限検証・上限 500 件検証・一意キー解決済み行返却）を `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` に追加し、`POST /api/issues/export`（`contracts/issue-bulk-edit-csv-api.md` §1.2 準拠）を `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java` に追加する（T013 依存）
- [x] T015 [P] [US2] Java 21 標準ライブラリによる RFC 4180 CSV 生成（UTF-8 BOM 付与、`data-model.md` §3 の日本語 18 列ヘッダー出力、カンマ・改行・ダブルクォートエスケープ、テキスト列の先頭 `=`/`+`/`-`/`@` への `'` 無害化、およびサンプルテンプレート CSV 生成）を `frontend/src/main/java/org/parfait/prjmgr/frontend/service/IssueCsvCodec.java` に新規作成する
- [x] T016 [US2] エクスポート用 DTO（`IssueExportRequest`, `IssueExportRowDto`）を `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に追加し、`exportIssues` メソッドを `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に追加、`POST /issues/export`（`text/csv; charset=UTF-8`・`Content-Disposition: attachment` 応答および未選択時エラーリダイレクト）を `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` に追加する（T005, T015 依存）

### Tests for User Story 2

- [x] T017 [P] [US2] `IssueCsvCodec` のエクスポート・テンプレート生成単体テスト（UTF-8 BOM、日本語 18 列ヘッダー、カンマ・改行・ダブルクォートエスケープ、テキスト列の数式インジェクション `'` 無害化、数値・日付列の非加工）を `frontend/src/test/java/org/parfait/prjmgr/frontend/service/IssueCsvCodecTest.java` に新規作成する（T015 依存）
- [x] T018 [P] [US2] CSV エクスポートのバックエンド統合テスト（正常取得・非公開プロジェクト 403 拒否・存在しない ID 404 拒否）を `backend/src/test/java/org/parfait/prjmgr/backend/IssueBulkEditCsvTest.java` に追加し、フロントエンド MockMvc テスト（ダウンロードヘッダー・BOM 付き CSV 本文・未選択ガード）を `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueBulkEditCsvControllerTest.java` に追加する（T014, T016 依存）

**Checkpoint**: User Story 2（選択チケットの CSV エクスポート）が独立して動作・テスト可能

---

## Phase 5: User Story 3 - CSV ファイルからのチケット一括インポート (Priority: P3)

**Goal**: CSV ファイルからチケットを一括取り込みできるようにする（「新規作成のみ」／「新規作成および既存チケット更新」モード切替、日英ヘッダー両対応、数式 `'` 復元、空セルクリア vs 列なし維持、プロジェクト移動禁止、All-or-Nothing 全行検証、テンプレート CSV ダウンロード）。

**Independent Test**: テンプレート CSV やエクスポート済み編集 CSV をアップロードし、新規作成・既存更新（空欄クリア／列なし維持／履歴記録）・数式 `'` 復元が正しく動作すること、および不正行・重複 ID・プロジェクト不一致・権限不足・サイズ／行数超過時に全行ロールバックされて行番号付きエラー一覧が表示されることを自動テストで検証する。

### Implementation for User Story 3

- [x] T019 [P] [US3] `data-model.md` の `IssueCsvImportRequest`（`IssueCsvImportRequest.mode`, `IssueCsvImportRequest.defaultProjectId`, `IssueCsvImportRequest.presentColumns`, `IssueCsvImportRequest.rows`）、`IssueCsvImportRow`（`IssueCsvImportRow.rowNumber`, `id`, `projectIdentifier`, `trackerName`, `statusName`, `priorityName`, `subject`, `description`, `assigneeUsername`, `assigneeGroupName`, `versionName`, `parentId`, `startDate`, `dueDate`, `estimatedHours`, `doneRatio`）、および `IssueCsvImportResponse`（`IssueCsvImportResponse.totalCount`, `createdCount`, `updatedCount`, `issues`）を `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueCsvImportRequest.java` と `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueCsvImportResponse.java` に新規作成する
- [x] T020 [US3] `@Transactional` の `importIssues` メソッド（`CREATE_ONLY` / `UPSERT` モード判定、オンメモリマスタ Map 解決、`defaultProjectId` フォールバック、省略時の既定ステータス・既定優先度・進捗率 0 適用、`presentColumns` に基づく任意項目の空セルクリア vs 列なし維持、`UPSERT` 時の必須列（`tracker`/`status`/`priority`/`subject`/`doneRatio`）の列あり空欄エラー検証、題名 255 文字以内検証、既存チケット更新時の所属プロジェクト一致・重複 ID・存在・自己親参照禁止・`ISSUE_CREATE`/`ISSUE_EDIT` 権限・日付整合性・進捗率 0〜100 全行検証、1 行以上エラー時の `BulkValidationException` 全件ロールバック、更新時 `IssueJournal` 差分記録）を `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java` に追加し、`POST /api/issues/import`（`contracts/issue-bulk-edit-csv-api.md` §1.3 準拠）を `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java` に追加する（T002, T019 依存）
- [x] T021 [P] [US3] CSV パース機能（UTF-8 BOM 有無両対応・不正 UTF-8 検出、RFC 4180 マルチライン・クォートパース、`data-model.md` §3 の日本語ヘッダーおよび英語キー両対応、`presentColumns` 抽出、テキスト列の `'=`/`'+`/`'-`/`'@` 先頭 `'` 1 文字復元、空ファイル・ヘッダーのみ・500 行上限検証）を `frontend/src/main/java/org/parfait/prjmgr/frontend/service/IssueCsvCodec.java` に追加する（T015 依存）
- [x] T022 [US3] インポート用 DTO（`IssueCsvImportRequest`, `IssueCsvImportRowDto`, `IssueCsvImportResponseDto`）を `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に追加し、`importIssuesCsv` メソッドを `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に追加、`GET /issues/import`, `GET /issues/import/template`, `POST /issues/import`（非 CSV・5 MB 上限チェック、`MaxUploadSizeExceededException` ハンドリング、結果サマリー・行番号付きエラー一覧表示）を `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` に追加し、CSV インポート画面（モード選択、デフォルトプロジェクト選択、列仕様表、テンプレートリンク、結果サマリー・エラー一覧表示）を `frontend/src/main/resources/templates/issues/import.html` に新規作成する（T001, T021 依存）

### Tests for User Story 3

- [x] T023 [P] [US3] `IssueCsvCodec` のインポートパース単体テスト（UTF-8 BOM 有無、日英ヘッダー両対応、クォート内改行・カンマ・`""`、数式 `'` 復元、空ファイル・ヘッダーのみ・500 行上限超過エラー）を `frontend/src/test/java/org/parfait/prjmgr/frontend/service/IssueCsvCodecTest.java` に追加する（T021 依存）
- [x] T024 [P] [US3] CSV インポートのバックエンド統合テスト（`CREATE_ONLY` で ID 無視新規作成、`UPSERT` で新規＋既存更新＋空欄クリア＋列なし維持＋変更履歴記録、プロジェクト移動不一致・重複 ID・存在しないマスタ/ID・権限不足・日付逆転・進捗率範囲外での全行ロールバックと全エラー行返却）を `backend/src/test/java/org/parfait/prjmgr/backend/IssueBulkEditCsvTest.java` に追加し、フロントエンド MockMvc テスト（インポート画面表示・テンプレートダウンロード・正常インポート結果表示・非 CSV / 空ファイル / 5 MB 超過 / API 行エラー一覧表示）を `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueBulkEditCsvControllerTest.java` に追加する（T020, T022 依存）

**Checkpoint**: User Story 3（CSV 一括インポート）および全 3 ストーリーが独立して動作・テスト可能

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: 設計ドキュメント同期および全モジュールのビルド・テスト・Lint 最終検証

- [x] T025 [P] 設計書・マニュアルを同期更新する（`docs/01_overview.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/05_uml.md`, `docs/11_use_manual.md`, `docs/99_implement.md`）
- [x] T026 `backend` および `frontend` の両モジュールで `mvn spotless:apply test checkstyle:check spotless:check` を実行し、全テストパス・Checkstyle 0 違反・Spotless clean および `specs/009-issue-bulk-edit-csv/quickstart.md` の検証基準を満たすことを確認する（T001〜T025 依存）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即座に開始可能
- **Phase 2 (Foundational)**: Phase 1 後または並列開始可能 — 全ユーザーストーリー（Phase 3〜5）をブロック
- **Phase 3 (US1: 一括編集)**: Phase 2 完了後に開始可能（MVP）
- **Phase 4 (US2: CSV エクスポート)**: Phase 2 完了後に開始可能（`IssueBulkCsvService` / `IssueController` を US1 と共有するため、順次またはマージ調整で実施）
- **Phase 5 (US3: CSV インポート)**: Phase 2 完了後に開始可能（`IssueCsvCodec` は T015 に依存）
- **Phase 6 (Polish)**: Phase 3〜5 完了後に実施

### Parallel Opportunities

- Phase 2: `T002`（backend 例外）と `T004`（frontend JS）は並列実行可能
- Phase 3 (US1): `T006`（backend DTO）と `T009`（frontend DTO/Client）は並列実行可能。`T011`（backend テスト）と `T012`（frontend テスト）は並列実行可能
- Phase 4 (US2): `T013`（backend DTO）と `T015`（frontend `IssueCsvCodec`）は並列実行可能。`T017` と `T018` は並列実行可能
- Phase 5 (US3): `T019`（backend DTO）と `T021`（frontend パーサ）は並列実行可能。`T023` と `T024` は並列実行可能

---

## Parallel Example: User Story 1

```text
# Backend DTO と Frontend DTO/Client を並列作成:
Task: "T006 [P] [US1] IssueBulkEditRequest / IssueBulkEditResponse 作成"
Task: "T009 [P] [US1] ApiDtos / BackendApiClient 一括編集メソッド追加"

# 実装完了後、Backend 統合テストと Frontend MockMvc テストを並列作成:
Task: "T011 [P] [US1] backend IssueBulkEditCsvTest 作成"
Task: "T012 [P] [US1] frontend IssueBulkEditCsvControllerTest 作成"
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）および Phase 2（Foundational）を完了する
2. Phase 3（User Story 1: チェックボックス選択によるチケット一括編集）を実装・テストする
3. **STOP and VALIDATE**: `mvn test` で US1 が単独で完全に動作することを確認する

### Incremental Delivery

1. Setup + Foundational → 基盤完成
2. User Story 1（一括編集）→ テスト検証（MVP）
3. User Story 2（CSV エクスポート）→ テスト検証
4. User Story 3（CSV 一括インポート）→ テスト検証
5. Phase 6（ドキュメント同期・全モジュール品質ゲート）→ 完了

---

## Phase 7: Convergence

- [x] T027 `backend/src/test/java/org/parfait/prjmgr/backend/IssueBulkEditCsvTest.java` に、一括編集のプロジェクト跨ぎバージョン指定エラー（400 ロールバック）および CSV インポート `UPSERT` モードの同一 CSV 内重複チケット ID エラー（400 ロールバック）の統合テストケースを追加し、`mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check` で検証する per FR-007 / FR-017 / T011 / T024 (partial)
- [x] T028 `docs/05_uml.md` のユースケース図（`IssueUC`）および関連図へ、チケット一括編集・CSV エクスポート／インポート（`IssueBulkCsvService` / `IssueCsvCodec`）を反映する per plan: docs synchronization / T025 (partial)
