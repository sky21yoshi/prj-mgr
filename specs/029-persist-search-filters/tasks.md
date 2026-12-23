---
description: "検索条件の保存と作業完了後の自動復元（029-persist-search-filters）実装タスクリスト"
---

# Tasks: 検索条件の保存と作業完了後の自動復元

**Input**: Design documents from `/specs/029-persist-search-filters/`
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/search-filter-persistence.md`, `quickstart.md`

**Tests**: 本リポジトリの憲法（Constitution III）に基づき、単体テストおよび統合テスト（MockMvc）を含めます。

**Organization**: ユーザーストーリー単位（P1 → P2 → P3）で独立実装・独立検証できるよう構成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）
- すべてのタスクに対象ファイルパスを明記

## Path Conventions

- **Frontend**: `frontend/src/main/java/org/parfait/prjmgr/frontend/` / `frontend/src/main/resources/templates/` / `frontend/src/test/java/org/parfait/prjmgr/frontend/`
- **Docs**: `docs/`

---

## Phase 1: Foundational (共通セッションストア基盤)

**Purpose**: 全 9 画面で共通利用する検索条件セッションストアと、ログアウト／セッション切れ時の自動破棄連携を構築する

**⚠️ CRITICAL**: Phase 1 完了後にユーザーストーリー実装（Phase 2〜4）を開始する

- [X] T001 画面別検索条件ストア `SearchFilterSessionStore` を新規作成し、`data-model.md` の `PRJ_MGR_SAVED_SEARCH_FILTERS` セッション構造・画面キー定数・`save` / `load` / `clear` / `clearAll` / `isResetRequest` / `hasAnyParam` / パラメータ抽出＆型変換ヘルパーを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/web/SearchFilterSessionStore.java`
- [X] T002 `SessionAuthHelper#clear` で `SearchFilterSessionStore.clearAll(session)` を呼び出し、ログアウトおよび 401 セッション切れ時に保存済み検索条件を確実に破棄するよう更新する in `frontend/src/main/java/org/parfait/prjmgr/frontend/web/SessionAuthHelper.java`
- [X] T003 [P] `SearchFilterSessionStoreTest` を作成し、画面別独立保存・復元・単一画面クリア・全クリア・`SessionAuthHelper#clear` 連動破棄を検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/web/SearchFilterSessionStoreTest.java`

**Checkpoint**: 共通ストアとセッション破棄連携が整い、各画面への組み込みを開始可能

---

## Phase 2: User Story 1 - チケット一覧での検索条件保存と作業完了後の自動復元 (Priority: P1) 🎯 MVP

**Goal**: チケット一覧（`/issues`）で検索条件・表示件数・ページ番号を自動保存し、詳細閲覧・編集・削除・一括編集・新規起票後の復帰時に自動復元（総ページ数超過時は最終ページへ自動補正）し、「リセット」で明示クリアできるようにする

**Independent Test**: チケット一覧で検索条件＋2 ページ目を指定後、条件未指定で `/issues` を再訪した際に検索条件・ページが復元されること、削除等でページ数減少時に最終ページへ補正されること、および `/issues?reset=1` でクリアされることを単独検証できる

### Implementation for User Story 1

- [X] T004 [US1] `IssueController#list` に `SearchFilterSessionStore`（`screenKey = "issues"`）を組み込み、`reset=1` 時のクリア＆リダイレクト、条件未指定時の復元、明示指定時の優先＆正常時保存、不正フィルタ時の非保存、API エラー時の自動クリア、および `page > 0` 超過時の最終ページ自動補正（`data-model.md`・`contracts/search-filter-persistence.md` 準拠）を実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java`
- [X] T005 [P] [US1] チケット一覧画面の「リセット」リンクに `reset=1`（`@{/issues(reset=1)}`）を付与する in `frontend/src/main/resources/templates/issues/list.html`

### Tests for User Story 1

