# Tasks: ロードマップ画面（バージョン別進捗・達成状況）

**Input**: Design documents from `/specs/023-roadmap-view/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: 本プロジェクト憲法（Constitution 原則 III）に基づき、`backend` および `frontend` の単体テスト・MockMvc 統合テストを含める。

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Web app**: `backend/src/`, `frontend/src/`, `docs/` at repository root

---

## Phase 1: Setup（リポジトリ集計クエリ・DTO 定義）

**Purpose**: ロードマップ集約 API で使用する実績工数一括集計クエリおよびバックエンド／フロントエンド DTO を整備する

- [X] T001 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/TimeEntryRepository.java` に `sumHoursByIssueIdIn(Collection<Long> issueIds)`（`GROUP BY t.issue.id` による実績工数一括集計クエリ）を追加する
- [X] T002 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/RoadmapIssueItem.java` を新規作成し、`specs/023-roadmap-view/data-model.md` の `RoadmapIssueItem.id`、`RoadmapIssueItem.trackerId`、`RoadmapIssueItem.trackerName`、`RoadmapIssueItem.statusName`、`RoadmapIssueItem.closed`、`RoadmapIssueItem.rejected`、`RoadmapIssueItem.priorityName`、`RoadmapIssueItem.subject`、`RoadmapIssueItem.assigneeName`、`RoadmapIssueItem.assigneeGroupName`、`RoadmapIssueItem.dueDate`、`RoadmapIssueItem.doneRatio`、`RoadmapIssueItem.estimatedHours`、`RoadmapIssueItem.spentHours`、`RoadmapIssueItem.overdue` を定義する
- [X] T003 `backend/src/main/java/org/parfait/prjmgr/backend/dto/RoadmapVersionItem.java` を新規作成し、`specs/023-roadmap-view/data-model.md` の `RoadmapVersionItem.id`、`RoadmapVersionItem.name`、`RoadmapVersionItem.description`、`RoadmapVersionItem.dueDate`、`RoadmapVersionItem.status`、`RoadmapVersionItem.overdue`、`RoadmapVersionItem.totalIssueCount`、`RoadmapVersionItem.closedIssueCount`、`RoadmapVersionItem.openIssueCount`、`RoadmapVersionItem.rejectedIssueCount`、`RoadmapVersionItem.progressRate`、`RoadmapVersionItem.estimatedHoursTotal`、`RoadmapVersionItem.spentHoursTotal`、`RoadmapVersionItem.overBudget`、`RoadmapVersionItem.issues` を定義する（depends on T002）
- [X] T004 `backend/src/main/java/org/parfait/prjmgr/backend/dto/RoadmapResponse.java` を新規作成し、`specs/023-roadmap-view/data-model.md` の `RoadmapResponse.projectId`、`RoadmapResponse.projectIdentifier`、`RoadmapResponse.projectName`、`RoadmapResponse.today`、`RoadmapResponse.includeClosed`、`RoadmapResponse.trackerId`、`RoadmapResponse.versions`、`RoadmapResponse.unassignedOpenCount`、`RoadmapResponse.unassignedOpenIssues` を定義する（depends on T003）
- [X] T005 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に `RoadmapIssueItemDto`、`RoadmapVersionItemDto`、`RoadmapResponseDto` を追加し、`specs/023-roadmap-view/data-model.md` の各フィールド定義と一致させる

---

## Phase 2: Foundational（ロードマップ集約 API・フロントエンド基盤）

**Purpose**: すべてのユーザーストーリーの土台となる `GET /api/projects/{projectId}/roadmap` サービス・コントローラおよびフロントエンド API クライアント・コントローラを構築する

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T006 `backend/src/main/java/org/parfait/prjmgr/backend/service/RoadmapService.java` を新規作成し、`AuthorizationService.assertCanViewProject` による権限検証（非公開 `403` / 不在 `404`）、バージョン取得・`includeClosed` フィルタ・期日昇順ソート（null 末尾→バージョン名昇順→ID 昇順）、`trackerId` 絞り込み連動のチケット取得・実績工数一括集計（`TimeEntryRepository.sumHoursByIssueIdIn`）、却下ステータス（`"却下"`）除外による件数・進捗率（完了＝100%、未完了＝`doneRatio` 平均四捨五入、0 件時は `0`）・予定／実績工数合計および工数超過判定、JST `Clock` 注入による期日超過判定、ならびにバージョン未設定未完了チケット総件数・上位 10 件抽出を `specs/023-roadmap-view/data-model.md` に準拠して実装する（depends on T001, T004）
- [X] T007 `backend/src/main/java/org/parfait/prjmgr/backend/controller/RoadmapController.java` を新規作成し、`GET /api/projects/{projectId}/roadmap` エンドポイント（Bearer JWT 認証必須、`includeClosed`・`trackerId` クエリ対応）を `specs/023-roadmap-view/contracts/roadmap-api.md` に準拠して実装する（depends on T006）
- [X] T008 `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に `getProjectRoadmap(String token, Long projectId, boolean includeClosed, Long trackerId)` メソッドを追加する（depends on T005, T007）
- [X] T009 `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/RoadmapController.java` を新規作成し、`GET /projects/{projectId}/roadmap` で `getProjectRoadmap` およびマスタ（トラッカー一覧）を取得して `projects/roadmap` テンプレートへモデルを渡す処理を実装する（depends on T008）

