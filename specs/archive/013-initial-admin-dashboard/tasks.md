# Tasks: ダッシュボード画面の改善（初回管理者自動設定とユーザー登録ボタン表示制御）

**Input**: Design documents from `/specs/013-initial-admin-dashboard/`

**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/bootstrap-health-api.md`, `quickstart.md`

**Tests**: Constitution Principle III に従い、`backend` および `frontend` の単体・統合テスト（MockMvc / H2）を追加・更新する。

**Organization**: ユーザーストーリー（US1: P1, US2: P1）ごとにフェーズ分割し、各ストーリーを独立して検証できる構成とする。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイルかつ未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`）
- すべてのタスクに対象ファイルの正確なリポジトリ相対パスを記載

---

## Phase 1: Foundational（初期セットアップ状態取得の API・クライアント基盤）

**Purpose**: 未ログイン画面から登録済みユーザー有無を安全かつ Constitution Principle I 準拠で取得するための API およびフロントエンドクライアント基盤を整備する。

**⚠️ CRITICAL**: Phase 2 以降のユーザーストーリー実装は本フェーズ完了後に開始する。

- [X] T001 [P] `data-model.md` の `GET /api/health.hasUsers`（有効・無効問わず全件基準）に従い、`HealthController.checkHealth` へ `UserRepository` を注入して `hasUsers`（`userRepository.count() > 0`）をレスポンスへ追加する in `backend/src/main/java/org/parfait/prjmgr/backend/controller/HealthController.java`
- [X] T002 [P] `data-model.md` の `HealthStatusDto.status` および `HealthStatusDto.hasUsers` に従い、`HealthStatusDto(String status, boolean hasUsers)` レコードを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [X] T003 `contracts/bootstrap-health-api.md` に従い、`GET /api/health` から稼働状態と `hasUsers` を取得する `getHealthStatus()`（通信失敗・欠損時は安全側フェイルセーフ `new HealthStatusDto("DOWN", true)` を返却）を追加し、既存 `checkHealth()` の互換性を維持する in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: Backend の `GET /api/health` が `hasUsers` を返却し、Frontend から安全に取得できる状態になる。

---

## Phase 2: User Story 1 - 初回登録ユーザーのシステム管理者自動設定 (Priority: P1) 🎯 MVP

**Goal**: ユーザー登録数が 0 件の初期環境で最初に登録確定した 1 名のみを自動的にシステム管理者として作成し、初回登録画面・完了メッセージでその旨を分かりやすく案内する。

**Independent Test**: ユーザー 0 件の状態から新規登録を実行したとき 1 人目がシステム管理者（`admin=true`）・管理者登録完了メッセージとなり、2 人目（および無効化済みユーザーのみ存在する場合や同時競合時）は一般ユーザー（`admin=false`）として登録されることで独立検証できる。

### Implementation for User Story 1

