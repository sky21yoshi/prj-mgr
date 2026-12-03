---

description: "管理者による他ユーザーのパスワード初期化機能タスクリスト"
---

# Tasks: 管理者による他ユーザーのパスワード初期化

**Input**: Design documents from `/specs/003-admin-password-reset/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/admin-password-reset-contract.md, quickstart.md

**Tests**: プロジェクト憲法（原則 III）に基づき、バックエンドおよびフロントエンドの統合テスト・品質ゲート（JUnit / Checkstyle / Spotless）を含みます。

**Organization**: ユーザーストーリー単位（US1: 管理者による他ユーザーパスワード初期化と 1 回限り表示、US2: 非管理者・本人・非アクティブ等のアクセス制御）で独立して実装・テストできるよう構成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（対象ファイルが異なり、未完了タスクへの依存がない）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`）
- 各タスクに対象ファイルの正確なリポジトリ相対パスを記載

## Phase 1: Setup（事前確認）

**Purpose**: 既存ビルド・テストベースラインの確認

- [X] T001 既存のバックエンド・フロントエンドビルドおよびテストベースラインを確認する（`backend/pom.xml`, `frontend/pom.xml`）

---

## Phase 2: Foundational（共通基盤・DTO・ログ保護）

**Purpose**: 両ストーリーの前提となる DTO 定義および一時パスワードの HTTP ログマスク保護を整備する

**⚠️ CRITICAL**: ユーザーストーリーの実装・テストより先に完了させること

- [X] T002 [P] 一時パスワード返却用の `PasswordResetResponse` DTO（`userId`, `username`, `temporaryPassword`）を作成する（`backend/src/main/java/org/parfait/prjmgr/backend/dto/PasswordResetResponse.java`）
- [X] T003 [P] フロントエンド通信用の `ApiDtos.PasswordResetResponseDto` レコードを追加する（`frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`）
- [X] T004 [P] `HttpLoggingFilter` で `/api/users/*/reset-password` のペイロードを `<masked>` としてマスクする（`backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java`）
- [X] T005 [P] `RestClientLoggingInterceptor` で `/api/users/*/reset-password` のペイロードを `<masked>` としてマスクする（`frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java`）

**Checkpoint**: レスポンス DTO および HTTP デバッグログの機密保護基盤が完了

---

## Phase 3: User Story 1 - 管理者による他ユーザーのパスワード初期化 (Priority: P1) 🎯 MVP

**Goal**: システム管理者がユーザー管理画面（`/admin/users`）から他の有効ユーザーのパスワードをランダム生成された一時パスワードへ初期化し、画面上に一度だけ表示できるようにする

**Independent Test**: 管理者アカウントで `/admin/users` から他の有効ユーザーのパスワード初期化を実行し、表示された一時パスワードで対象ユーザーがログインできること（かつ旧パスワード拒否、再読み込み時は一時パスワード非表示、ログに平文非出力）を確認できる

### Tests for User Story 1

- [X] T006 [P] [US1] 管理者が他の有効ユーザー（他の管理者を含む）に対して `POST /api/users/{id}/reset-password` を実行すると 12 文字以上の一時パスワードが返り、旧パスワード拒否・新一時パスワードでログイン成功・ログに平文非出力を検証するテストを追加する（`backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java`）
- [X] T007 [P] [US1] 管理者による `GET /admin/users` 表示、`POST /admin/users/{id}/reset-password` 後のリダイレクト、Flash 属性による一時パスワード 1 回限り表示（再 GET 時に非表示）を検証するテストを追加する（`frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java`）

### Implementation for User Story 1

- [X] T008 [US1] `UserService` に `PasswordEncoder` を注入し、`resetPassword(Long targetUserId, Long operatorUserId)`（`data-model.md` の `User.id`, `User.username`, `User.admin`, `User.active`, `User.passwordHash` を参照し、`SecureRandom` 12 文字生成・BCrypt 保存・監査ログ記録）を実装する（`backend/src/main/java/org/parfait/prjmgr/backend/service/UserService.java`）
- [X] T009 [US1] `UserController` に `POST /api/users/{id}/reset-password` エンドポイントを追加する（T008 完了後、`backend/src/main/java/org/parfait/prjmgr/backend/controller/UserController.java`）
- [X] T010 [P] [US1] `BackendApiClient` に `resetUserPassword(String token, Long userId)` を追加する（`frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`）
- [X] T011 [US1] `AdminUserController`（`GET /admin/users`, `POST /admin/users/{id}/reset-password`、PRG + `RedirectAttributes.addFlashAttribute("resetResult", ...)`）を新規作成する（T010 完了後、`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AdminUserController.java`）
- [X] T012 [P] [US1] ユーザー管理画面テンプレート（ユーザー一覧表、1 回限り一時パスワード表示カード、対象行のみ初期化ボタン＋確認ダイアログ）を作成する（`frontend/src/main/resources/templates/admin/users.html`）
- [X] T013 [P] [US1] 共通ヘッダーテンプレートに管理者限定（`currentUser.admin`）の「ユーザー管理」リンクを追加する（`frontend/src/main/resources/templates/fragments/layout.html`）

