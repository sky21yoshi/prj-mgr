# Tasks: 活動（アクティビティ）タイムラインの追加

**Input**: Design documents from `/specs/025-activity-timeline/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: 本プロジェクト憲法（Constitution 原則 III）に基づき、`backend` および `frontend` の単体・MockMvc 統合テストを含める。

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Web app**: `backend/src/`, `frontend/src/`, `docs/` at repository root

---

## Phase 1: Setup（リポジトリクエリ・DTO 定義）

**Purpose**: 4 つのデータソース（チケット・変更履歴・工数記録・コミット）の期間＆プロジェクト絞り込みクエリとバックエンド／フロントエンド DTO を整備する

- [X] T001 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueRepository.java` に期間・プロジェクト ID 群条件でチケット起票を日時降順取得する `findRecentCreatedByProjectIds(Collection<Long> projectIds, OffsetDateTime from, OffsetDateTime to, Pageable pageable)` を追加する
- [X] T002 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueJournalRepository.java` に期間・プロジェクト ID 群条件で変更履歴・コメントを日時降順取得する `findRecentByProjectIds(Collection<Long> projectIds, OffsetDateTime from, OffsetDateTime to, Pageable pageable)` を追加する
- [X] T003 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/TimeEntryRepository.java` に期間・プロジェクト ID 群条件で工数記録を日時降順取得する `findRecentByProjectIds(Collection<Long> projectIds, OffsetDateTime from, OffsetDateTime to, Pageable pageable)` を追加する
- [X] T004 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/RepositoryCommitRepository.java` に期間・プロジェクト ID 群条件でコミット履歴を日時降順取得する `findRecentByProjectIds(Collection<Long> projectIds, OffsetDateTime from, OffsetDateTime to, Pageable pageable)` を追加する
- [X] T005 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/ActivityItem.java` を新規作成し、`specs/025-activity-timeline/data-model.md` の `ActivityItem.eventType`、`ActivityItem.eventTypeLabel`、`ActivityItem.sourceId`、`ActivityItem.occurredAt`、`ActivityItem.occurredDate`、`ActivityItem.projectId`、`ActivityItem.projectName`、`ActivityItem.targetId`、`ActivityItem.title`、`ActivityItem.summary`、`ActivityItem.actorName` を定義する
- [X] T006 `backend/src/main/java/org/parfait/prjmgr/backend/dto/ActivityResponse.java` を新規作成し、`specs/025-activity-timeline/data-model.md` の `ActivityResponse.today`、`ActivityResponse.fromDate`、`ActivityResponse.toDate`、`ActivityResponse.projectId`、`ActivityResponse.selectedTypes`、`ActivityResponse.limit`、`ActivityResponse.truncated`、`ActivityResponse.items` を定義する（depends on T005）
- [X] T007 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に `ActivityItemDto` および `ActivityResponseDto` を追加し、`specs/025-activity-timeline/data-model.md` の各フィールド定義と一致させる

---

## Phase 2: Foundational（活動集約 API・フロントエンド API クライアント基盤）

