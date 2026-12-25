---
description: "カレンダー表示の追加（027-calendar-view）実装タスクリスト"
---

# Tasks: カレンダー表示の追加

**Input**: Design documents from `/specs/027-calendar-view/`
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/calendar-api.md`, `quickstart.md`

**Tests**: 本リポジトリの憲法（Constitution III）に基づき、Backend・Frontend 双方に単体テストおよび統合テスト（MockMvc）を含めます。

**Organization**: ユーザーストーリー単位（P1 → P2 → P3）で独立実装・独立検証できるよう構成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）
- すべてのタスクに対象ファイルパスを明記

## Path Conventions

- **Backend**: `backend/src/main/java/org/parfait/prjmgr/backend/` / `backend/src/test/java/org/parfait/prjmgr/backend/`
- **Frontend**: `frontend/src/main/java/org/parfait/prjmgr/frontend/` / `frontend/src/main/resources/` / `frontend/src/test/java/org/parfait/prjmgr/frontend/`
- **Docs**: `docs/`

---

## Phase 1: Setup (既存資産確認)

**Purpose**: 既存リポジトリ・サービスの再利用ポイントを確認し、不足があれば最小限のクエリ補助を整える

- [X] T001 既存リポジトリの閲覧可能プロジェクト取得メソッドおよび日付範囲検索の再利用可否を確認し、必要に応じて閲覧可能プロジェクト ID 取得メソッドを整備する in `backend/src/main/java/org/parfait/prjmgr/backend/repository/ProjectRepository.java`

---

## Phase 2: Foundational (Blocking Prerequisites)

**Purpose**: 全ユーザーストーリーで共通利用する Backend / Frontend DTO および API クライアント契約を整備する

**⚠️ CRITICAL**: Phase 2 完了後にユーザーストーリー実装（Phase 3〜5）を開始する

- [X] T002 [P] Backend のカレンダー API レスポンス DTO 群（`CalendarIssueItem`, `CalendarMilestoneItem`, `CalendarHolidayItem`, `CalendarResponse`）を作成する（制約・型は `data-model.md` の `CalendarResponse.view`, `CalendarResponse.today`, `CalendarResponse.year`, `CalendarResponse.month`, `CalendarResponse.limit`, `CalendarResponse.truncated`, `CalendarIssueItem.overdue`, `CalendarMilestoneItem.dueDate`, `CalendarMilestoneItem.status`, `CalendarHolidayItem.holidayType` に準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/dto/CalendarResponse.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/CalendarIssueItem.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/CalendarMilestoneItem.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/CalendarHolidayItem.java`
- [X] T003 [P] Frontend の DTO レコード群（`CalendarResponseDto`, `CalendarIssueItemDto`, `CalendarMilestoneItemDto`, `CalendarHolidayItemDto`）を追加する（`data-model.md` の Backend DTO 定義に対応） in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [X] T004 Frontend の `BackendApiClient` に `GET /api/calendar` 呼び出しメソッド `getCalendar(...)` を追加する（`contracts/calendar-api.md` のクエリパラメータ定義に準拠、depends on T003） in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: 共通 DTO と API 通信基盤が整い、各ユーザーストーリーの実装を開始可能

---

## Phase 3: User Story 1 - 月間カレンダーでのチケット予定表示と月移動 (Priority: P1) 🎯 MVP

**Goal**: ログイン済みユーザーが JST 基準・日曜日始まりの月間カレンダーで閲覧可能チケットの開始予定日・期日（日付マーカー方式）を俯瞰し、チケット詳細遷移・月移動・当日／週末／祝日／期限超過の識別を行えるようにする

**Independent Test**: 開始予定日・期日・単日チケットと祝日データ・非公開プロジェクトを用意し、`GET /api/calendar` および `GET /calendar` で当月グリッド配置、チケット詳細リンク、前月／今月／翌月・年月指定移動、当日／週末／祝日／期限超過表示、権限外プロジェクト除外を単独検証できる

### Implementation for User Story 1