**Checkpoint**: Foundation ready - user story UI rendering and tests can now proceed

---

## Phase 3: User Story 1 - プロジェクトのバージョン別進捗・達成状況の俯瞰 (Priority: P1) 🎯 MVP

**Goal**: プロジェクト詳細画面からロードマップ画面へ遷移し、進行中バージョンを期日昇順で進捗バー・達成率・完了／未完了件数・期日遅延強調・完了済みバージョン表示切替付きで確認できるようにする

**Independent Test**: 複数バージョン（期日あり・なし、進行中・完了済み）と完了／未完了／却下チケットが存在するプロジェクトで `/projects/{id}` からロードマップ画面を開き、バージョン別進捗バー・達成率・件数・遅延強調・完了済み切替が正しく表示されることで検証できる

### Implementation & Tests for User Story 1

- [X] T010 [P] [US1] `frontend/src/main/resources/templates/projects/detail.html` のアクションボタン群に「ロードマップ」ボタン（`/projects/{id}/roadmap`）を追加する
- [X] T011 [P] [US1] `frontend/src/main/resources/static/css/style.css` にロードマップ用スタイル（`.roadmap-version-card`, `.roadmap-progress-row`, `.roadmap-meta-row`, `.badge-overbudget`, `.roadmap-issue-closed`, `.roadmap-issue-rejected`, `.roadmap-unassigned-details`）を追加する
- [X] T012 [US1] `frontend/src/main/resources/templates/projects/roadmap.html` を新規作成し、ヘッダーカード（戻り導線・完了済みバージョン表示切替・トラッカー絞り込みフォーム）およびバージョン別進捗カード（バージョン名・ステータス・期日・遅延強調・説明・進捗バー・達成率・完了／未完了／総件数・0 件空状態）を `specs/023-roadmap-view/contracts/roadmap-ui.md` に準拠して実装する（depends on T009, T011）
- [X] T013 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/service/RoadmapServiceTest.java` を新規作成し、進捗率算出（完了＝100%・未完了＝`doneRatio`・0 件＝`0%`・却下除外）、バージョン期日昇順ソート、`includeClosed` 切替、JST 期日超過判定（全完了時は遅延なし）、トラッカー絞り込み再集計、工数超過判定、および 10 バージョン・100 件チケットの処理性能（SC-004）を単体テストで検証する

---

## Phase 4: User Story 2 - バージョン配下チケットの確認とトラッカー絞り込み (Priority: P1)

**Goal**: 各バージョンカード配下に紐づくチケット一覧（完了／却下の視覚的区別・詳細画面リンク）を表示し、トラッカー種別による絞り込みを適用できるようにする

**Independent Test**: 異なるトラッカーと未完了・完了・却下チケットが混在するバージョンでロードマップを開き、配下チケット一覧表示・完了／却下の視覚的区別・トラッカー絞り込み連動再集計・チケット詳細遷移が機能することで検証できる

### Implementation & Tests for User Story 2

- [X] T014 [US2] `frontend/src/main/resources/templates/projects/roadmap.html` の各バージョンカード内に配下チケット一覧テーブル（`#`・トラッカー・題名［`/issues/{id}` リンク］・ステータス・担当者［個人／グループバッジ／`-`］・期日［遅延強調］・進捗率、完了／却下行の `.roadmap-issue-closed` / `.roadmap-issue-rejected` 視覚区別、0 件空メッセージ）を実装する（depends on T012）
- [X] T015 [P] [US2] `backend/src/test/java/org/parfait/prjmgr/backend/controller/RoadmapControllerIntegrationTest.java` を新規作成し、`GET /api/projects/{projectId}/roadmap` の未認証 `401`、非公開プロジェクト非メンバー `403`（SC-003）、不存在プロジェクト `404`、却下除外集計、`includeClosed` 切替、`trackerId` 絞り込み再集計、および実績工数合算・未設定未完了件数を MockMvc 統合テストで検証する

