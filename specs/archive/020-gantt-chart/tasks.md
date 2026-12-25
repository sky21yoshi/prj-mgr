# Tasks: ガントチャート描画機能

**Input**: Design documents from `/specs/020-gantt-chart/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: 本プロジェクト憲法（Constitution 原則 III）に基づき、`backend` および `frontend` の単体テスト・MockMvc 統合テストを各ユーザーストーリーおよび品質ゲートに含める。

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Web app**: `backend/src/`, `frontend/src/`, `docs/` at repository root

---

## Phase 1: Setup（共有リポジトリメソッド・DTO 定義）

**Purpose**: バックエンド・フロントエンド間で共有するガントチャート用 DTO およびバージョン検索リポジトリメソッドを整備する

- [X] T001 `backend/src/main/java/org/parfait/prjmgr/backend/repository/VersionRepository.java` に複数プロジェクト ID かつ期日設定済みバージョンを期日・ID 昇順で取得するメソッド（`findByProjectIdInAndDueDateIsNotNullOrderByDueDateAscIdAsc` および `findByProjectIdAndDueDateIsNotNullOrderByDueDateAscIdAsc`）を追加する
- [X] T002 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/GanttIssueItem.java` を新規作成し、`specs/020-gantt-chart/data-model.md` の `GanttIssueItem.id`、`GanttIssueItem.projectId`、`GanttIssueItem.projectName`、`GanttIssueItem.parentId`、`GanttIssueItem.displayParentId`、`GanttIssueItem.depth`、`GanttIssueItem.hasChildren`、`GanttIssueItem.trackerName`、`GanttIssueItem.statusName`、`GanttIssueItem.closed`、`GanttIssueItem.priorityName`、`GanttIssueItem.versionId`、`GanttIssueItem.versionName`、`GanttIssueItem.subject`、`GanttIssueItem.assigneeName`、`GanttIssueItem.assigneeGroupName`、`GanttIssueItem.startDate`、`GanttIssueItem.dueDate`、`GanttIssueItem.actualStartDate`、`GanttIssueItem.actualEndDate`、`GanttIssueItem.doneRatio`、`GanttIssueItem.delayed` を定義する
- [X] T003 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/GanttMilestoneItem.java` を新規作成し、`specs/020-gantt-chart/data-model.md` の `GanttMilestoneItem.id`、`GanttMilestoneItem.projectId`、`GanttMilestoneItem.projectName`、`GanttMilestoneItem.name`、`GanttMilestoneItem.dueDate`、`GanttMilestoneItem.status` を定義する
- [X] T004 `backend/src/main/java/org/parfait/prjmgr/backend/dto/GanttResponse.java` を新規作成し、`specs/020-gantt-chart/data-model.md` の `GanttResponse.today`、`GanttResponse.rangeStart`、`GanttResponse.rangeEnd`、`GanttResponse.totalCount`、`GanttResponse.maxItems`、`GanttResponse.truncated`、`GanttResponse.items`、`GanttResponse.milestones` を定義する（depends on T002, T003）
- [X] T005 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に `GanttResponseDto`、`GanttIssueItemDto`、`GanttMilestoneItemDto` を追加し、`specs/020-gantt-chart/data-model.md` の各フィールド定義と一致させる

---

## Phase 2: Foundational（バックエンド API・フロントエンドクライアント基盤）

**Purpose**: すべてのユーザーストーリーが依存する `GET /api/gantt` サービス・エンドポイントおよびフロントエンド API クライアント・コントローラ骨格を構築する

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T006 `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` の動的検索 `Specification<Issue>` 組み立てロジックをパッケージ／サービス内で再利用可能なメソッド（`buildSearchSpecification(...)`）として抽出し、既存チケット検索の動作を変更しないことを維持する
- [X] T007 `backend/src/main/java/org/parfait/prjmgr/backend/service/GanttService.java` を新規作成し、`AuthorizationService` による権限検証（`projectId` 明示指定時の不在 `404`・非公開 `403` チェックおよび公開／所属プロジェクト限定）、同一階層ソート（開始予定日昇順・null 末尾 → 期日昇順・null 末尾 → ID 昇順）、反復 DFS による親子階層展開・親除外時ルート昇格・循環参照保護、500 件上限適用と `GanttResponse.totalCount` / `GanttResponse.maxItems` / `GanttResponse.truncated` / `GanttIssueItem.hasChildren` 再確定、JST `Clock` 注入による `GanttResponse.today` / `GanttIssueItem.delayed` / `GanttResponse.rangeStart` / `GanttResponse.rangeEnd` 算出、および権限内マイルストーン抽出（`GanttResponse.milestones`）を `specs/020-gantt-chart/data-model.md` と `specs/020-gantt-chart/contracts/gantt-api.md` に準拠して実装する（depends on T001, T004, T006）
- [X] T008 `backend/src/main/java/org/parfait/prjmgr/backend/controller/GanttController.java` を新規作成し、`GET /api/gantt` エンドポイント（Bearer JWT 認証、全検索クエリパラメータ受理）を `specs/020-gantt-chart/contracts/gantt-api.md` に準拠して実装する（depends on T007）
- [X] T009 `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に `getGantt(...)` メソッドを追加し、`GET /api/gantt` へのクエリパラメータ送信と `GanttResponseDto` デシリアライズを実装する（depends on T005, T008）
- [X] T010 `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/GanttController.java` の骨格を新規作成し、`GET /gantt` のセッション認証（`SessionAuthHelper.requireToken`）、マスタ・プロジェクト一覧取得、`apiClient.getGantt(...)` 呼び出し、および `ganttDataJson` のモデル設定を実装する（depends on T009）