- [X] T005 [US1] Backend の `CalendarService` に月表示期間算出（JST 基準・日曜始まり `gridStart`〜`gridEnd`・不正 `year`/`month` フォールバック）、`IssueService.buildSearchSpecification` と日付範囲条件の合成、プロジェクト閲覧権限検証、祝日取得、および表示件数上限（`data-model.md` の `CalendarResponse.limit` / `CalendarResponse.truncated` / `CalendarIssueItem.overdue` に準拠）を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/CalendarService.java`
- [X] T006 [US1] Backend の `CalendarController` に `GET /api/calendar` エンドポイントを実装する（`contracts/calendar-api.md` 準拠、Bearer JWT 必須、depends on T005） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/CalendarController.java`
- [X] T007 [US1] Frontend の `CalendarController` に `GET /calendar` の月表示処理、日付マーカー展開（`SINGLE` / `DUE` / `START` の分類・ソート）、当日／週末／祝日／期限超過フラグ設定、前月／今月／翌月・年月指定リンク生成を実装する（`data-model.md` の `CalendarDayCell.date`, `CalendarDayCell.inCurrentMonth`, `CalendarDayCell.today`, `CalendarDayCell.holidays`, `CalendarCellEntry.entryType`, `CalendarCellEntry.label`, `CalendarCellEntry.overdue` に準拠） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/CalendarController.java`
- [X] T008 [US1] Frontend のカレンダー画面テンプレートを作成し、月移動ヘッダー・年月指定フォーム・日曜始まり 7 列月間グリッド・日付マーカー（詳細リンク付き）・当日／週末／祝日名称／期限超過表示・凡例・空状態・上限超過警告バナーを実装する in `frontend/src/main/resources/templates/calendar/index.html`
- [X] T009 [P] [US1] カレンダーグリッド・当日／週末／祝日セル・期限超過強調・日付種別バッジ（開始／期日／単日）用の CSS スタイルを追加する in `frontend/src/main/resources/static/css/style.css`

### Tests for User Story 1

- [X] T010 [P] [US1] Backend の `CalendarServiceTest` および `CalendarControllerTest` を作成し、月表示グリッド範囲、開始／期日／単日抽出、日付未設定除外、JST 期限超過判定、祝日取得、非公開プロジェクト除外、不正年月フォールバック、上限 500 件 `truncated`、未認証 401 を検証する in `backend/src/test/java/org/parfait/prjmgr/backend/service/CalendarServiceTest.java`, `backend/src/test/java/org/parfait/prjmgr/backend/controller/CalendarControllerTest.java`
- [X] T011 [P] [US1] Frontend の `CalendarControllerTest` を作成し、月表示レンダリング、開始・期日同日の `SINGLE` 統合、チケット詳細リンク、当日／祝日／期限超過表示、前月／今月／翌月移動、未認証時の `/login` リダイレクトを検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/CalendarControllerTest.java`

**Checkpoint**: User Story 1（MVP）が単体で動作・テスト可能

---

## Phase 4: User Story 2 - 絞り込み検索とプロジェクト画面からの導線 (Priority: P2)

**Goal**: プロジェクト・トラッカー・ステータス（既定: 未クローズ）・優先度・担当者（ユーザー／グループ／未割り当て）・対象バージョン・キーワードによる絞り込みとリセット、期間移動時の条件維持、および共通ヘッダー・プロジェクト詳細画面からの導線を提供する

**Independent Test**: 複数プロジェクト・担当者・ステータスのチケットを用意し、初期表示の未クローズ既定、各絞り込み条件とリセット、絞り込み状態での月移動時の条件維持、およびヘッダー／プロジェクト詳細からの遷移を単独検証できる

### Implementation for User Story 2