---

## Phase 5: User Story 3 - バージョン別の工数状況と対象外チケットの把握 (Priority: P2)

**Goal**: 各バージョンに予定工数・実績工数合計（超過強調）を表示し、バージョン未設定の未完了チケット件数・折りたたみ一覧（最大 10 件）・プロジェクト未完了チケット一覧リンクを提供する

**Independent Test**: 予定工数・実績工数記録付きチケットおよびバージョン未設定の未完了チケットが存在するプロジェクトでロードマップを開き、工数予実サマリー・工数超過バッジ・未設定チケット折りたたみ一覧が正しく描画され、非公開アクセスが拒否されることで検証できる

### Implementation & Tests for User Story 3

- [X] T016 [US3] `frontend/src/main/resources/templates/projects/roadmap.html` に各バージョンの工数サマリー（予定工数合計・実績工数合計・`overBudget` 時の「工数超過」バッジ）および「バージョン未設定の未完了チケット」カード（件数・`<details>` 折りたたみ一覧［最大 10 件、詳細リンク付］・`/issues?projectId={id}&statusId=open` リンク）を追加する（depends on T014）
- [X] T017 [P] [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/RoadmapControllerTest.java` を新規作成し、未ログインリダイレクト、ロードマップ画面描画（進捗バー・件数・工数超過・完了／却下行・未設定チケット折りたたみ一覧）、および `includeClosed` / `trackerId` パラメータ引き渡しを MockMvc テストで検証する

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: 設計ドキュメント一式を同期更新し、全モジュールのテスト・Checkstyle・Spotless を検証する

- [X] T018 [P] `docs/03_interface.md` に `GET /api/projects/{projectId}/roadmap` の仕様を追記し、`docs/04_display.md`・`docs/11_use_manual.md`・`docs/99_implement.md`・`docs/screens/README.md` を更新のうえ `docs/screens/SCR-18_roadmap.md` を新規作成する
- [X] T019 `backend` および `frontend` の双方で `mvn spotless:apply test checkstyle:check spotless:check` を実行して違反・失敗 0 件を確認し、`specs/023-roadmap-view/quickstart.md` に沿った最終確認を行う

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: T001, T002, T005 は並列実行可能。T003 → T004 は T002 に依存
- **Phase 2 (Foundational)**: Phase 1 完了後に T006 → T007 → T008 → T009 の順で実施（全ユーザーストーリーの前提）
- **Phase 3–5 (US1 → US2 → US3)**: T010 / T011 / T013 / T015 / T017 は並列実行可能。`roadmap.html`（T012 → T014 → T016）は順次統合
- **Phase 6 (Polish)**: T018（ドキュメント同期）と T019（品質ゲート）で完了

### Parallel Example: User Story 1

```text
# US1 実装時に同時実行可能なタスク:
- T010: projects/detail.html に「ロードマップ」ボタン追加
- T011: style.css にロードマップ用スタイル追加
- T013: RoadmapServiceTest.java の単体テスト作成
```

### Implementation Strategy

- **MVP First**: Phase 1 + Phase 2 + Phase 3（US1）完了時点で、プロジェクト詳細からロードマップを開きバージョン別進捗・遅延を確認可能。
- **Incremental Delivery**: US2（配下チケット一覧・トラッカー絞り込み）→ US3（工数予実比較・未設定チケット折りたたみ）→ Polish（ドキュメント同期・全テスト/Checkstyle/Spotless）の順で段階的に仕上げる。
