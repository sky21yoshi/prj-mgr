# Tasks: マイページの充実（担当・ウォッチ・期限間近チケット）

**Input**: Design documents from `/specs/022-mypage-dashboard/`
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

## Phase 1: Setup（リポジトリメソッド・DTO 定義）

**Purpose**: マイページ集約 API で利用するリポジトリ検索メソッドおよびバックエンド／フロントエンド DTO を整備する

- [X] T001 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueWatcherRepository.java` に `findByIdUserId(Long userId)` を追加する
- [X] T002 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/UserGroupMemberRepository.java` に `findByIdUserId(Long userId)` を追加する
- [X] T003 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/MyPageIssueItem.java` を新規作成し、`specs/022-mypage-dashboard/data-model.md` の `MyPageIssueItem.id`、`MyPageIssueItem.projectId`、`MyPageIssueItem.projectName`、`MyPageIssueItem.trackerName`、`MyPageIssueItem.statusName`、`MyPageIssueItem.priorityName`、`MyPageIssueItem.subject`、`MyPageIssueItem.assigneeName`、`MyPageIssueItem.assigneeGroupName`、`MyPageIssueItem.dueDate`、`MyPageIssueItem.doneRatio`、`MyPageIssueItem.updatedAt`、`MyPageIssueItem.dueStatus`、`MyPageIssueItem.daysRemaining` を定義する
- [X] T004 `backend/src/main/java/org/parfait/prjmgr/backend/dto/MyPageResponse.java` を新規作成し、`specs/022-mypage-dashboard/data-model.md` の `MyPageResponse.today`、`MyPageResponse.dueSoonDays`、`MyPageResponse.sectionLimit`、`MyPageResponse.assignedTotalCount`、`MyPageResponse.overdueTotalCount`、`MyPageResponse.dueSoonTotalCount`、`MyPageResponse.watchedTotalCount`、`MyPageResponse.assignedIssues`、`MyPageResponse.dueIssues`、`MyPageResponse.watchedIssues` を定義する（depends on T003）
- [X] T005 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に `MyPageIssueItemDto` および `MyPageResponseDto` を追加し、`specs/022-mypage-dashboard/data-model.md` の各フィールド定義と一致させる

---

## Phase 2: Foundational（マイページ集約 API・フロントエンドクライアント基盤）

**Purpose**: すべてのユーザーストーリーの土台となる `GET /api/mypage` サービス・コントローラおよびフロントエンド API クライアントを構築する

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T006 `backend/src/main/java/org/parfait/prjmgr/backend/service/MyPageService.java` を新規作成し、`AuthorizationService` による閲覧権限フィルタ（非公開プロジェクト除外）と未クローズ限定、個人担当＋所属グループ担当の抽出・期日昇順ソート（最大 10 件）、ウォッチ中チケット抽出・更新日時降順ソート（最大 10 件）、関与チケット重複排除による期限超過・期限間近（JST 当日〜7 日以内）抽出・ソート（最大 10 件）、および JST `Clock` 注入による `MyPageResponse.today`・`MyPageIssueItem.dueStatus`・`MyPageIssueItem.daysRemaining`・各総件数算出を `specs/022-mypage-dashboard/data-model.md` に準拠して実装する（depends on T001, T002, T004）
- [X] T007 `backend/src/main/java/org/parfait/prjmgr/backend/controller/MyPageController.java` を新規作成し、`GET /api/mypage` エンドポイント（Bearer JWT 認証必須）を `specs/022-mypage-dashboard/contracts/mypage-api.md` に準拠して実装する（depends on T006）
- [X] T008 `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に `getMyPage(String token)` メソッドを追加する（depends on T005, T007）
- [X] T009 `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/HomeController.java` を更新し、ログイン中であれば `apiClient.getMyPage(token)` を呼び出して `myPage` モデル属性を設定する（既存の `projects` / `recentIssues`・未ログイン表示・401 セッションクリア動作を維持）（depends on T008）

**Checkpoint**: Foundation ready - UI rendering and story verification can now begin

---

## Phase 3: User Story 1 - 自分が担当する未クローズチケットの確認 (Priority: P1) 🎯 MVP

**Goal**: マイページに「担当チケット」カード（個人＋所属グループ、グループ名バッジ、遅延強調、総件数、詳細リンク、「すべて見る」導線）を表示する

**Independent Test**: 個人担当・所属グループ担当・完了済みチケットが混在するユーザーで `/` を開き、未クローズの担当チケットのみが期日順・最大 10 件で表示され、グループバッジ・遅延強調・「すべて見る」リンクが機能することで検証できる

### Implementation & Tests for User Story 1