- [X] T012 [US2] Frontend の `CalendarController` に絞り込み条件解析（`statusId` 既定 `"open"`／`"all"`／正の整数 ID、`assignee` 統合解析、プロジェクト選択時のみ有効な `versionId`、不正フィルタ時のエラー表示、`data-model.md` セクション 4 の正規化ルール準拠）およびマスタ／プロジェクト／ユーザー／グループ／バージョン選択肢のモデル投入、全移動リンクへのクエリ条件引き継ぎを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/CalendarController.java`
- [X] T013 [US2] Frontend の `index.html` に絞り込み検索フォーム（プロジェクト・トラッカー・ステータス・優先度・担当者・対象バージョン・キーワード・絞り込み／リセットボタン）を追加し、年月指定フォームにも現在条件の hidden input を引き継ぐ in `frontend/src/main/resources/templates/calendar/index.html`
- [X] T014 [P] [US2] 共通ヘッダーナビゲーションにログイン時表示の「カレンダー」リンク（`/calendar`）を追加する in `frontend/src/main/resources/templates/fragments/layout.html`
- [X] T015 [P] [US2] プロジェクト詳細画面の操作ボタン群に「カレンダー」ボタン（`/calendar?projectId={id}`）を追加する in `frontend/src/main/resources/templates/projects/detail.html`

### Tests for User Story 2

- [X] T016 [US2] Backend / Frontend のテストに、未クローズ既定・個別ステータス・担当者（ユーザー／グループ／未割り当て）・バージョン・キーワード絞り込み、権限外プロジェクト指定時の 403/404、期間移動時の絞り込み条件維持、およびヘッダー／プロジェクト詳細からの導線検証を追加する in `backend/src/test/java/org/parfait/prjmgr/backend/controller/CalendarControllerTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/CalendarControllerTest.java`

**Checkpoint**: User Story 1 + User Story 2 が独立して動作・テスト可能

---

## Phase 5: User Story 3 - 週表示切替・マイルストーン表示・多数件数の整理表示 (Priority: P3)

**Goal**: 月表示／週表示の切替（前週・今週・次週移動）、閲覧可能プロジェクトのバージョン（マイルストーン）期日表示およびロードマップ遷移、ならびに月表示での 1 日最大 4 件折りたたみ＋「他 N 件」クリックによる当日全件モーダル表示を実現する

**Independent Test**: 同一日に 5 件以上のチケットとバージョン期日を登録した状態で、月／週表示切替、前週／今週／次週移動、マイルストーン表示とロードマップ遷移、非公開プロジェクトのバージョン除外、および 4 件超の折りたたみ＋モーダル展開を単独検証できる

### Implementation for User Story 3

- [X] T017 [US3] Backend の `CalendarService` に週表示期間算出（`view=week`・日曜始まり 7 日間・不正 `date` フォールバック、`data-model.md` の `CalendarResponse.view` / `CalendarResponse.baseDate` 準拠）および閲覧可能プロジェクトの期日付きバージョン（マイルストーン）取得（`projectId` / `versionId` 絞り込み・非公開プロジェクト除外、`data-model.md` の `CalendarMilestoneItem.dueDate` 準拠）を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/CalendarService.java`
- [X] T018 [US3] Frontend の `CalendarController` に月／週表示切替（「前週」「今週」「次週」および月／週切替リンクへの絞り込み条件引き継ぎ）、マイルストーンエントリの先頭配置（`/projects/{projectId}/roadmap` リンク、`CalendarCellEntry.entryType = "MILESTONE"`）、および月表示での 1 日最大 4 件折りたたみ算出（`data-model.md` の `CalendarDayCell.visibleEntries` / `CalendarDayCell.overflowCount` 準拠、週表示は全件表示）を実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/CalendarController.java`
- [X] T019 [US3] Frontend の `index.html` および `style.css` に月／週表示切替 UI・週移動ボタン・マイルストーン表示スタイル・月表示の「他 N 件」折りたたみボタン・当日全件一覧モーダル（Vanilla JS、`Escape` キー・背景クリック・閉じるボタンで開閉可能、詳細／ロードマップリンク付き）を追加する in `frontend/src/main/resources/templates/calendar/index.html`, `frontend/src/main/resources/static/css/style.css`

### Tests for User Story 3

- [X] T020 [US3] Backend / Frontend のテストに、週表示期間算出・不正日付フォールバック、マイルストーン取得と非公開プロジェクトバージョン除外、月表示での 4 件上限＋`overflowCount`・モーダル用全件データ出力、週表示の全件表示、および月／週切替時の条件維持検証を追加する in `backend/src/test/java/org/parfait/prjmgr/backend/service/CalendarServiceTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/CalendarControllerTest.java`

**Checkpoint**: 全ユーザーストーリー（US1〜US3）が独立して動作・テスト可能

---

## Phase 6: Polish & Cross-Cutting Concerns (ドキュメント同期・品質ゲート)

**Purpose**: プロジェクト規約（`AGENTS.md` Section 7・Constitution III）に従い設計ドキュメントを同期し、全テスト・Lint・フォーマットゲートを通過させる

- [X] T021 [P] API 仕様書・画面レイアウト定義書・画面詳細設計書目次およびカレンダー画面詳細設計書を更新・新規作成する in `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/README.md`, `docs/screens/SCR-24_calendar.md`
- [X] T022 [P] UML・ファイル構成・利用マニュアル・実装状況ドキュメントを更新する in `docs/05_uml.md`, `docs/06_file.md`, `docs/11_use_manual.md`, `docs/99_implement.md`
- [X] T023 Backend・Frontend 両モジュールで `mvn clean test checkstyle:check spotless:check` を実行し、全テスト合格・Checkstyle 違反 0 件・Spotless 準拠を確認する（`quickstart.md` 検証） in `backend/pom.xml`, `frontend/pom.xml`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即座に開始可能
- **Phase 2 (Foundational)**: Phase 1 完了後 — **全ユーザーストーリーをブロック**
- **Phase 3 (US1 - P1 MVP)**: Phase 2 完了後に開始可能
- **Phase 4 (US2 - P2)**: Phase 3 の `CalendarController`・`index.html` 基盤の拡張として順次実施（T014・T015 は並列可）
- **Phase 5 (US3 - P3)**: Phase 3〜4 の `CalendarService`・`CalendarController`・`index.html` 上に順次拡張
- **Phase 6 (Polish)**: 全ユーザーストーリー完了後に実施（T021・T022 は並列可、T023 を最終ゲートとして実行）

### Parallel Opportunities

- **Phase 2**: T002（Backend DTO）と T003（Frontend DTO）は並列実行可能
- **Phase 3 (US1)**: T009（CSS）、T010（Backend テスト）、T011（Frontend テスト）は対象実装完了後に並列実行可能
- **Phase 4 (US2)**: T014（`layout.html`）と T015（`projects/detail.html`）は並列実行可能
- **Phase 6 (Polish)**: T021（API・画面系ドキュメント）と T022（UML・マニュアル系ドキュメント）は並列実行可能

### Parallel Example: User Story 1

```text
# Phase 2 並列:
T002: Backend CalendarResponse / CalendarIssueItem / CalendarMilestoneItem / CalendarHolidayItem DTO 作成
T003: Frontend ApiDtos.java へ Calendar*Dto 追加

# Phase 3 並列（T006・T008 完了後）:
T009: style.css へカレンダー用スタイル追加
T010: Backend CalendarServiceTest / CalendarControllerTest 作成
T011: Frontend CalendarControllerTest 作成
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）→ Phase 2（Foundational）を完了
2. Phase 3（User Story 1）を実装・テスト検証
3. この時点で月間カレンダー表示・月移動・詳細遷移・権限保護が実用可能な MVP として成立

### Incremental Delivery

1. Setup + Foundational → 基盤完成
2. User Story 1（P1）→ 月間カレンダー表示・月移動・祝日／期限超過強調（MVP）
3. User Story 2（P2）→ 絞り込み検索・条件維持・ヘッダー＆プロジェクト詳細導線
4. User Story 3（P3）→ 週表示切替・マイルストーン表示・密集日 4 件折りたたみ＋モーダル展開
5. Polish → ドキュメント同期（`docs/`）＋品質ゲート（テスト・Checkstyle・Spotless）全パス