**Purpose**: すべてのユーザーストーリーの土台となる `GET /api/activities` サービス・コントローラおよび `BackendApiClient.getActivities` を構築する

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T008 `backend/src/main/java/org/parfait/prjmgr/backend/service/ActivityService.java` を新規作成し、`AuthorizationService` によるプロジェクト閲覧権限チェック（`projectId` 指定時は不在 `404`・非公開 `403`、未指定時は公開＋所属プロジェクト ID 群のみ対象）、JST `Clock` 注入による既定 30 日期間・逆転補正、`types` 未指定／全解除時の全 4 種別フォールバック、`PageRequest.of(0, limit + 1)` による 4 種別動的集約、安定マージソート、`truncated` 判定、および 120 文字要約省略を `specs/025-activity-timeline/data-model.md` に準拠して実装する（depends on T001, T002, T003, T004, T006）
- [X] T009 `backend/src/main/java/org/parfait/prjmgr/backend/controller/ActivityController.java` を新規作成し、`GET /api/activities`（Bearer JWT 認証必須、`projectId` / `types` / `from` / `to` / `limit` クエリ対応）を `specs/025-activity-timeline/contracts/activity-api.md` に準拠して実装する（depends on T008）
- [X] T010 `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に `getActivities(String token, Long projectId, List<String> types, LocalDate from, LocalDate to, Integer limit)` メソッドを追加する（depends on T007, T009）

**Checkpoint**: Foundation ready - activity timeline UI, MyPage integration, and tests can now proceed

---

## Phase 3: User Story 1 - 活動タイムラインでの最新更新の時系列確認 (Priority: P1) 🎯 MVP

**Goal**: 共通ヘッダー・プロジェクト詳細から活動タイムライン画面（`/activities`）を開き、4 種別のイベントを JST 日付見出しごとに時系列確認し、対象画面へ遷移できるようにする

**Independent Test**: 4 種別イベントが存在する状態で `/activities` を開き、JST 日付ごとに降順表示され、チケット関連は `/issues/{id}`、コミットは `/projects/{id}/repository` へ遷移できることで検証できる

### Implementation & Tests for User Story 1

- [X] T011 [P] [US1] `frontend/src/main/resources/templates/fragments/layout.html` のログイン時ナビゲーションへ「活動」（`/activities`）リンクを追加し、`frontend/src/main/resources/templates/projects/detail.html` のアクションボタン群へ「活動」（`/activities?projectId={id}`）ボタンを追加する
- [X] T012 [P] [US1] `frontend/src/main/resources/static/css/style.css` に活動タイムライン用スタイル（`.activity-day-group`, `.activity-day-header`, `.activity-list`, `.activity-row`, `.activity-time`, `.badge-act-created`, `.badge-act-updated`, `.badge-act-time`, `.badge-act-commit`）を追加する
- [X] T013 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ActivityController.java` を新規作成し、`GET /activities` で閲覧可能プロジェクト一覧と `getActivities` を取得し、JST 日付ごとの `LinkedHashMap<LocalDate, List<ActivityItemDto>>` グルーピングおよび前／次 30 日期間パラメータを組み立てて `activities/index` へ渡す処理を実装する（depends on T010）
- [X] T014 [US1] `frontend/src/main/resources/templates/activities/index.html` を新規作成し、日付別グルーピングタイムライン（時刻・種別バッジ・プロジェクト名・タイトルリンク［チケット詳細／工数管理／リポジトリ画面］・詳細抜粋・実行者名・0 件空状態）を `specs/025-activity-timeline/contracts/activity-ui.md` に準拠して実装する（depends on T012, T013）
- [X] T015 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/service/ActivityServiceTest.java` を新規作成し、4 種別マージソート・JST 日付変換・種別未指定フォールバック・期間逆転補正・120 文字省略・上限超過 `truncated` 判定・200 件データ処理性能（SC-004）を単体テストで検証する

---

## Phase 4: User Story 2 - プロジェクト・種別・期間による絞り込みと権限保護 (Priority: P1)

**Goal**: 活動タイムライン画面でプロジェクト・イベント種別（4 種別複数選択）・期間指定・前／次 30 日移動・上限超過通知を提供し、非公開プロジェクトの厳格な閲覧制御を検証する

**Independent Test**: プロジェクト・種別・期間の絞り込みと前／次期間移動が機能し、非公開プロジェクトのイベントが全体表示に 0 件・直接指定で `403` となることで検証できる

### Implementation & Tests for User Story 2

- [X] T016 [US2] `frontend/src/main/resources/templates/activities/index.html` に絞り込みフォーム（プロジェクト選択・4 種別チェックボックス・開始日／終了日入力・「適用」「リセット」・前／次 30 日移動リンク）および `truncated == true` 時の上限超過通知バナーを統合する（depends on T014）
- [X] T017 [P] [US2] `backend/src/test/java/org/parfait/prjmgr/backend/controller/ActivityControllerIntegrationTest.java` を新規作成し、`GET /api/activities` の未認証 `401`、非公開プロジェクト直接指定 `403`（SC-003）、不存在プロジェクト `404`、全体表示での非公開プロジェクト完全除外、4 種別（起票・更新・工数・コミット）の統合取得、および `types` / `from` / `to` 絞り込みを MockMvc 統合テストで検証する
- [X] T018 [P] [US2] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/ActivityControllerTest.java` を新規作成し、未認証 `/login` リダイレクト、日付グルーピング描画、種別／期間パラメータ引き渡し、上限超過通知、およびコミットイベントのリポジトリ遷移リンクを MockMvc テストで検証する