- [X] T010 [P] [US1] `frontend/src/main/resources/static/css/style.css` にマイページ用サマリーグリッド（`.mypage-summary-grid`, `.summary-card`, `.summary-card-danger`, `.summary-card-warning`）、緊急度バッジ（`.badge-overdue`, `.badge-due-today`, `.badge-due-soon`）、および遅延日付強調（`.due-overdue`）のスタイルを追加する
- [X] T011 [US1] `frontend/src/main/resources/templates/index.html` のログイン時領域に「担当チケット」カード（総件数バッジ、「すべて見る」リンク `/issues?assignee=user:{id}&statusId=open`、起票ボタン、グループ名バッジ、遅延強調、0 件空状態）を追加する（depends on T009, T010）
- [X] T012 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/service/MyPageServiceTest.java` を新規作成し、個人担当＋所属グループ担当の抽出・期日昇順ソート（null 末尾）・10 件上限・完了除外・JST 基準日判定（昨日＝超過／当日＝本日期日／7 日後＝期限間近／8 日後＝対象外）・担当×ウォッチ重複排除・100 件データでの処理時間（SC-004）を単体テストで検証する

---

## Phase 4: User Story 2 - 期限超過・期限間近チケットの早期検知 (Priority: P1)

**Goal**: マイページに「期限間近・期限超過チケット」カード（重複排除済み、緊急度ラベル「期限超過」「本日期日」「あと N 日」、期日昇順、総件数、0 件空状態）を表示する

**Independent Test**: 期限超過・本日期日・3 日後・14 日後・完了済み・担当×ウォッチ重複チケットが混在する状態で `/` を開き、期限超過〜7 日以内の未クローズチケットのみが重複なく緊急度ラベル付きで表示されることで検証できる

### Implementation & Tests for User Story 2

- [X] T013 [US2] `frontend/src/main/resources/templates/index.html` に「期限間近・期限超過チケット」カード（総件数バッジ、「期限超過」「本日期日」「あと N 日」緊急度バッジ、期日昇順一覧、0 件空状態）を追加する（depends on T011）
- [X] T014 [P] [US2] `backend/src/test/java/org/parfait/prjmgr/backend/controller/MyPageControllerIntegrationTest.java` を新規作成し、`GET /api/mypage` の未認証 `401`、個人担当・所属グループ担当・ウォッチャー・期限超過／期限間近の重複排除集計、およびメンバー除外後の非公開プロジェクトチケット完全除外（SC-003）を MockMvc 統合テストで検証する

---

## Phase 5: User Story 3 - ウォッチ中チケットの確認とマイページサマリー (Priority: P2)

**Goal**: マイページ上部に 4 指標のサマリーカードを表示し、「ウォッチ中のチケット」カードを追加しつつ、既存のプロジェクト一覧・最近のチケット・未ログイン表示との後方互換を検証する

**Independent Test**: ログイン時に上部 4 サマリーカードと「ウォッチ中のチケット」カード、既存の「プロジェクト一覧」「最近のチケット」がすべて正常表示され、未ログイン時および 401 セッション切れ時のフォールバックが維持されることで検証できる

### Implementation & Tests for User Story 3

- [X] T015 [US3] `frontend/src/main/resources/templates/index.html` に上部 4 サマリーカード（担当チケット・期限超過・期限間近［7 日以内］・ウォッチ中）および「ウォッチ中のチケット」カード（総件数バッジ・更新日時降順・最大 10 件・遅延強調・0 件空状態）を追加し、既存の「プロジェクト一覧」「最近のチケット」カードを維持する（depends on T013）
- [X] T016 [P] [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/HomeControllerTest.java` を更新し、未ログイン時後方互換、ログイン時マイページ（サマリー・担当・期限間近・ウォッチ中・グループバッジ・緊急度ラベル表示）、および `401` セッション切れフォールバックを MockMvc テストで検証する

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: 設計ドキュメント一式を同期更新し、全モジュールのテスト・Checkstyle・Spotless を検証する

- [X] T017 [P] `docs/03_interface.md` に `GET /api/mypage` の仕様を追記し、`docs/04_display.md`・`docs/11_use_manual.md`・`docs/99_implement.md`・`docs/screens/SCR-01_dashboard.md` にマイページ充実（サマリー・担当・期限間近・ウォッチ中）を反映する
- [X] T018 `backend` および `frontend` の双方で `mvn spotless:apply test checkstyle:check spotless:check` を実行して違反・失敗 0 件を確認し、`specs/022-mypage-dashboard/quickstart.md` に沿った最終確認を行う

---

## Dependencies & Execution Order

- **Phase 1 (Setup)**: T001, T002, T003, T005 は並列実行可能
- **Phase 2 (Foundational)**: Phase 1 完了後に T006 → T007 → T008 → T009 の順で実施
- **Phase 3–5 (US1 → US2 → US3)**: T010 / T012 / T014 / T016 は並列実行可能。`index.html`（T011 → T013 → T015）は順次統合
- **Phase 6 (Polish)**: T017（ドキュメント同期）と T018（品質ゲート）で完了
