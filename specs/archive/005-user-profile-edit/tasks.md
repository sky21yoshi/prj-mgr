# Tasks: ユーザー情報編集機能

**Input**: Design documents from `/specs/005-user-profile-edit/`  
**Prerequisites**: [plan.md](plan.md), [spec.md](spec.md), [research.md](research.md), [data-model.md](data-model.md), [contracts/profile-api.md](contracts/profile-api.md)

**Organization**: ユーザーストーリー単位（P1 → P2）で独立実装・独立検証できるようタスクを整理しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（別ファイルで未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）

---

## Phase 1: Setup（共通準備）

**Purpose**: 既存リポジトリとセッションヘルパーの小さな共通拡張を準備する

- [x] T001 `RoleRepository` に `displayOrder` 昇順でロール一覧を取得するメソッドを追加・確認する in `backend/src/main/java/org/parfait/prjmgr/backend/repository/RoleRepository.java`
- [x] T002 [P] `SessionAuthHelper` にセッション内の `UserDto` を更新する `updateCurrentUser` メソッドを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/web/SessionAuthHelper.java`

---

## Phase 2: Foundational（全ストーリーの前提基盤）

**Purpose**: プロフィール取得 API・DTO・クライアントの共通基盤を構築する（全 US の前提）

**⚠️ CRITICAL**: 本フェーズ完了後に各ユーザーストーリーの実装を開始する

- [x] T003 [P] Backend にプロフィール統合レスポンス DTO `UserProfileResponse`（ユーザー情報および参加プロジェクトの保持ロール・追加可能ロール一覧）を作成する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/UserProfileResponse.java`
- [x] T004 [P] Frontend の `ApiDtos` にプロフィール取得・更新・パスワード変更・下位ロール追加用 DTO を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [x] T005 `UserService.getUserProfile` を実装し、本人情報および参加プロジェクトごとの保持ロール・`Role.displayOrder`（[data-model.md](data-model.md)）に基づく追加可能ロール一覧を返却する in `backend/src/main/java/org/parfait/prjmgr/backend/service/UserService.java`
- [x] T006 `UserController` に `GET /api/users/me/profile` エンドポイントを追加する in `backend/src/main/java/org/parfait/prjmgr/backend/controller/UserController.java`
- [x] T007 `BackendApiClient` に `getUserProfile(String token)` メソッドを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: プロフィール取得基盤が完成し、US1〜US3 の実装・検証が可能になる

---

## Phase 3: User Story 1 - ヘッダーからのユーザー情報確認・基本情報編集 (Priority: P1) 🎯 MVP

**Goal**: ヘッダーのユーザー名リンクから自分のユーザー情報変更画面へ遷移し、表示名・メールアドレス・言語設定を更新してヘッダー表示へ即時反映できる

**Independent Test**: ログイン後、ヘッダーのユーザー名リンクから `/profile` に遷移し、表示名・メールアドレス・言語を更新して保存すると、永続化とヘッダー表示更新が行われること

### Implementation for User Story 1

- [x] T008 [P] [US1] Backend に基本情報更新リクエスト DTO `UpdateProfileRequest` を作成する（[data-model.md](data-model.md) の `User.displayName`、`User.email`、`User.language`、`User.admin` の制約に準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/dto/UpdateProfileRequest.java`
- [x] T009 [US1] `UserService.updateProfile` を実装し、`User.username` および `User.active` を更新対象外としつつ、`User.displayName`、`User.email`（自ユーザー除外の一意性検証）、`User.language`（[data-model.md](data-model.md) 参照）を更新する in `backend/src/main/java/org/parfait/prjmgr/backend/service/UserService.java`
- [x] T010 [US1] `UserController` に `PUT /api/users/me` エンドポイントを実装する in `backend/src/main/java/org/parfait/prjmgr/backend/controller/UserController.java`
- [x] T011 [P] [US1] `BackendApiClient` に `updateProfile` メソッドを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
- [x] T012 [US1] `ProfileController` を新規作成し、`GET /profile` および `POST /profile`（更新後の `UserDto` を `SessionAuthHelper.updateCurrentUser` でセッション反映）を実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProfileController.java`
- [x] T013 [P] [US1] 共通ヘッダーのログイン中ユーザー名表示を `/profile` へのリンクへ変更する in `frontend/src/main/resources/templates/fragments/layout.html`
- [x] T014 [P] [US1] ユーザー情報変更画面テンプレートを新規作成し、読み取り専用の `username` と基本情報編集フォームを実装する in `frontend/src/main/resources/templates/profile/edit.html`

