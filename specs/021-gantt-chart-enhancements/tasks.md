# Tasks: ガントチャート機能拡張（祝日・休日表示、表示件数選択、イナズマ線）

**Input**: Design documents from `/specs/021-gantt-chart-enhancements/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: 本プロジェクト憲法（Constitution 原則 III）に基づき、`backend` および `frontend` の単体テスト・MockMvc 統合テストを各ストーリーに含める。

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Web app**: `DDL/`, `DML/`, `backend/src/`, `frontend/src/`, `docs/` at repository root

---

## Phase 1: Setup（DDL・冪等マイグレーション・初期祝日データ）

**Purpose**: 祝日・休日マスタ用のデータベーススキーマと 2026〜2028 年の初期祝日データを整備する

- [X] T001 `DDL/01_create_tables.sql` に `holidays` テーブル定義（`specs/021-gantt-chart-enhancements/data-model.md` の `Holiday.id`、`Holiday.holidayDate`［UNIQUE］、`Holiday.name`［最大 128 文字］、`Holiday.holidayType`［`NATIONAL` / `COMPANY` / `OTHER`］、`Holiday.createdAt`、`Holiday.updatedAt`）を追加する
- [X] T002 [P] `DDL/07_create_holidays.sql` を新規作成し、既存環境向けの冪等な `CREATE TABLE IF NOT EXISTS holidays` と 2026〜2028 年（3 年分）の日本の国民の祝日（振替休日・国民の休日を含む）を `ON CONFLICT (holiday_date) DO NOTHING` で投入する SQL を記述する
- [X] T003 [P] `DML/01_initial_data.sql` に 2026〜2028 年（3 年分）の日本の国民の祝日（振替休日・国民の休日を含む）の冪等初期データ投入 SQL を追加する

---

## Phase 2: Foundational（Holiday エンティティ・リポジトリ・共通 DTO 基盤）

**Purpose**: すべてのユーザーストーリーが依存する祝日エンティティ・リポジトリおよび拡張 DTO を整備する

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T004 [P] `backend/src/main/java/org/parfait/prjmgr/backend/entity/Holiday.java` を新規作成し、`specs/021-gantt-chart-enhancements/data-model.md` の `Holiday.id`、`Holiday.holidayDate`、`Holiday.name`、`Holiday.holidayType`、`Holiday.createdAt`、`Holiday.updatedAt` をマッピングする
- [X] T005 `backend/src/main/java/org/parfait/prjmgr/backend/repository/HolidayRepository.java` を新規作成し、日付昇順取得・日付範囲検索・日付重複判定（登録時／更新時）メソッドを定義する（depends on T004）
- [X] T006 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/HolidayRequest.java`（`HolidayRequest.holidayDate`、`HolidayRequest.name`、`HolidayRequest.holidayType`）、`HolidayResponse.java`（`HolidayResponse.id`、`HolidayResponse.holidayDate`、`HolidayResponse.name`、`HolidayResponse.holidayType`、`HolidayResponse.createdAt`、`HolidayResponse.updatedAt`）、および `GanttHolidayItem.java`（`GanttHolidayItem.date`、`GanttHolidayItem.name`、`GanttHolidayItem.holidayType`）を `specs/021-gantt-chart-enhancements/data-model.md` に準拠して新規作成する
- [X] T007 `backend/src/main/java/org/parfait/prjmgr/backend/dto/GanttResponse.java` に `specs/021-gantt-chart-enhancements/data-model.md` の `GanttResponse.holidays` フィールドを追加する（depends on T006）
- [X] T008 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に `HolidayDto`、`HolidayRequest`、`GanttHolidayItemDto` を追加し、`GanttResponseDto` に `holidays` フィールドを追加する

**Checkpoint**: Foundation ready - user story implementation can now begin in parallel

---

## Phase 3: User Story 1 - 祝日・休日の管理とガントチャート上の表現 (Priority: P1) 🎯 MVP

**Goal**: システム管理者が「祝日管理」画面から祝日・休日を管理でき、ガントチャートの日単位表示で祝日・休日列が背景強調および名称表示されるようにする

**Independent Test**: 祝日・休日を登録・編集・削除した直後に `/gantt` を開き、日単位表示で該当日の背景強調・ヘッダー名称表示・凡例が確認でき、一般ユーザーによる変更操作が拒否されることで独立して検証できる

### Implementation for User Story 1

