# Tasks: グループ管理画面（Frontend）

**Input**: Design documents from `/specs/024-group-management-ui/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: 本プロジェクト憲法（Constitution 原則 III）に基づき、`backend` および `frontend` の MockMvc 統合／単体テストを含める。

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Web app**: `backend/src/`, `frontend/src/`, `docs/` at repository root

---

## Phase 1: Setup（リポジトリメソッド・DTO 定義）

**Purpose**: グループ管理 API・画面で使用するリポジトリ操作およびバックエンド／フロントエンド DTO を整備する

- [X] T001 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/UserGroupRepository.java` に `findAllByOrderByNameAscIdAsc()` および `findByName(String name)` を追加する
- [X] T002 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/UserGroupMemberRepository.java` に `deleteByIdGroupId(Long groupId)` を追加する
- [X] T003 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueRepository.java` に `clearAssigneeGroupByGroupId(Long groupId)`（`@Modifying @Query` による担当グループ一括 `null` 化）を追加する
- [X] T004 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/GroupMemberResponse.java` を新規作成し、`specs/024-group-management-ui/data-model.md` の `GroupMemberResponse.userId`、`GroupMemberResponse.username`、`GroupMemberResponse.displayName`、`GroupMemberResponse.active` を定義する
- [X] T005 `backend/src/main/java/org/parfait/prjmgr/backend/dto/UserGroupResponse.java` を新規作成し、`specs/024-group-management-ui/data-model.md` の `UserGroupResponse.id`、`UserGroupResponse.name`、`UserGroupResponse.description`、`UserGroupResponse.createdAt`、`UserGroupResponse.updatedAt`、`UserGroupResponse.members` を定義する（depends on T004）
- [X] T006 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に `GroupMemberDto`、`GroupRequest` を追加し、`UserGroupDto` へ `members` フィールド（既存 3 引数後方互換コンストラクタ維持）を追加して `specs/024-group-management-ui/data-model.md` と一致させる

---

## Phase 2: Foundational（グループ管理 REST API・フロントエンド API クライアント基盤）

**Purpose**: すべてのユーザーストーリーの土台となる `/api/groups/**` サービス・コントローラおよび `BackendApiClient` グループ操作メソッドを構築する

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T007 `backend/src/main/java/org/parfait/prjmgr/backend/service/UserService.java` を更新し、名称昇順＆メンバー一覧同梱の `findAllGroupsWithMembers()`（2 クエリ一括組立・N+1 回避）、`createGroup` の `UserGroupResponse` 返却、管理者専用の `updateGroup(groupId, name, description, operatorUserId)`（`specs/024-group-management-ui/data-model.md` の `GroupUpdateRequest.name` / `GroupUpdateRequest.description` 制約：トリム・自身を除く一意検証）、`deleteGroup(groupId, operatorUserId)`（`clearAssigneeGroupByGroupId` → `deleteByIdGroupId` → グループ削除）、`addGroupMember` の無効ユーザー（`!active`）拒否、および `removeGroupMember(groupId, userId, operatorUserId)` を実装する（depends on T001, T002, T003, T005）
- [X] T008 `backend/src/main/java/org/parfait/prjmgr/backend/controller/UserController.java` を更新し、`GET /api/groups`（メンバー同梱 `UserGroupResponse` 返却）、`POST /api/groups`、`PUT /api/groups/{groupId}`、`DELETE /api/groups/{groupId}`、`POST /api/groups/{groupId}/members/{userId}`、`DELETE /api/groups/{groupId}/members/{userId}` を `specs/024-group-management-ui/contracts/group-api.md` に準拠して実装する（depends on T007）
- [X] T009 `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に `createGroup(token, request)`、`updateGroup(token, groupId, request)`、`deleteGroup(token, groupId)`、`addGroupMember(token, groupId, userId)`、`removeGroupMember(token, groupId, userId)` を追加する（depends on T006, T008）

**Checkpoint**: Foundation ready - user story UI and tests can now proceed

---

## Phase 3: User Story 1 - グループ一覧の確認と新規作成 (Priority: P1) 🎯 MVP

**Goal**: システム管理者専用のヘッダー「グループ管理」リンクと `/admin/groups` 画面を提供し、グループ一覧（メンバー数・所属メンバー一覧）の確認と新規グループ作成を行えるようにする

**Independent Test**: 管理者で `/admin/groups` を開き、既存グループ一覧と新規作成（名称重複エラー含む）が機能し、非管理者ではヘッダー非表示＆直接アクセス拒否となることで検証できる

### Implementation for User Story 1

- [X] T010 [P] [US1] `frontend/src/main/resources/templates/fragments/layout.html` の管理者ナビゲーション領域に「グループ管理」（`/admin/groups`）リンクを追加する
- [X] T011 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AdminGroupController.java` を新規作成し、`GET /admin/groups`（管理者権限チェック・グループ一覧と全ユーザー取得・グループ別の「有効かつ未所属ユーザー」候補マップ算出）および `POST /admin/groups`（新規作成・入力検証・PRG）を `specs/024-group-management-ui/contracts/group-ui.md` に準拠して実装する（depends on T009）
- [X] T012 [US1] `frontend/src/main/resources/templates/admin/groups.html` を新規作成し、新規グループ作成フォーム（`name` 必須・128 文字、`description` 任意）および登録済みグループ一覧カード（グループ名・説明・メンバー数バッジ・0 件空状態）を実装する（depends on T011）

---

## Phase 4: User Story 2 - グループメンバーの追加と削除 (Priority: P1)

**Goal**: 各グループカード上で所属メンバー一覧の確認、有効かつ未所属ユーザーのメンバー追加、および所属メンバーの除外を行えるようにする

**Independent Test**: グループ管理画面で有効かつ未所属ユーザーのみが追加候補に表示され、メンバー追加・除外が即時反映されることで検証できる

### Implementation & Tests for User Story 2

- [X] T013 [US2] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AdminGroupController.java` に `POST /admin/groups/{id}/members`（メンバー追加）および `POST /admin/groups/{id}/members/{userId}/delete`（メンバー除外）を追加する（depends on T011）
- [X] T014 [US2] `frontend/src/main/resources/templates/admin/groups.html` の各グループカード内に所属メンバー一覧（表示名・`@username`・「除外」ボタン・0 人空状態）およびメンバー追加フォーム（有効かつ未所属ユーザーのみのドロップダウン・候補 0 人時メッセージ）を実装する（depends on T012, T013）
- [X] T015 [P] [US2] `backend/src/test/java/org/parfait/prjmgr/backend/controller/GroupManagementIntegrationTest.java` を新規作成し、`/api/groups/**` の未認証 `401`、非管理者 `403`（SC-003）、グループ作成・重複 `409`・更新（自身名称維持可／他重複 `409`）・メンバー追加（無効ユーザー `400`・重複 `409`）・メンバー削除・グループ削除時のチケット担当グループ自動解除（`assigneeGroup == null`）を MockMvc 統合テストで検証する

---

## Phase 5: User Story 3 - グループ情報の編集と削除 (Priority: P2)

**Goal**: 各グループカードからグループ名・説明の編集および確認ダイアログ付き削除を行えるようにする

**Independent Test**: グループ管理画面からグループ名・説明を更新して反映されること、および削除ボタンでグループが削除されることで検証できる

### Implementation & Tests for User Story 3

- [X] T016 [US3] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AdminGroupController.java` に `POST /admin/groups/{id}/update`（グループ名・説明更新）および `POST /admin/groups/{id}/delete`（グループ削除）を追加する（depends on T013）
- [X] T017 [US3] `frontend/src/main/resources/templates/admin/groups.html` の各グループカードに編集折りたたみフォーム（`<details>`「グループ情報を編集」：グループ名・説明・「更新」ボタン）および確認ダイアログ付き「削除」ボタンを追加する（depends on T014, T016）
- [X] T018 [P] [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/AdminGroupControllerTest.java` を新規作成し、未認証 `/login` リダイレクト、非管理者 `/` リダイレクト（エラーメッセージ付き）、管理者での一覧表示・有効未所属ユーザー候補フィルタ・新規作成・編集・削除・メンバー追加／除外を MockMvc テストで検証する

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: 設計ドキュメント一式を同期更新し、全モジュールのテスト・Checkstyle・Spotless を検証する

- [X] T019 [P] `docs/03_interface.md` に `/api/groups/**`（メンバー同梱・更新・削除・メンバー削除）の仕様を追記・更新し、`docs/04_display.md`・`docs/11_use_manual.md`・`docs/99_implement.md`・`docs/screens/README.md` を更新のうえ `docs/screens/SCR-22_admin_groups.md` を新規作成する
- [X] T020 `backend` および `frontend` の双方で `mvn spotless:apply test checkstyle:check spotless:check` を実行して違反・失敗 0 件を確認し、`specs/024-group-management-ui/quickstart.md` に沿った最終確認を行う

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: T001, T002, T003, T004, T006 は並列実行可能。T005 は T004 に依存
- **Phase 2 (Foundational)**: Phase 1 完了後に T007 → T008 → T009 の順で実施
- **Phase 3–5 (US1 → US2 → US3)**: T010 / T015 / T018 は並列実行可能。`AdminGroupController.java`（T011 → T013 → T016）および `admin/groups.html`（T012 → T014 → T017）は順次統合
- **Phase 6 (Polish)**: T019（ドキュメント同期）と T020（品質ゲート）で完了

### Parallel Example: Setup Phase

```text
# Phase 1 で同時実行可能なタスク:
- T001: UserGroupRepository.java 拡張
- T002: UserGroupMemberRepository.java 拡張
- T003: IssueRepository.java に clearAssigneeGroupByGroupId 追加
- T004: GroupMemberResponse.java 新規作成
- T006: ApiDtos.java に GroupMemberDto / GroupRequest / UserGroupDto.members 追加
```

### Implementation Strategy

- **MVP First**: Phase 1 + Phase 2 + Phase 3（US1）完了時点で、管理者が `/admin/groups` からグループ一覧確認・新規作成が可能。
- **Incremental Delivery**: US2（メンバー追加・除外）→ US3（グループ編集・削除）→ Polish（ドキュメント同期・全テスト/Checkstyle/Spotless）の順で段階的に仕上げる。