### Tests for User Story 1

- [x] T015 [P] [US1] `UserProfileControllerTest` を作成し、`GET /api/users/me/profile` と `PUT /api/users/me` の正常更新・メール重複（409）・自ユーザーメール維持・バリデーションエラー（400）を検証する in `backend/src/test/java/org/parfait/prjmgr/backend/controller/UserProfileControllerTest.java`
- [x] T016 [P] [US1] `ProfileControllerTest` を作成し、ヘッダーリンク表示、`/profile` 表示・更新・セッション反映・未認証リダイレクトを検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/ProfileControllerTest.java`

**Checkpoint**: User Story 1（MVP）が単体で動作・検証可能な状態になる

---

## Phase 4: User Story 2 - ユーザー情報変更画面からのパスワード変更 (Priority: P1)

**Goal**: 同じユーザー情報変更画面から現在のパスワード確認付きで新しいパスワード（8〜128文字）へ変更し、セッションを維持したまま継続利用できる

**Independent Test**: `/profile` で正しい現在パスワードと一致する新パスワード（8文字以上）を入力して保存するとセッション維持のまま完了し、再ログイン時に新パスワードで認証成功すること

### Implementation for User Story 2

- [x] T017 [P] [US2] Backend にパスワード変更リクエスト DTO `ChangePasswordRequest` を作成する（[data-model.md](data-model.md) の `User.passwordHash` の制約に準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/dto/ChangePasswordRequest.java`
- [x] T018 [US2] `UserService.changePassword` を実装し、現在パスワードの照合・確認用パスワード一致検証・`PasswordEncoder` による `User.passwordHash`（[data-model.md](data-model.md) 参照）更新を行う in `backend/src/main/java/org/parfait/prjmgr/backend/service/UserService.java`
- [x] T019 [US2] `UserController` に `PUT /api/users/me/password` エンドポイントを実装する in `backend/src/main/java/org/parfait/prjmgr/backend/controller/UserController.java`
- [x] T020 [P] [US2] `BackendApiClient` に `changePassword` メソッドを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
- [x] T021 [US2] `ProfileController` に `POST /profile/password`（セッションを維持したまま完了またはエラーメッセージをフラッシュ設定してリダイレクト）を実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProfileController.java`
- [x] T022 [US2] `templates/profile/edit.html` にパスワード変更セクション（現在パスワード・新しいパスワード・確認用パスワード）を追加する in `frontend/src/main/resources/templates/profile/edit.html`

### Tests for User Story 2

- [x] T023 [P] [US2] `UserProfileControllerTest` にパスワード変更テスト（正常変更および新パスワードでの認証成功、現在パスワード不一致、確認不一致、8文字未満エラー）を追加する in `backend/src/test/java/org/parfait/prjmgr/backend/controller/UserProfileControllerTest.java`
- [x] T024 [P] [US2] `ProfileControllerTest` にパスワード変更フォーム送信・セッション維持・エラー表示のテストを追加する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/ProfileControllerTest.java`

**Checkpoint**: User Story 1 と User Story 2 の双方が独立して動作・検証可能になる

---

## Phase 5: User Story 3 - 権限昇格の防止と下位権限の追加制御 (Priority: P2)

**Goal**: システム権限の上位昇格（一般ユーザー→管理者）を禁止し管理者自身の降格のみを許可しつつ、参加プロジェクトにおいて同等以下の下位ロール追加（既存ロール削除不可）を制御できる

**Independent Test**: 一般ユーザーによる管理者昇格や上位ロール追加が拒否（403）され、管理者の自己降格と参加プロジェクトにおける同等以下の下位ロール追加のみが成功すること

### Implementation for User Story 3

