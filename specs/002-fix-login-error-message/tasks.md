---

description: "認証失敗時エラーメッセージ文言修正の実装タスクリスト"
---

# Tasks: 認証失敗時エラーメッセージの文言修正

**Input**: Design documents from `/specs/002-fix-login-error-message/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, contracts/auth-error-message-contract.md, quickstart.md

**Tests**: プロジェクト憲法（原則 III）に基づき、バックエンドおよびフロントエンドの統合テスト・品質ゲート（JUnit / Checkstyle / Spotless）を含みます。

**Organization**: User Story 1（認証失敗時の明確なエラーメッセージ表示）単位で独立して実装・テストできるよう構成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（対象ファイルが異なり、未完了タスクへの依存がない）
- **[Story]**: 対応するユーザーストーリー（`[US1]`）
- 各タスクに対象ファイルの正確なリポジトリ相対パスを記載

## Path Conventions

- **Web app**: `backend/src/`, `frontend/src/`, `docs/`

## Phase 1: Setup（事前確認）

**Purpose**: 既存ビルド・テストベースラインの確認

- [ ] T001 既存のバックエンド・フロントエンドビルドおよびテストベースラインを確認する（`backend/pom.xml`, `frontend/pom.xml`）

---

## Phase 2: Foundational（影響箇所・伝播経路の確認）

**Purpose**: 例外ハンドラとフロントエンドのメッセージ伝播経路が契約どおりであることを確認する

- [ ] T002 `GlobalExceptionHandler#handleBadCredentials` 以外に旧文言（「正しくありません」）の重複定義がなく、`AuthController#login` がバックエンドのエラーメッセージをそのまま画面へ渡す構造であることを確認する（`backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java`, `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AuthController.java`）

**Checkpoint**: 変更対象が `GlobalExceptionHandler#handleBadCredentials` の 1 箇所のみであることを確定

---

## Phase 3: User Story 1 - 認証失敗時の明確なエラーメッセージ表示 (Priority: P1) 🎯 MVP

**Goal**: 誤ったユーザー名またはパスワードでのログイン試行時に、API および画面双方で「ユーザー名またはパスワードが違います。」を返却・表示し、未認証状態を維持する

**Independent Test**: 誤パスワードおよび未登録ユーザー名で `POST /api/auth/login` を実行した際に `401` と `"ユーザー名またはパスワードが違います。"` が返り、フロントエンド `POST /login` でも `auth/login` 画面に同メッセージが表示されることを確認できる

### Tests for User Story 1

- [ ] T003 [P] [US1] 登録済みユーザーの誤パスワード時および未登録ユーザー名時の双方で `POST /api/auth/login` が `401` と `$.message == "ユーザー名またはパスワードが違います。"` を返すことを検証するテストを追加する（`backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java`）
- [ ] T004 [P] [US1] `POST /login` でバックエンドから `401`（`"ユーザー名またはパスワードが違います。"`）が返却された際、`auth/login` を再描画し `errorMessage` 属性に同メッセージが設定されることを検証するテストを追加する（`frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java`）

### Implementation for User Story 1

- [ ] T005 [US1] `GlobalExceptionHandler#handleBadCredentials` の返却メッセージを `"ユーザー名またはパスワードが違います。"` へ修正する（`backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java`）

**Checkpoint**: User Story 1 が単体で動作・テスト可能な状態

---

## Phase 4: Polish & Cross-Cutting Concerns（ドキュメント確認・最終品質検証）

**Purpose**: 関連ドキュメントの同期確認と憲法準拠の全自動チェック実行

- [ ] T006 [P] `docs/` 配下の設計ドキュメントに旧文言の記載がないか確認し、必要があれば同期更新する（`docs/03_interface.md`）
- [ ] T007 `specs/002-fix-login-error-message/quickstart.md` に従い `mvn -f backend/pom.xml spotless:apply test checkstyle:check spotless:check` および `mvn -f frontend/pom.xml spotless:apply test checkstyle:check spotless:check` を実行し、全テスト成功・Checkstyle 違反 0 件・Spotless クリーンを確認する（`backend/pom.xml`, `frontend/pom.xml`）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし — 即時開始可能
- **Phase 2 (Foundational)**: Phase 1 完了後に開始
- **Phase 3 (User Story 1 - P1)**: Phase 2 完了後に開始（テスト `T003`, `T004` と実装 `T005`）
- **Phase 4 (Polish)**: Phase 3 完了後に実施

### Parallel Opportunities

- **Phase 3**: `T003`（Backend `SecurityTest`）と `T004`（Frontend `FrontendControllersTest`）は別モジュールのため並列実行可能
- **Phase 4**: `T006`（ドキュメント確認）は実装と並列実行可能

---

## Parallel Example: User Story 1

```text
# Phase 3 テストの並列実行例:
Task: T003 backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java
Task: T004 frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java
```

---

## Implementation Strategy

### MVP First (User Story 1 Only)

1. Phase 1（Setup）・Phase 2（Foundational）で影響範囲を確定する
2. Phase 3（User Story 1: `T003`〜`T005`）を完了し、API・画面のエラー文言とテストを検証する
3. Phase 4（`T006`〜`T007`）でドキュメント同期と `backend` / `frontend` 双方のテスト・Checkstyle・Spotless をパスさせる