**Checkpoint**: Foundation ready - user story implementation can now begin in parallel

---

## Phase 3: User Story 1 - プロジェクト・チケットの工程表（ガントチャート）表示 (Priority: P1) 🎯 MVP

**Goal**: 認証済み利用者が共通ナビゲーションからガントチャート画面を開き、親子階層（折りたたみ／展開対応）・予定バー・進捗率・単日マーカー・JST 当日ライン・ツールチップ・チケット詳細遷移を利用できる状態にする

**Independent Test**: 開始予定日・期日・進捗率が設定された親子チケットが存在する状態で `/gantt` を開き、左ペインの親子階層表示・折りたたみ連動、右ペインの予定バー／進捗塗りつぶし／今日ライン、ツールチップ表示、および `/issues/{id}` 遷移が正しく機能することで独立して検証できる

### Implementation for User Story 1

- [X] T011 [P] [US1] `frontend/src/main/resources/templates/fragments/layout.html` のログイン時ナビゲーション（`.topbar-nav`）に「ガントチャート」（`/gantt`）リンクを追加する
- [X] T012 [P] [US1] `frontend/src/main/resources/static/css/gantt.css` を新規作成し、ワイドコンテナ、単一スクロールコンテナ＋Sticky 左ペイン（`position: sticky; left: 0` による左右行高さ・縦スクロール同期）、2 段 Sticky ヘッダー、週末背景色、今日ライン、予定バー・進捗塗りつぶし、単日マーカー、ツールチップ、空状態のスタイルを実装する
- [X] T013 [US1] `frontend/src/main/resources/templates/gantt/index.html` を新規作成し、ページヘッダー、`<script id="gantt-data" type="application/json">` 埋め込み、空状態メッセージ、基本凡例、およびガントチャート描画コンテナを `specs/020-gantt-chart/contracts/gantt-ui.md` に沿って構築する（depends on T010, T012）
- [X] T014 [US1] `frontend/src/main/resources/static/js/gantt-chart.js` を新規作成し、日単位タイムライン描画、親子階層インデント（視覚上限 5 段）、親チケット折りたたみ／展開（孫以下連動・子の個別折りたたみ状態保持）、予定バー（同日 1 日幅確保・進捗率塗りつぶし）・単日マーカー（開始点／締切点）・日付未設定行（バーなし）・前後逆転データ安全フォールバック・JST 今日ライン描画、ツールチップ表示（マウスオーバー／キーボードフォーカス対応）、および題名・バークリックによる `/issues/{id}` 遷移を実装する（depends on T013）

### Tests for User Story 1

- [X] T015 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/service/GanttServiceTest.java` を新規作成し、同一階層ソート（開始予定日昇順・null 末尾 → 期日昇順・null 末尾 → ID 昇順）、親子階層展開・親除外時ルート昇格・循環参照保護、500 件上限トリミングと `totalCount` / `truncated` / `hasChildren`、および初期表示期間算出（日付あり／日付なしフォールバック）を単体テストで検証する
- [X] T016 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/controller/GanttControllerIntegrationTest.java` を新規作成し、`GET /api/gantt` の未認証 `401`、非公開プロジェクト直接指定 `403`、存在しないプロジェクト指定 `404`、一般ユーザーの公開／所属プロジェクト限定抽出、および正常 JSON レスポンス構造を MockMvc 統合テストで検証する

**Checkpoint**: User Story 1（MVP）が独立して動作・検証可能な状態になる

---

## Phase 4: User Story 2 - 表示粒度の切替・期間移動と絞り込み検索 (Priority: P2)

**Goal**: 時間軸の表示粒度切替（日／週／月）、期間移動（前の期間／次の期間／今日へ移動）、チケット一覧と統一された絞り込み・リセット、プロジェクト詳細からの初期絞り込み遷移、および 500 件上限超過警告を提供する