- [x] T025 [P] [US3] Backend に参加プロジェクト下位ロール追加リクエスト DTO `AddProjectRoleRequest` を作成する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/AddProjectRoleRequest.java`
- [x] T026 [US3] `UserService.updateProfile` に `User.admin`（[data-model.md](data-model.md) 参照）の昇格禁止・降格のみ許可チェックを組み込み、`UserService.addProjectRole` で `Role.displayOrder`（[data-model.md](data-model.md) 参照）に基づく下位ロール追加（既存ロール維持・上位ロール拒否・未参加プロジェクト拒否）を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/UserService.java`
- [x] T027 [US3] `UserController` に `POST /api/users/me/projects/{projectId}/roles` エンドポイントを実装する in `backend/src/main/java/org/parfait/prjmgr/backend/controller/UserController.java`
- [x] T028 [P] [US3] `BackendApiClient` に `addMyProjectRole` メソッドを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
- [x] T029 [US3] `ProfileController` に `POST /profile/projects/{projectId}/roles` を実装し、`POST /profile` でシステム権限降格時もセッション上の `UserDto.admin` が即時更新されることを確認・連携する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProfileController.java`
- [x] T030 [US3] `templates/profile/edit.html` にシステム権限表示（管理者のみ一般ユーザーへの降格チェック/選択可）および参加プロジェクトの保持ロール一覧・下位ロール追加フォームを追加する in `frontend/src/main/resources/templates/profile/edit.html`

### Tests for User Story 3

- [x] T031 [P] [US3] `UserProfileControllerTest` に権限昇格拒否（`admin: false -> true` で 403）、管理者自己降格（`true -> false` で 200）、下位ロール追加成功・上位ロール追加拒否（403）・既存ロール維持・未参加プロジェクト拒否の統合テストを追加する in `backend/src/test/java/org/parfait/prjmgr/backend/controller/UserProfileControllerTest.java`
- [x] T032 [P] [US3] `ProfileControllerTest` にシステム権限降格時のヘッダーメニュー更新および参加プロジェクト下位ロール追加操作のテストを追加する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/ProfileControllerTest.java`

**Checkpoint**: すべてのユーザーストーリーが独立して機能し検証可能になる

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: `AGENTS.md` および `constitution.md` に従い、関連ドキュメント更新とテスト・Lint 全パスを確認する

- [x] T033 [P] 機能追加に合わせてドキュメントを同期更新する（`docs/01_overview.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/05_uml.md`, `docs/11_use_manual.md`, `docs/99_implement.md`）
- [x] T034 `backend` および `frontend` の全テスト・Checkstyle・Spotless を実行し失敗・違反 0 件を確認する in `backend/pom.xml` / `frontend/pom.xml`
- [x] T035 [quickstart.md](quickstart.md) に沿った総合検証を実施する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: 依存なし — すぐ開始可能
- **Foundational (Phase 2)**: Phase 1 に依存 — **US1〜US3 のブロッカー**
- **User Stories (Phase 3〜5)**: Phase 2 完了後に開始可能
  - **US1 (P1)**: 最優先 MVP
  - **US2 (P1)**: US1 と同じ `/profile` 画面・`ProfileController` を拡張するため、US1 のコントローラ/テンプレート作成後に実装するとコンフリクトがない
  - **US3 (P2)**: US1 の `updateProfile` / `edit.html` を拡張するため、US1 完了後に実装する
- **Polish (Phase 6)**: すべての User Story 完了後に実行

### Parallel Opportunities

- Phase 1 の `T001` と `T002` は並列実行可能
- Phase 2 の `T003`（Backend DTO）と `T004`（Frontend DTO）は並列実行可能
- US1 内の `T008`, `T011`, `T013`, `T014` は担当ファイルが異なるため並列実行可能
- 各ストーリーの Backend テスト（`UserProfileControllerTest`）と Frontend テスト（`ProfileControllerTest`）は並列作成可能

---

## Parallel Example: User Story 1

```text
# 並列実施可能なタスク例（US1）:
T008: backend/.../dto/UpdateProfileRequest.java
T013: frontend/.../templates/fragments/layout.html
T014: frontend/.../templates/profile/edit.html
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）+ Phase 2（Foundational）を完了する
2. Phase 3（User Story 1）を実装し、`T015` / `T016` で独立テストする
3. ヘッダーからの遷移〜基本情報更新〜ヘッダー表示反映の MVP を検証する

### Incremental Delivery

1. Setup + Foundational → 基盤完成
2. US1（基本情報編集・ヘッダーリンク）→ テスト・検証（MVP）
3. US2（パスワード変更）→ テスト・検証
4. US3（権限昇格防止・降格・下位ロール追加）→ テスト・検証
5. Polish（ドキュメント同期・`mvn test` / `checkstyle` / `spotless` 確認）