**Checkpoint**: User Story 1 が単体で動作・テスト可能な MVP 状態

---

## Phase 4: User Story 2 - 非管理者および不正操作に対するアクセス制御 (Priority: P2)

**Goal**: 非管理者・未認証ユーザーによる管理画面および初期化 API へのアクセス、ならびに管理者本人・非アクティブ・不存在ユーザーへの初期化を確実に拒否する

**Independent Test**: 一般ユーザーや未認証状態で初期化 API / 管理画面へアクセスした際に拒否されること、および管理者が本人や非アクティブ・不存在ユーザーを指定した際にエラーとなることを確認できる

### Tests for User Story 2

- [X] T014 [P] [US2] 非管理者（403）、未認証（401）、不存在ユーザー（404）、管理者本人指定（400）、非アクティブユーザー指定（400）の拒否動作を検証する統合テストを追加する（`backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java`）
- [X] T015 [P] [US2] 一般ユーザー（`admin == false`）による `GET /admin/users` および `POST /admin/users/{id}/reset-password` が権限エラーでリダイレクト拒否され、ヘッダーの「ユーザー管理」リンクも非表示であることを検証するテストを追加する（`frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java`）

### Implementation for User Story 2

- [X] T016 [US2] `AdminUserController` の全ハンドラで `currentUser.admin` チェックによるリダイレクト拒否および `BackendApiException` の安全なエラー表示を実装する（`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AdminUserController.java`）

**Checkpoint**: User Story 1 および User Story 2 の双方が独立して動作・テスト可能な状態

---

## Phase 5: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質検証）

**Purpose**: 設計ドキュメントの同期更新と憲法準拠の全自動チェック実行

- [X] T017 [P] API 仕様書に `POST /api/users/{id}/reset-password` の仕様を追記する（`docs/03_interface.md`）
- [X] T018 [P] 画面レイアウト定義書および利用マニュアルにユーザー管理画面（`/admin/users`）とパスワード初期化手順を追記する（`docs/04_display.md`, `docs/11_use_manual.md`）
- [X] T019 `specs/003-admin-password-reset/quickstart.md` に従い `mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check` および `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` を実行し、全テスト成功・Checkstyle 違反 0 件・Spotless クリーンを確認する（`backend/pom.xml`, `frontend/pom.xml`）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即時開始可能
- **Phase 2 (Foundational)**: Phase 1 完了後に開始 — US1・US2 の全タスクをブロック
- **Phase 3 (User Story 1 - P1)**: Phase 2 完了後に開始
- **Phase 4 (User Story 2 - P2)**: Phase 2 完了後に開始（`AdminUserController`・テストは Phase 3 と連携）
- **Phase 5 (Polish)**: Phase 3・Phase 4 完了後に実施

### Parallel Opportunities

- **Phase 2**: `T002`, `T003`, `T004`, `T005` はすべて異なるファイルのため並列実行可能
- **Phase 3**: `T006` と `T007`（テスト）、`T010`, `T012`, `T013`（クライアント・HTML テンプレート）は並列実行可能
- **Phase 4**: `T014`（Backend Test）と `T015`（Frontend Test）は並列実行可能
- **Phase 5**: `T017`（API 仕様書）と `T018`（画面定義書・利用マニュアル）は並列実行可能

---

## Parallel Example: Foundational & User Story 1

```text
# Phase 2 の並列実行例:
Task: T002 backend/src/main/java/org/parfait/prjmgr/backend/dto/PasswordResetResponse.java
Task: T003 frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java
Task: T004 backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java
Task: T005 frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java

# Phase 3 テストの並列実行例:
Task: T006 backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java
Task: T007 frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）および Phase 2（Foundational: `T002`〜`T005`）を完了する
2. Phase 3（User Story 1: `T006`〜`T013`）を完了し、管理者が他ユーザーのパスワードを初期化して 1 回限り表示・新パスワードログインできることを検証する

### Incremental Delivery

1. MVP（US1）完了後、Phase 4（User Story 2: `T014`〜`T016`）で非管理者・本人・非アクティブユーザー拒否の多層防御を仕上げる
2. Phase 5（`T017`〜`T019`）で `docs/` 同期と `backend` / `frontend` 両モジュールの全テスト・Checkstyle・Spotless をパスさせる