- [X] T006 [US1] `SearchFilterPersistenceTest` を作成し、チケット一覧の保存・作業完了後復元・フォーム入力状態維持・ページ番号最終ページ自動補正・`reset=1` クリア・不正条件非保存を検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/SearchFilterPersistenceTest.java`

**Checkpoint**: User Story 1（MVP）が単体で動作・テスト可能

---

## Phase 3: User Story 2 - 検索条件を持つ全画面への統一適用 (Priority: P2)

**Goal**: 残り 8 画面（ガントチャート、カレンダー、カンバンボード、活動、工数管理、チケットテンプレート一覧、祝日・休日管理、ロードマップ）にも同一の保存・復元・リセット・エラー自動クリアを統一適用する

**Independent Test**: 対象 8 画面それぞれで絞り込み条件適用 → 条件未指定再訪（または登録・編集・削除後リダイレクト）での条件復元、および `?reset=1` でのクリアを単独検証できる

### Implementation for User Story 2

- [X] T007 [P] [US2] `GanttController` および `gantt/index.html` に `screenKey = "gantt"` の保存・復元・`?reset=1` クリア・エラー時自動クリアを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/GanttController.java`, `frontend/src/main/resources/templates/gantt/index.html`
- [X] T008 [P] [US2] `CalendarController` および `calendar/index.html` に `screenKey = "calendar"` の保存・復元・`?reset=1` クリア・エラー時自動クリアを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/CalendarController.java`, `frontend/src/main/resources/templates/calendar/index.html`
- [X] T009 [P] [US2] `KanbanController` および `kanban/index.html` に `screenKey = "kanban"` の保存・復元・`?reset=1` クリア・エラー時自動クリアを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/KanbanController.java`, `frontend/src/main/resources/templates/kanban/index.html`
- [X] T010 [P] [US2] `ActivityController` および `activities/index.html` に `screenKey = "activities"` の保存・復元・`?reset=1` クリア・エラー時自動クリアを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ActivityController.java`, `frontend/src/main/resources/templates/activities/index.html`
- [X] T011 [P] [US2] `TimeEntryController` および `time-entries/list.html` に `screenKey = "time-entries"` の保存・復元・`?reset=1` リセット導線・エラー時自動クリアを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeEntryController.java`, `frontend/src/main/resources/templates/time-entries/list.html`
- [X] T012 [P] [US2] `IssueTemplateController` および `issue-templates/list.html` に `screenKey = "issue-templates"` の保存・復元・`?reset=1` リセット導線・エラー時自動クリアを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueTemplateController.java`, `frontend/src/main/resources/templates/issue-templates/list.html`
- [X] T013 [P] [US2] `AdminHolidayController` および `admin/holidays.html` に `screenKey = "admin-holidays"` の保存・復元・`?reset=1` リセット導線・エラー時自動クリアを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AdminHolidayController.java`, `frontend/src/main/resources/templates/admin/holidays.html`
- [X] T014 [P] [US2] `RoadmapController` および `projects/roadmap.html` にプロジェクト単位の `screenKey = "roadmap:" + projectId` 保存・復元・`?reset=1` リセット導線・エラー時自動クリアを実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/RoadmapController.java`, `frontend/src/main/resources/templates/projects/roadmap.html`

### Tests for User Story 2

- [X] T015 [US2] `SearchFilterPersistenceTest` に残り 8 画面（ガント・カレンダー・カンバン・活動・工数・テンプレート・祝日・ロードマップ）の保存・復元・リセット・画面間独立性の検証ケースを追加する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/SearchFilterPersistenceTest.java`

**Checkpoint**: 全 9 画面で統一した検索条件の保存・復元・リセットが動作・テスト可能

---

## Phase 4: User Story 3 - 明示的条件付き遷移の優先・ユーザー分離・安全フォールバック (Priority: P3)

**Goal**: プロジェクト詳細やマイページからの条件付きリンクが古い保存条件より優先されること、ログアウト後の別ユーザーへ漏洩しないこと、および削除済み・権限喪失済み保存条件で自動クリア回復することを保証する

**Independent Test**: 別プロジェクト指定リンク遷移時の上書き動作、ログアウト後の初期状態復帰、および 403/404 API エラー発生時のエラー通知＋保存条件自動クリアを単独検証できる

### Tests & Verification for User Story 3

- [X] T016 [US3] `SearchFilterPersistenceTest` に、プロジェクト A 保存後のプロジェクト B リンク遷移優先＆上書き、ログアウト後の検索条件破棄（別ユーザー非継承）、および保存済み条件での 403/404 API エラー時のエラー通知＋自動クリア回復テストを追加する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/SearchFilterPersistenceTest.java`

**Checkpoint**: 全ユーザーストーリー（US1〜US3）が独立して動作・テスト可能

---

## Phase 5: Polish & Cross-Cutting Concerns (ドキュメント同期・品質ゲート)

**Purpose**: 設計ドキュメントを同期し、Frontend 全テスト・Checkstyle・Spotless 品質ゲートを通過させる

- [X] T017 [P] 画面レイアウト定義書・画面詳細設計書共通仕様・利用マニュアルへ検索条件の自動保存／復元／リセット仕様を追記する in `docs/04_display.md`, `docs/screens/README.md`, `docs/11_use_manual.md`
- [X] T018 Frontend モジュールで `mvn spotless:apply clean test checkstyle:check spotless:check` を実行し、全テスト合格・Checkstyle 違反 0 件・Spotless 準拠を確認する（`quickstart.md` 検証） in `frontend/pom.xml`

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Foundational)**: 依存なし — 即座に開始可能（**全ユーザーストーリーをブロック**）
- **Phase 2 (US1 - P1 MVP)**: Phase 1 完了後に開始可能
- **Phase 3 (US2 - P2)**: Phase 1 完了後に開始可能（T007〜T014 の 8 画面はすべて独立ファイルのため並列実行可能）
- **Phase 4 (US3 - P3)**: Phase 2〜3 完了後にエッジケース・優先・分離の総合テストを実施
- **Phase 5 (Polish)**: 全ユーザーストーリー完了後に実施

### Parallel Opportunities

- **Phase 2**: T004 と T005 は並列実行可能
- **Phase 3**: T007〜T014 の 8 タスクはすべて別コントローラ・別テンプレートのため完全並列実行可能

### Implementation Strategy

1. Phase 1（共通ストア＋`SessionAuthHelper` 連動＋単体テスト）
2. Phase 2（チケット一覧 MVP＋ページ番号自動補正）
3. Phase 3（残り 8 画面への並列横展開）
4. Phase 4（優先・分離・エラー自動クリア検証）
5. Phase 5（ドキュメント同期＋品質ゲート全パス）
