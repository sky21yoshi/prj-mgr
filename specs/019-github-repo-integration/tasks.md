---

description: "GitHub リポジトリ連携機能の実装タスクリスト"
---

# Tasks: GitHub リポジトリ連携機能

**Input**: Design documents from `/specs/019-github-repo-integration/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/api-and-webhook-contract.md`, `quickstart.md`

**Tests**: 憲法 III（テスト・品質ゲートの遵守）に従い、暗号化・キーワード解析・Webhook 署名検証・自動完了化・権限境界・フロントエンド画面の単体／統合テストおよび Checkstyle / Spotless 検証タスクを含めています。

**Organization**: タスクはユーザーストーリー単位（US1 → US2 → US3）で構成されており、各ストーリーを独立して実装・検証できます。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`US1`, `US2`, `US3`）
- すべてのタスクに具体的なファイルパスを含めています

## Path Conventions

- **DDL**: `DDL/`
- **Backend**: `backend/src/main/java/org/parfait/prjmgr/backend/`, `backend/src/test/java/org/parfait/prjmgr/backend/`
- **Frontend**: `frontend/src/main/java/org/parfait/prjmgr/frontend/`, `frontend/src/main/resources/templates/`, `frontend/src/test/java/org/parfait/prjmgr/frontend/`
- **Docs**: `docs/`

---

## Phase 1: Setup (DDL・設定準備)

**Purpose**: データベーステーブル定義・既存環境向け冪等マイグレーション・暗号化鍵プロパティの整備

- [X] T001 `DDL/01_create_tables.sql` に `specs/019-github-repo-integration/data-model.md` の `ProjectRepository`（`project_repositories`）・`RepositoryCommit`（`repository_commits`）・`IssueCommit`（`issue_commits`）テーブルおよびインデックス定義を追加する
- [X] T002 [P] 既存 PostgreSQL 18 環境向けの冪等マイグレーション SQL（`CREATE TABLE IF NOT EXISTS`・`CREATE INDEX IF NOT EXISTS`）を `DDL/06_create_github_repositories.sql` に新規作成する
- [X] T003 [P] `backend/src/main/resources/application.yml` に暗号化鍵プロパティ `app.crypto.secret`（環境変数 `APP_CRYPTO_SECRET`、未設定時は `app.jwt.secret` フォールバック）を追加する

---

## Phase 2: Foundational (エンティティ・リポジトリ・暗号化・セキュリティ・パーサ基盤)

**Purpose**: 全ユーザーストーリーの前提となる JPA エンティティ、Spring Data リポジトリ、AES-256-GCM 暗号化／HMAC-SHA256 署名検証、セキュリティ設定、コミットメッセージパーサを構築する

**⚠️ CRITICAL**: 本フェーズ完了後に各ユーザーストーリーの実装を開始する

- [X] T004 `backend/src/main/java/org/parfait/prjmgr/backend/entity/ProjectRepository.java` を新規作成し、`specs/019-github-repo-integration/data-model.md` の `ProjectRepository.owner`・`ProjectRepository.repoName`・`ProjectRepository.targetBranch`・`ProjectRepository.encryptedAccessToken`・`ProjectRepository.encryptedWebhookSecret`・`ProjectRepository.webhookToken` を含むエンティティを定義する
- [X] T005 [P] `backend/src/main/java/org/parfait/prjmgr/backend/entity/RepositoryCommit.java`、`backend/src/main/java/org/parfait/prjmgr/backend/entity/IssueCommitId.java`、`backend/src/main/java/org/parfait/prjmgr/backend/entity/IssueCommit.java` を新規作成し、`specs/019-github-repo-integration/data-model.md` の `RepositoryCommit.commitSha` および `IssueCommit.id` 制約を定義する
- [X] T006 [P] `backend/src/main/java/org/parfait/prjmgr/backend/repository/ProjectRepositoryRepository.java`、`RepositoryCommitRepository.java`、`IssueCommitRepository.java` を新規作成する
- [X] T007 [P] `backend/src/main/java/org/parfait/prjmgr/backend/service/SecretCryptoService.java` を新規作成し、AES-256-GCM による暗号化・復号および定数時間比較（`MessageDigest.isEqual`）による HMAC-SHA256 署名検証を実装する
- [X] T008 [P] `backend/src/main/java/org/parfait/prjmgr/backend/security/SecurityConfig.java` を更新し、`/api/**` の Bearer JWT 必須を維持したまま `/webhooks/github/**` のみ JWT フィルタ対象外（HMAC-SHA256 署名検証必須）として許可する
- [X] T009 [P] `backend/src/main/java/org/parfait/prjmgr/backend/service/CommitMessageParser.java` を新規作成し、`#ID` 参照抽出およびクローズ用キーワード（`fix`/`fixes`/`fixed`/`close`/`closes`/`closed`/`resolve`/`resolves`/`resolved`、大文字小文字非区別）の解析ロジックを実装する