- [X] T009 [US1] `backend/src/main/java/org/parfait/prjmgr/backend/service/HolidayService.java` を新規作成し、認証済みユーザー向けの一覧取得（年・日付範囲フィルタ）、システム管理者限定（`AuthorizationService.requireSystemAdmin`）の登録・更新・削除、日付重複時 `409 Conflict`、および `HolidayRequest.holidayType` 許容値検証を実装する（depends on T005, T006）
- [X] T010 [US1] `backend/src/main/java/org/parfait/prjmgr/backend/controller/HolidayController.java` を新規作成し、`GET /api/holidays`、`POST /api/holidays`、`PUT /api/holidays/{id}`、`DELETE /api/holidays/{id}` を `specs/021-gantt-chart-enhancements/contracts/holiday-gantt-api.md` に準拠して実装する（depends on T009）
- [X] T011 [US1] `backend/src/main/java/org/parfait/prjmgr/backend/service/GanttService.java` に `HolidayRepository` を注入し、`GanttResponse.holidays`（日付昇順）を返却するように更新する（depends on T005, T007）
- [X] T012 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に `listHolidays`、`createHoliday`、`updateHoliday`、`deleteHoliday` メソッドを追加する（depends on T008, T010）
- [X] T013 [P] [US1] `frontend/src/main/resources/templates/fragments/layout.html` の管理者メニュー（`currentUser != null && currentUser.admin`）に「祝日管理」（`/admin/holidays`）リンクを追加する
- [X] T014 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AdminHolidayController.java` および `frontend/src/main/resources/templates/admin/holidays.html` を新規作成し、管理者認可チェック・年絞り込み・新規登録・更新・削除（PRG フラッシュメッセージ付き）を `specs/021-gantt-chart-enhancements/contracts/gantt-enhancements-ui.md` に沿って実装する（depends on T012）
- [X] T015 [P] [US1] `frontend/src/main/resources/static/css/gantt.css` に祝日・休日列の背景強調、日付ヘッダー祝日強調、および凡例スウォッチのスタイルを追加する
- [X] T016 [US1] `frontend/src/main/resources/templates/gantt/index.html` の凡例に「祝日・休日」を追加し、`frontend/src/main/resources/static/js/gantt-chart.js` で `ganttData.holidays` から日単位ヘッダー強調・タイムライン列背景・名称ツールチップ（土日重複時も名称確認可）を描画する（depends on T011, T015）

### Tests for User Story 1

- [X] T017 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/controller/HolidayControllerIntegrationTest.java` を新規作成し、未認証 `401`、一般ユーザー閲覧 `200`・変更 `403`、管理者 CRUD、同一日付重複 `409`、不在 ID `404` を MockMvc 統合テストで検証する
- [X] T018 [P] [US1] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/AdminHolidayControllerTest.java` を新規作成し、未ログイン `/login` リダイレクト、一般ユーザー `/` リダイレクト、管理者の祝日一覧・登録・更新・削除・エラーハンドリングを MockMvc テストで検証する

**Checkpoint**: User Story 1（祝日管理＋ガントチャート祝日表示）が独立して検証可能になる

---

## Phase 4: User Story 2 - ガントチャートおよびチケット一覧の表示件数選択 (Priority: P1)

**Goal**: ガントチャート画面（既定 `100` 件）およびチケット一覧画面（既定 `20` 件）の双方で、`20 / 50 / 100 / 200 / 500` 件から表示件数を選択・維持・リセットできるようにする

**Independent Test**: `/gantt` および `/issues` で表示件数を切り替えた際、表示行数・件数サマリー・ページング／上限超過案内が選択値に一致し、再検索・ページ送りで維持、リセットで既定値へ戻ることで独立して検証できる

### Implementation for User Story 2

- [X] T019 [US2] `backend/src/main/java/org/parfait/prjmgr/backend/service/GanttService.java` および `backend/src/main/java/org/parfait/prjmgr/backend/controller/GanttController.java` に `limit` パラメータ（既定 `100`、1〜500 正規化、`GanttResponse.maxItems` 反映）を追加する
- [X] T020 [US2] `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` の `getGantt(...)` に `limit` クエリパラメータ送信を追加し、`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/GanttController.java` に `limit` 解析・許容値（`20/50/100/200/500`、既定 `100`）補正とモデル設定を実装する（depends on T019）
- [X] T021 [US2] `frontend/src/main/resources/templates/gantt/index.html` の絞り込みフォームに「表示件数」セレクト（`20/50/100/200/500`）を追加し、上限超過警告文を表示件数変更案内付きに更新する（depends on T020）
- [X] T022 [US2] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` の `list(...)` に `size` パラメータ解析・許容値（`20/50/100/200/500`、既定 `20`）補正を追加し、`frontend/src/main/resources/templates/issues/list.html` に「表示件数」セレクトおよびページングリンクへの `size` 引き継ぎを追加する

### Tests for User Story 2