**Independent Test**: 複数プロジェクト・複数ステータス・複数月にまたがるチケットで日／週／月切替、前後移動、「今日へ移動」、各絞り込み条件とリセット、および `/projects/{id}` からの遷移が正しく動作することで独立して検証できる

### Implementation for User Story 2

- [X] T017 [P] [US2] `frontend/src/main/resources/templates/projects/detail.html` の操作ボタン群に「ガントチャート」（`/gantt?projectId={id}`）ボタンを追加する
- [X] T018 [US2] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/GanttController.java` に絞り込みクエリ解析（`projectId`、`statusId`［未指定時 `"open"`］、`trackerId`、`priorityId`、`assignee` 統合セレクト、`versionId`、`keyword`）、`projectId` 選択時の対象バージョン一覧取得、不正クエリ値時の安全フォールバック、および 403/404 バックエンドエラー時のエラーアラート表示を実装する
- [X] T019 [US2] `frontend/src/main/resources/templates/gantt/index.html` に絞り込み検索フォーム（プロジェクト・トラッカー・ステータス・優先度・統合担当者・対象バージョン・キーワード・絞り込み／リセット）、粒度切替（日／週／月）および期間移動（前の期間／今日へ移動／次の期間）ツールバー、500 件上限超過警告バナーを追加する（depends on T018）
- [X] T020 [US2] `frontend/src/main/resources/static/js/gantt-chart.js` に「日／週／月」の粒度切替再描画（1 日幅：日 32px・週 14px・月 5px、対応ヘッダー切替）、粒度別シフト幅（日 1 か月・週 3 か月・月 6 か月）での「前の期間」「次の期間」移動、および「今日へ移動」（範囲外時の表示期間再設定＋ビューポート内スクロール）を実装する（depends on T014, T019）

### Tests for User Story 2

- [X] T021 [P] [US2] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/GanttControllerTest.java` を新規作成し、未ログイン時 `/login` リダイレクト、デフォルト「未クローズ」絞り込み、`projectId` 初期絞り込みとバージョン一覧設定、統合担当者・キーワード検索、不正クエリ値、403/404 エラー表示、および 500 件超過警告モデル設定を MockMvc テストで検証する

**Checkpoint**: User Story 1・2 の双方が独立して動作・検証可能な状態になる

---

## Phase 5: User Story 3 - 予実比較・遅延強調・マイルストーン表示 (Priority: P3)

**Goal**: 予定バーと上下 2 段で比較できる実績バー（初期 ON、ON/OFF でコンパクト行高さ切替）、JST 当日基準の遅延強調（完了・却下除外）、およびバージョン期日のマイルストーン目印・完全凡例を提供する

**Independent Test**: 実績日付（開始日・完了日、および進行中の開始日のみ）を持つチケット、期日超過の未完了・完了チケット、および期日付きバージョンが存在する状態で、2 段予実バーと ON/OFF 切替、遅延強調、マイルストーン目印が正しく描画されることで独立して検証できる

### Implementation for User Story 3

- [X] T022 [P] [US3] `frontend/src/main/resources/static/css/gantt.css` に上下 2 段予実バー（`--gantt-row-height: 46px` / コンパクト時 `--gantt-row-height-compact: 32px`）、実績バー・進行中実績バー・実績単日マーカー、遅延強調スタイル（赤系＋状態識別）、マイルストーン縦線・菱形アイコン・重複回避ラベル、および凡例要素のスタイルを追加する
- [X] T023 [US3] `frontend/src/main/resources/templates/gantt/index.html` のツールバーに「実績バーを表示」チェックボックス（初期 ON）を追加し、凡例に予定バー・進捗・実績バー・遅延・単日マーカー・今日ライン・マイルストーンを網羅表示する（depends on T019, T022）
- [X] T024 [US3] `frontend/src/main/resources/static/js/gantt-chart.js` に 2 段実績バー描画（確定実績 `actualStartDate`〜`actualEndDate`、未クローズ進行中実績 `actualStartDate`〜`max(actualStartDate, today)`、片側実績単日マーカー）、実績表示 ON/OFF 切替（`.gantt-compact` 切替による左右行高さ同期維持）、遅延強調（`delayed == true`、完了・却下除外）、およびマイルストーン目印描画（同日複数重複回避・ツールチップ）を実装する（depends on T020, T023）

### Tests for User Story 3

- [X] T025 [P] [US3] `backend/src/test/java/org/parfait/prjmgr/backend/service/GanttServiceTest.java` および `backend/src/test/java/org/parfait/prjmgr/backend/controller/GanttControllerIntegrationTest.java` に JST 当日境界での遅延判定（期日＝当日は遅延外、期日＜当日かつ未クローズは遅延、完了・却下は遅延外）、進行中実績を含めた初期表示期間算出、および権限内プロジェクトの期日ありバージョンのみ抽出されるマイルストーン検証テストを追加する