**Checkpoint**: DB エンティティ・暗号化／署名検証・セキュリティ境界・メッセージパーサが揃い、各ユーザーストーリーの実装を開始可能

---

## Phase 3: User Story 1 - プロジェクトへの GitHub リポジトリ紐付け・Webhook 設定・接続確認 (Priority: P1) 🎯 MVP

**Goal**: プロジェクト管理者が専用画面（`/projects/{id}/repository`）から GitHub リポジトリ（パブリック／プライベート PAT 暗号化・Webhook シークレット暗号化）を登録・編集・接続テスト・解除でき、Webhook 受信先 URL を確認できるようにする

**Independent Test**: プロジェクト管理者が GitHub リポジトリと Webhook シークレット（および任意で PAT）を登録・接続テストでき、登録後は平文が一切露出せずマスク表示され、一般メンバーの変更操作が 403 で拒否されることで独立して検証できる

### Implementation for User Story 1

- [X] T010 [P] [US1] `backend/src/main/java/org/parfait/prjmgr/backend/service/GitHubApiClient.java` および `RestClientGitHubApiClient.java` を新規作成し、リポジトリおよび対象ブランチの到達確認（パブリック無認証・プライベート Bearer PAT・タイムアウト・エラー種別変換）を実装する
- [X] T011 [P] [US1] `backend/src/main/java/org/parfait/prjmgr/backend/dto/ProjectRepositoryRequest.java`、`ProjectRepositoryResponse.java`、`RepositoryConnectionTestResponse.java` を新規作成し、`specs/019-github-repo-integration/data-model.md` の `ProjectRepository.owner`・`ProjectRepository.repoName`・`ProjectRepository.targetBranch`・`ProjectRepository.webhookSecret`・`ProjectRepository.accessToken` の入力バリデーションと平文非含有レスポンスを定義する
- [X] T012 [US1] `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectRepositoryService.java` を新規作成し、プロジェクト閲覧権限チェック（取得）および `PROJECT_MANAGE` 権限チェック（登録・更新・接続テスト・削除）、新規登録時の `webhookSecret` 必須（8〜255 文字）・更新時空欄維持のサービス層検証、ならびに PAT／Webhook シークレットの AES-256-GCM 暗号化・クリア処理を実装する（depends on T010, T011）
- [X] T013 [US1] `backend/src/main/java/org/parfait/prjmgr/backend/controller/ProjectRepositoryController.java` を新規作成し、クラスレベル `@RequestMapping("/api")` の下で `GET /projects/{projectId}/repository`、`PUT /projects/{projectId}/repository`、`DELETE /projects/{projectId}/repository`、`POST /projects/{projectId}/repository/test` を実装する（depends on T012）
- [X] T014 [P] [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に `ProjectRepositoryDto`、`ProjectRepositoryRequest`、`RepositoryConnectionTestDto`、`RepositoryCommitDto`、`LinkedIssueSummaryDto` を追加する
- [X] T015 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` にリポジトリ設定取得・保存・削除・接続テストの REST API 呼び出しメソッドを追加する（depends on T014）
- [X] T016 [US1] `frontend/src/main/resources/application.yml` へ `app.webhook.public-base-url`（未設定時は `backend.api.base-url` フォールバック）を追加し、`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProjectRepositoryController.java` を新規作成してフル Webhook URL 組み立て表示および `GET /projects/{id}/repository`、`POST /projects/{id}/repository`、`POST /projects/{id}/repository/test`、`POST /projects/{id}/repository/delete` を実装する（depends on T015）
- [X] T017 [P] [US1] `frontend/src/main/resources/templates/projects/detail.html` のヘッダー操作ボタン群に「リポジトリ」（`/projects/{id}/repository`）リンクを追加し、`frontend/src/main/resources/templates/projects/repository.html` を新規作成して連携設定フォーム・Webhook 受信先 URL 表示・接続テスト・連携解除ボタンを配置する

**Checkpoint**: User Story 1（MVP）が完了し、プロジェクト単位の GitHub リポジトリ設定・暗号化保存・接続テスト・権限制御を独立検証可能

---

## Phase 4: User Story 2 - GitHub Webhook によるリアルタイムコミット受信・一覧閲覧とチケット自動紐付け (Priority: P1)

**Goal**: GitHub Webhook（`POST /webhooks/github/{webhookToken}`）を HMAC-SHA256 署名検証付きで受信し、対象ブランチのコミットを冪等保存してプロジェクトのコミット一覧画面とチケット詳細画面の「関連コミット」欄に表示する

**Independent Test**: 正当な署名付き `push` Webhook（`#123` を含む）を受信したとき、プロジェクトのコミット一覧とチケット `#123` の詳細画面に該当コミットが表示され、不正署名は 401 で拒否され、再送しても重複登録されないことで独立して検証できる

### Implementation for User Story 2

- [X] T018 [P] [US2] `backend/src/main/java/org/parfait/prjmgr/backend/dto/RepositoryCommitResponse.java` および `GitHubWebhookResponse.java` を新規作成する
- [X] T019 [US2] `backend/src/main/java/org/parfait/prjmgr/backend/service/GitHubWebhookService.java` を新規作成し、`webhookToken` 解決・HMAC-SHA256 署名検証・`ping` 応答・対象ブランチ判定・`RepositoryCommit` 冪等保存・`#ID` 抽出による同一プロジェクトチケットへの `IssueCommit` 紐付け・最終受信日時/ステータス記録を実装する（depends on T018）
- [X] T020 [US2] `backend/src/main/java/org/parfait/prjmgr/backend/controller/GitHubWebhookController.java` を新規作成し、生リクエストボディ（`byte[]`）を受け取る `POST /webhooks/github/{webhookToken}` エンドポイントを実装する（depends on T019）
- [X] T021 [US2] `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectRepositoryService.java` および `ProjectRepositoryController.java`（`@RequestMapping("/api")` 配下）に、ページング付きコミット一覧取得（`GET /projects/{projectId}/repository/commits`）およびチケット関連コミット取得（`GET /issues/{issueId}/commits`）を追加する（depends on T018）
- [X] T022 [US2] `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` にコミット一覧取得・チケット関連コミット取得メソッドを追加し、`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProjectRepositoryController.java` および `IssueController.java` の画面モデルへコミット情報を連携する（depends on T014, T015）
- [X] T023 [P] [US2] `frontend/src/main/resources/templates/projects/repository.html` にページング付きコミット一覧テーブル（短縮ハッシュ GitHub リンク・メッセージ・作成者・日時・紐付きチケットリンク）を追加し、`frontend/src/main/resources/templates/issues/detail.html` に「関連コミット」カードを追加する

**Checkpoint**: User Story 2 が完了し、Webhook リアルタイム受信・署名検証・冪等保存・コミット一覧・チケット詳細関連コミット表示を独立検証可能

---

## Phase 5: User Story 3 - コミットメッセージのキーワードによるチケットステータス自動完了化 (Priority: P2)

**Goal**: クローズ用キーワード（`fixes #ID`, `closes #ID`, `resolves #ID` 等）を含む対象ブランチへのプッシュ受信時に、同一プロジェクトの未完了チケット（子持ち親を除く）を自動的に「完了」・進捗率 `100%` へ更新し、開始日/完了日自動入力・親自動集計・変更履歴記録まで連動させる

**Independent Test**: 未完了の子チケットに対する `fixes #124` 含む正当な Webhook 受信時に、ステータス「完了」・進捗率 `100%`・開始日/完了日自動入力・変更履歴記録・親チケット自動集計が連動し、別プロジェクト／既完了／子持ち親チケットへ誤更新しないことで独立して検証できる

### Implementation for User Story 3

- [X] T024 [US3] `backend/src/main/java/org/parfait/prjmgr/backend/service/GitHubWebhookService.java` にクローズキーワード対象チケットの自動完了化（ステータス＝「完了」、進捗率＝`100`、`IssueActualDateService` による開始日・完了日自動入力、変更履歴の記録［作成者メール一致ユーザーまたは登録者フォールバック］、`IssueRollupService` による親〜祖先自動集計、既完了/却下/子持ち親スキップ）を組み込む
- [X] T025 [P] [US3] `backend/src/test/java/org/parfait/prjmgr/backend/SecretCryptoAndCommitParserTest.java` を新規作成し、AES-256-GCM 暗号化/復号、HMAC-SHA256 署名検証、および `CommitMessageParser` の `#ID` 参照・クローズキーワード解析の単体テストを実装する
- [X] T026 [P] [US3] `backend/src/test/java/org/parfait/prjmgr/backend/GitHubRepoIntegrationTest.java` を新規作成し、リポジトリ設定 CRUD・権限境界（403/404）・平文非露出・接続テスト（`@MockitoBean`）・Webhook 署名検証（401）・`ping`・対象外ブランチスキップ・再送冪等性・`#ID` 紐付け・クローズキーワード自動完了化（進捗率 100%・開始日/完了日・親自動集計・子持ち親保護・別プロジェクト隔離）の統合テストを実装する
- [X] T027 [P] [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java` に `/projects/{id}` の「リポジトリ」リンク、`/projects/{id}/repository` の画面表示・保存・接続テスト・削除・コミット一覧表示、および `/issues/{id}` の「関連コミット」カード表示のテストを追加する

**Checkpoint**: 全 3 ユーザーストーリーの実装および自動テストが完了

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: 設計書・画面定義書・マニュアルの同期および全体品質ゲート（テスト・Checkstyle・Spotless）の最終確認

- [X] T028 [P] `docs/01_overview.md`、`docs/02_table_design.md`、`docs/03_interface.md`、`docs/04_display.md`、`docs/10_setup_manual.md`、`docs/11_use_manual.md`、`docs/99_implement.md` を GitHub リポジトリ連携仕様へ同期更新する
- [X] T029 [P] `docs/screens/README.md`、`docs/screens/SCR-06_projects_detail.md`、`docs/screens/SCR-12_issues_detail.md` を更新し、新規画面定義書 `docs/screens/SCR-16_projects_repository.md` を作成する
- [X] T030 `backend/` および `frontend/` 両モジュールで `mvn spotless:apply`、`mvn test`、`mvn checkstyle:check`、`mvn spotless:check` を実行し、`specs/019-github-repo-integration/quickstart.md` の検証項目をすべて確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1)**: 依存なし — 即時開始可能
- **Foundational (Phase 2)**: Phase 1 完了後に開始 — 全ユーザーストーリーの前提（BLOCKING）
- **User Story 1 (Phase 3 / P1)**: Phase 2 完了後に開始可能（MVP）
- **User Story 2 (Phase 4 / P1)**: Phase 2 完了後に開始可能（`ProjectRepositoryService.java`, `ProjectRepositoryController.java`, `repository.html` を共有するため US1 完了後の順次実行が競合回避上スムーズ）
- **User Story 3 (Phase 5 / P2)**: Phase 4 の `T019`（`GitHubWebhookService.java`）完了後に開始
- **Polish (Phase 6)**: 全ユーザーストーリー完了後に実施

### Parallel Opportunities

- **Phase 1**: `T001`, `T002`, `T003` は並列実行可能
- **Phase 2**: `T005`, `T006`, `T007`, `T008`, `T009` は並列実行可能
- **Phase 3 (US1)**: `T010`, `T011`, `T014`, `T017` は並列実行可能
- **Phase 4 (US2)**: `T018`, `T023` は並列実行可能
- **Phase 5 (US3)**: `T025`, `T026`, `T027` は並列実行可能
- **Phase 6**: `T028` と `T029` は並列実行可能

---

## Parallel Example: Foundational Phase (Phase 2)

```text
# Phase 2 で並列実行できるタスク群:
Task: "T005 [P] RepositoryCommit / IssueCommitId / IssueCommit エンティティ作成"
Task: "T006 [P] ProjectRepositoryRepository / RepositoryCommitRepository / IssueCommitRepository 作成"
Task: "T007 [P] SecretCryptoService（AES-256-GCM + HMAC-SHA256）作成"
Task: "T008 [P] SecurityConfig へ /webhooks/github/** 許可追加"
Task: "T009 [P] CommitMessageParser（#ID 参照・クローズキーワード解析）作成"
```

---

## Implementation Strategy

### MVP First (User Story 1 + User Story 2)

1. Phase 1（Setup: DDL・マイグレーション・暗号化鍵設定）完了
2. Phase 2（Foundational: エンティティ・リポジトリ・暗号化・セキュリティ・パーサ）完了
3. Phase 3（US1: 連携設定・接続確認・機密保護）完了
4. Phase 4（US2: Webhook 署名検証・コミット一覧・チケット紐付け）完了

### Incremental Delivery

5. Phase 5（US3: クローズキーワード自動完了化＋単体・統合・フロントエンドテスト）完了
6. Phase 6（Polish: `docs/`・`docs/screens/` 同期、Checkstyle・Spotless・全テストパス）完了 → PR 作成準備完了


---

## Phase 7: Convergence

- [X] T031 `backend/src/test/java/org/parfait/prjmgr/backend/GitHubRepoIntegrationTest.java` に、子チケットを持つ未完了の親チケットへ直接 `fixes #<parentId>` を送信した場合のステータス非上書き＆コミット紐付け検証、および既に「完了」または「却下」のチケットへ `fixes #ID` を送信した場合のステータス不変・履歴非増加検証を追加する per US3/AC2, US3/AC3, T026 (partial)
- [X] T032 `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/FrontendControllersTest.java` に、プロジェクト詳細画面（`GET /projects/{id}`）の「リポジトリ」リンク表示検証およびチケット詳細画面（`GET /issues/{id}`）の「関連コミット」カード表示検証を追加する per US1, US2/AC2, FR-005, FR-006, T027 (partial)
- [X] T033 `docs/04_display.md` の「1. 画面一覧」テーブル、「2. 画面遷移図」、および「4.3 プロジェクト関連画面」に新規画面「GitHub リポジトリ連携・コミット一覧（`/projects/{id}/repository`）」の定義を追記する per Constitution I, FR-005, T028 (partial)