---

## Phase 5: User Story 3 - マイページ（ダッシュボード）での「最近の活動」表示 (Priority: P2)

**Goal**: ログイン中のマイページ（`/`）に「最近の活動」カード（最新最大 10 件＋「すべての活動を見る」リンク）を追加し、既存の未ログイン表示・401 フォールバックとの後方互換を維持する

**Independent Test**: ログイン状態で `/` を開き、「最近の活動」カードに最新活動と「すべての活動を見る」リンクが表示され、未ログイン表示・401 フォールバックが壊れないことで検証できる

### Implementation & Tests for User Story 3

- [X] T019 [US3] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/HomeController.java` を更新し、ログイン時に `apiClient.getActivities(token, null, null, null, null, 10)` を呼び出して `recentActivities` モデル属性を設定する（depends on T010）
- [X] T020 [US3] `frontend/src/main/resources/templates/index.html` のログイン時領域に「最近の活動」カード（最新最大 10 件・日時／種別バッジ／プロジェクト／リンク／実行者・0 件空状態・「すべての活動を見る」リンク `/activities`）を追加する（depends on T019）
- [X] T021 [P] [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/HomeControllerTest.java` を更新し、ログイン時マイページでの「最近の活動」カード描画および未ログイン／401 フォールバック後方互換を検証する（depends on T020）

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: 設計ドキュメント一式を同期更新し、全モジュールのテスト・Checkstyle・Spotless・JaCoCo を検証する

- [X] T022 [P] `docs/03_interface.md` に `GET /api/activities` の仕様を追記し、`docs/04_display.md`・`docs/11_use_manual.md`・`docs/99_implement.md`・`docs/screens/README.md`・`docs/screens/SCR-01_dashboard.md` を更新のうえ `docs/screens/SCR-23_activities.md` を新規作成する
- [X] T023 `backend` および `frontend` の双方で `mvn spotless:apply test checkstyle:check spotless:check` を実行して違反・失敗 0 件を確認し、`specs/025-activity-timeline/quickstart.md` に沿った最終確認を行う

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: T001〜T005, T007 は並列実行可能。T006 は T005 に依存
- **Phase 2 (Foundational)**: Phase 1 完了後に T008 → T009 → T010 の順で実施
- **Phase 3–5 (US1 → US2 → US3)**: T011 / T012 / T015 / T017 / T018 は並列実行可能。`activities/index.html`（T014 → T016）およびマイページ（T019 → T020 → T021）は順次統合
- **Phase 6 (Polish)**: T022（ドキュメント同期）と T023（品質ゲート）で完了

### Implementation Strategy

- **MVP First**: Phase 1 + Phase 2 + Phase 3（US1）完了時点で、4 種別の活動タイムラインを日付別に閲覧・遷移可能。
- **Incremental Delivery**: US2（絞り込み・期間移動・上限通知・権限テスト）→ US3（マイページ「最近の活動」）→ Polish（ドキュメント同期・全品質ゲート）の順で仕上げる。