- [X] T023 [P] [US2] `backend/src/test/java/org/parfait/prjmgr/backend/service/GanttServiceTest.java` および `backend/src/test/java/org/parfait/prjmgr/backend/controller/GanttControllerIntegrationTest.java` に `limit` 指定・既定 `100`・境界値正規化、`holidays` 返却、および祝日データ同梱時の 100 件応答時間確認（SC-005）の検証テストを追加する
- [X] T024 [P] [US2] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/GanttControllerTest.java` に `limit` 選択・許容外補正テストを追加し、`frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueListSizeControllerTest.java` を新規作成してチケット一覧の `size` 選択・ページング引き継ぎ・許容外補正を MockMvc テストで検証する

**Checkpoint**: User Story 1・2 の双方が独立して検証可能になる

---

## Phase 5: User Story 3 - イナズマ線（進捗線）の描画オプションと基準日指定 (Priority: P2)

**Goal**: ガントチャートツールバーに「イナズマ線を表示」（初期 OFF）および任意基準日入力欄（初期値：JST 当日）を追加し、進捗の遅れ・前倒しを SVG 折れ線で正確に描画・追従させる

**Independent Test**: `/gantt` で「イナズマ線を表示」を ON にし、初期基準日（JST 当日）および変更した任意基準日で遅れ・前倒し・完了済み・着手予定前・日程未設定が正しく描画され、粒度切替・折りたたみ・実績バー ON/OFF に追従することで独立して検証できる

### Implementation for User Story 3

- [X] T025 [P] [US3] `frontend/src/main/resources/static/css/gantt.css` にイナズマ線 SVG オーバーレイ（`.gantt-progress-line-svg`、折れ線、通過ドット、基準日補助線、ツールバー日付入力欄、凡例スウォッチ）のスタイルを追加する
- [X] T026 [US3] `frontend/src/main/resources/templates/gantt/index.html` のツールバーに「イナズマ線を表示」チェックボックス（初期 OFF）および基準日 `<input type="date" id="gantt-progress-line-date">`（初期値 `ganttData.today`、OFF 時 `disabled`）を追加し、凡例に「イナズマ線（進捗線）」を追加する（depends on T021, T025）
- [X] T027 [US3] `frontend/src/main/resources/static/js/gantt-chart.js` にイナズマ線 SVG 描画ロジック（`specs/021-gantt-chart-enhancements/data-model.md` の通過 X 座標算出ルール、空／不正基準日の JST 当日フォールバック、粒度切替・期間移動・親折りたたみ・実績バー ON/OFF・基準日変更への完全追従）を実装する（depends on T016, T026）

**Checkpoint**: 全 3 つのユーザーストーリー（US1〜US3）が独立して動作・検証可能になる

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: 設計ドキュメント一式を同期更新し、全モジュールのテスト・Checkstyle・Spotless を検証する

- [X] T028 [P] `docs/02_table_design.md` に `holidays` テーブル定義を追記し、`docs/03_interface.md` に `/api/holidays` および `GET /api/gantt` の `limit` / `holidays` 拡張仕様を追記する
- [X] T029 [P] `docs/04_display.md`・`docs/11_use_manual.md`・`docs/99_implement.md` に祝日管理画面・祝日表示・表示件数選択・イナズマ線機能の内容を反映する
- [X] T030 [P] `docs/screens/SCR-20_admin_holidays.md` を新規作成し、`docs/screens/README.md`・`docs/screens/SCR-10_issues_list.md`・`docs/screens/SCR-19_gantt.md` を同期更新する
- [X] T031 `backend` および `frontend` の双方で `mvn spotless:apply test checkstyle:check spotless:check` を実行して違反・失敗 0 件を確認し、`specs/021-gantt-chart-enhancements/quickstart.md` に沿った最終確認を行う

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即時開始可能
- **Phase 2 (Foundational)**: Phase 1 完了後に開始 — すべてのユーザーストーリーの前提
- **Phase 3 (US1 - P1)**: Phase 2 完了後に開始（MVP）
- **Phase 4 (US2 - P1)**: Phase 2 完了後に開始可能（`GanttService` / `index.html` は US1 と調整して順次統合）
- **Phase 5 (US3 - P2)**: Phase 2 完了後に開始可能（`gantt.css` / `index.html` / `gantt-chart.js` は US1・US2 の土台上に積み上げ）
- **Phase 6 (Polish)**: US1〜US3 完了後に実施

### Parallel Opportunities

- **Phase 1**: T002 (`DDL/07_create_holidays.sql`) と T003 (`DML/01_initial_data.sql`) は並列実行可能
- **Phase 2**: T004 (`Holiday.java`), T006 (`HolidayRequest`/`HolidayResponse`/`GanttHolidayItem`), T008 (`ApiDtos.java`) は並列実行可能
- **Phase 3 (US1)**: T013 (`layout.html`), T015 (`gantt.css`), T017 (`HolidayControllerIntegrationTest`), T018 (`AdminHolidayControllerTest`) は並列実行可能
- **Phase 4 (US2)**: T022 (`IssueController`/`issues/list.html`), T023 (backend tests), T024 (frontend tests) は別ファイルで並列実行可能
- **Phase 6 (Polish)**: T028, T029, T030 は並列実行可能

---

## Implementation Strategy

### MVP First (User Story 1 + User Story 2)

1. Phase 1（DDL/DML）および Phase 2（Entity/Repository/DTO）を完了
2. Phase 3（US1：祝日管理＋ガントチャート祝日表示）および Phase 4（US2：ガントチャート・チケット一覧の表示件数選択）を実装・テスト
3. Phase 5（US3：イナズマ線オプション＋任意基準日）を実装
4. Phase 6（ドキュメント同期・全テスト・Checkstyle・Spotless パス確認）を完了