- [X] T004 [US1] `AuthService.register` に排他ロック（`registrationLock`）および `TransactionTemplate` を導入し、トランザクション内で `userRepository.count() == 0` を判定して最初の 1 名のみ `user.setAdmin(true)`（2 人目以降・無効化ユーザー存在時は `false`）で確定するよう実装する in `backend/src/main/java/org/parfait/prjmgr/backend/service/AuthService.java`
- [X] T005 [US1] `AuthController` の `/register`（GET および POST 失敗時）で `hasUsers` をモデルへ設定し、POST 成功時は `auth.user().admin()` に応じて「システム管理者としてユーザー登録が完了しました。」／「ユーザー登録が完了しました。」へフラッシュメッセージを分岐する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AuthController.java`
- [X] T006 [US1] `auth/register.html` に `hasUsers != null && !hasUsers` のときのみ「最初の登録ユーザーはシステム管理者として登録されます。」の案内表示を追加する in `frontend/src/main/resources/templates/auth/register.html`

### Tests for User Story 1

- [X] T007 [P] [US1] `InitialAdminBootstrapTest` を新規作成し、0 件時の `GET /api/health` の `hasUsers=false`、1 人目の `admin=true` 登録、1 件以上時の `hasUsers=true`、2 人目の `admin=false` 登録、無効化済みユーザーのみ存在時の `hasUsers=true`・非管理者登録、および同時登録競合時に管理者 1 名のみ確定することを検証する in `backend/src/test/java/org/parfait/prjmgr/backend/InitialAdminBootstrapTest.java`

**Checkpoint**: User Story 1（MVP）が単独で動作し、初回管理者自動設定と同時競合耐性が Backend テストで検証済みとなる。

---

## Phase 3: User Story 2 - ユーザー登録済み時のダッシュボード表示改善 (Priority: P1)

**Goal**: 登録済みユーザーが 1 人以上存在する状態で未ログイン利用者がアクセスした際、ダッシュボード本文・共通ヘッダー・ログイン画面の登録ボタン／リンクをすべて非表示にして案内文言を整合させ、直接アクセスによる登録機能およびログイン済みダッシュボード表示は維持する。

**Independent Test**: `hasUsers=false`・`hasUsers=true`・バックエンド `DOWN` の各状態でダッシュボード・ログイン画面・新規登録画面を表示したとき、仕様どおりに登録導線が表示／非表示切替され、既存テストに回帰がないことで独立検証できる。

### Implementation for User Story 2

- [X] T008 [US2] `HomeController.index` を `apiClient.getHealthStatus()` 利用へ更新し、`backendStatus` と `hasUsers` をモデルへ設定する（ログイン済み表示は維持） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/HomeController.java`
- [X] T009 [US2] `AuthController` の `/login`（GET および POST 失敗時）で `apiClient.getHealthStatus().hasUsers()` をモデル属性 `hasUsers` へ設定する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AuthController.java`
- [X] T010 [P] [US2] `index.html` の未ログイン表示を更新し、`hasUsers == false` のときのみ「新規ユーザー登録」ボタンと「ログインまたは新規登録を行ってください。」を表示、`hasUsers == true` のときは「ログインを行ってください。」と「ログイン」ボタンのみ表示する in `frontend/src/main/resources/templates/index.html`
- [X] T011 [P] [US2] `fragments/layout.html` の未ログイン時共通ヘッダー「新規登録」ボタンを `th:if="${!Boolean.TRUE.equals(hasUsers)}"` で表示制御する in `frontend/src/main/resources/templates/fragments/layout.html`
- [X] T012 [P] [US2] `auth/login.html` の「アカウントをお持ちでない方はこちら」リンクを `th:if="${!Boolean.TRUE.equals(hasUsers)}"` で表示制御する in `frontend/src/main/resources/templates/auth/login.html`

### Tests for User Story 2

- [X] T013 [P] [US2] 既存 Frontend コントローラテストの `checkHealth` モックを `getHealthStatus()` へ追従更新し回帰がないことを確認する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/HomeControllerTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueListHierarchyControllerTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/ProfileControllerTest.java`
- [X] T014 [P] [US2] `InitialAdminDashboardControllerTest` を新規作成し、`hasUsers=false` 時の 3 箇所登録導線表示・登録画面初回管理者案内、`hasUsers=true` 時の 3 箇所非表示・文言整合・`/register` 直接アクセス維持、管理者／一般ユーザー登録完了メッセージ分岐、およびバックエンド `DOWN` 時の安全側非表示を検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/InitialAdminDashboardControllerTest.java`

**Checkpoint**: User Story 1・2 の全受け入れ条件および既存テストとの完全互換が確認できる。

---

## Phase 4: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質ゲート）

**Purpose**: プロジェクト規約（`AGENTS.md` / Constitution Principle I〜III）に基づき関連ドキュメントを同期し、全モジュールの自動テスト・Checkstyle・Spotless ゲートを検証する。

- [X] T015 [P] `GET /api/health` の `hasUsers` フィールドおよび `POST /api/auth/register` の初回ユーザー管理者自動付与仕様を追記する in `docs/03_interface.md`
- [X] T016 [P] ダッシュボード・共通ヘッダー・ログイン画面の登録導線表示制御および新規登録画面の初回管理者案内・完了メッセージを追記する in `docs/04_display.md`
- [X] T017 [P] 初回ユーザー登録（システム管理者自動設定）と 1 人以上登録後の画面表示・直接登録について追記する in `docs/11_use_manual.md`
- [X] T018 [P] ダッシュボード画面改善（`013-initial-admin-dashboard`）の実装完了内容を追記する in `docs/99_implement.md`
- [X] T019 `backend` および `frontend` の両モジュールで `mvn spotless:apply test checkstyle:check spotless:check` を実行し、全テスト（既存 Backend テストへの初期ユーザー影響確認を含む）PASS・Checkstyle 0 違反・Spotless clean および `specs/013-initial-admin-dashboard/quickstart.md` の検証基準を確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1: Foundational (`T001`–`T003`)**: 即時開始可能。`T001` と `T002` は並列実行可能、`T003` は `T002` 完了後に実行。
- **Phase 2: User Story 1 (`T004`–`T007`)**: Phase 1 完了後に開始。`T004`→`T007`（Backend）と `T005`→`T006`（Frontend）は並列実行可能。
- **Phase 3: User Story 2 (`T008`–`T014`)**: Phase 1 完了後（`T009` は `T005` と同一ファイルのため `T005` 完了後）に開始。`T010`, `T011`, `T012` は並列実行可能、`T013`・`T014` は並列実行可能。
- **Phase 4: Polish (`T015`–`T019`)**: Phase 2・3 完了後に開始。`T015`〜`T018` は並列実行可能、`T019` は最終ゲート。

### Parallel Opportunities

- **Phase 1**: `T001`（Backend `HealthController`）と `T002`（Frontend `ApiDtos`）
- **Phase 2**: Backend（`T004`, `T007`）と Frontend（`T005`, `T006`）
- **Phase 3**: テンプレート 3 ファイル（`T010`, `T011`, `T012`）およびテスト 2 系統（`T013`, `T014`）
- **Phase 4**: ドキュメント 4 ファイル（`T015`〜`T018`）

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（`T001`–`T003`）を完了して `hasUsers` 取得基盤を整備する。
2. Phase 2（`T004`–`T007`）を完了して初回管理者自動設定と初回登録案内を検証する。

### Incremental Delivery

1. MVP 完了後、Phase 3（`T008`–`T014`）でダッシュボード・共通ヘッダー・ログイン画面の表示制御とテストを完了する。
2. Phase 4（`T015`–`T019`）でドキュメント同期と両モジュールの品質ゲート（テスト・Checkstyle・Spotless）を確認する。