**Checkpoint**: 全 3 つのユーザーストーリー（P1〜P3）が独立して動作・検証可能な状態になる

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: `AGENTS.md` および Constitution に基づき設計ドキュメント一式を同期更新し、テスト・Checkstyle・Spotless の全品質ゲートを検証する

- [X] T026 [P] `docs/03_interface.md` に `GET /api/gantt` のエンドポイント・パラメータ・レスポンス・エラー仕様を追記する
- [X] T027 [P] `docs/04_display.md` の画面一覧・画面遷移図・共通ヘッダー・プロジェクト詳細・ガントチャート画面（`/gantt`）仕様を更新する
- [X] T028 [P] `docs/screens/SCR-19_gantt.md` を新規作成してガントチャート画面の項目定義・イベント／JS 動作・連携 API・エラー処理を記載し、`docs/screens/README.md` に目次リンクを追記する
- [X] T029 [P] `docs/06_file.md` に新規追加ファイル一覧を追記し、`docs/11_use_manual.md` にガントチャート画面の利用手順を追記する
- [X] T030 `backend` および `frontend` の双方で `mvn test checkstyle:check spotless:check` を実行して違反・失敗 0 件を確認し、100 件データでのバックエンド応答時間確認（SC-002）および `specs/020-gantt-chart/quickstart.md` の検証項目に沿って最終確認を行う

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即時開始可能
- **Phase 2 (Foundational)**: Phase 1 完了後に開始 — すべてのユーザーストーリーの前提（ブロッカー）
- **Phase 3 (US1 - P1)**: Phase 2 完了後に開始（MVP）
- **Phase 4 (US2 - P2)**: Phase 2 完了後に開始可能（フロントエンドテンプレート／JS は US1 完了後に積み上げるのが安全）
- **Phase 5 (US3 - P3)**: Phase 2 完了後に開始可能（フロントエンド CSS/HTML/JS は US1・US2 の土台上に積み上げる）
- **Phase 6 (Polish)**: US1〜US3 完了後に実施

### User Story Dependencies

- **US1 (P1)**: Foundational のみに依存。他ストーリーなしで単独リリース・検証可能
- **US2 (P2)**: バックエンド側（T007/T008）は Foundational で完了済み。フロントエンド側（`GanttController.java`, `index.html`, `gantt-chart.js`）を US1 へ追加統合
- **US3 (P3)**: バックエンド側の遅延・マイルストーンデータは Foundational で完了済み。フロントエンド側（`gantt.css`, `index.html`, `gantt-chart.js`）へ予実 2 段バー・遅延強調・マイルストーン描画を追加統合

### Parallel Opportunities

- **Phase 1**: T001, T002, T003, T005 は別ファイルのため並列実行可能
- **Phase 3 (US1)**: T011（`layout.html`）、T012（`gantt.css`）、T015（`GanttServiceTest`）、T016（`GanttControllerIntegrationTest`）は並列実行可能
- **Phase 4 (US2)**: T017（`projects/detail.html`）と T018（`GanttController.java`）は並列実行可能
- **Phase 5 (US3)**: T022（`gantt.css`）と T025（バックエンドテスト追加）は並列実行可能
- **Phase 6 (Polish)**: T026, T027, T028, T029 のドキュメント更新はすべて並列実行可能

---

## Parallel Example: User Story 1

```text
# Phase 1 DTO 作成の並列実行例:
- T002: backend/.../dto/GanttIssueItem.java
- T003: backend/.../dto/GanttMilestoneItem.java
- T005: frontend/.../dto/ApiDtos.java

# Phase 3 (US1) UI アセットとバックエンドテストの並列実行例:
- T011: frontend/.../templates/fragments/layout.html
- T012: frontend/.../static/css/gantt.css
- T015: backend/.../service/GanttServiceTest.java
- T016: backend/.../controller/GanttControllerIntegrationTest.java
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）および Phase 2（Foundational）を完了する
2. Phase 3（User Story 1）を実装し、バックエンド単体・統合テスト（T015, T016）を実行する
3. **STOP and VALIDATE**: `/gantt` で親子階層・予定バー・進捗率・今日ライン・ツールチップ・詳細遷移を独立確認する

### Incremental Delivery

1. Setup + Foundational → `GET /api/gantt` およびクライアント基盤完成
2. User Story 1（P1）→ 基本ガントチャート描画（MVP）
3. User Story 2（P2）→ 粒度切替・期間移動・絞り込み・プロジェクト詳細導線・500 件警告追加
4. User Story 3（P3）→ 2 段実績バー・遅延強調・マイルストーン・完全凡例追加
5. Polish → `docs/` 同期更新および `backend`/`frontend` 全テスト・Checkstyle・Spotless パス確認
