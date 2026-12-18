# Implementation Plan: GitHub リポジトリ連携機能

**Branch**: `019-github-repo-integration` | **Date**: 2026-12-18 | **Spec**: [spec.md](./spec.md)

**Input**: Feature specification from `/specs/019-github-repo-integration/spec.md`

## Summary

プロジェクト単位（1 対 1）で GitHub リポジトリ（オーナー名・リポジトリ名・単一対象ブランチ・任意でプライベートリポジトリ向け PAT・Webhook 署名検証シークレット）を登録・接続確認・解除できる機能と、GitHub Webhook（`POST /webhooks/github/{webhookToken}`、HMAC-SHA256 署名検証付き）によるリアルタイムコミット取り込み・一覧閲覧・`#ID` チケット紐付け・クローズ用キーワード（`fixes`/`closes`/`resolves #ID` 等）によるチケット自動完了化（進捗率 `100%`・開始日/完了日自動入力・親自動集計・履歴記録連動）を実装する。PAT および Webhook シークレットは AES-256-GCM で暗号化保存し平文を一切露出しない。

## Technical Context

**Language/Version**: Java 21

**Primary Dependencies**: Spring Boot（`backend`: Spring Web / Spring Data JPA / Spring Security JWT / RestClient / `javax.crypto` AES-256-GCM、`frontend`: Spring Web / Thymeleaf / RestClient）

**Storage**: PostgreSQL 18（テスト時は H2 インメモリ DB、`DDL/01_create_tables.sql` および `DDL/06_create_github_repositories.sql`）

**Testing**: JUnit 5 + Spring Boot Test / MockMvc / `@MockitoBean`（`mvn test`）、Checkstyle（`mvn checkstyle:check`）、Spotless（`mvn spotless:check`）

**Target Platform**: Linux コンテナ（Docker / Docker Compose: `frontend`, `backend`, `db`）および Windows 開発環境

**Project Type**: Web application（`backend` REST API + `frontend` SSR Web UI の 2 モジュール構成）

**Performance Goals**: Webhook 1 リクエスト（複数コミット含む）をタイムアウト（GitHub 10 秒）より十分短い時間内で冪等処理し、コミット一覧は `(repository_id, committed_at DESC, id DESC)` インデックス付きページング（20 件/ページ）で高速表示する

**Constraints**:

- すべての `/api/**` エンドポイントは Bearer JWT 認証必須を維持し、Webhook 受信は `/webhooks/github/{webhookToken}` として独立させ HMAC-SHA256 署名検証を必須とする
- PAT・Webhook シークレットは AES-256-GCM で暗号化保存し、画面・API 応答・ログへ平文を一切露出しない
- 外部 GitHub API 呼び出しはインターフェース抽象化し、自動テストは外部ネットワーク非依存で実行可能とする

**Scale/Scope**: 新規 3 テーブル（`project_repositories`, `repository_commits`, `issue_commits`）、新規 REST API 6 本＋Webhook 1 本、新規フロントエンド画面 1 画面（`/projects/{id}/repository`）＋既存 2 画面更新（`/projects/{id}`, `/issues/{id}`）、設計書・画面定義書同期

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| 原則 | Pre-Design | Post-Design | 適合根拠 |
| ---- | ---------- | ----------- | -------- |
| **I. バックエンド・フロントエンド分離と REST API 契約** | PASS | PASS | `frontend` ↔ `backend` 通信は JSON REST API のみ。`/api/**` の全エンドポイントは Bearer JWT 必須を維持し、GitHub Webhook は `/webhooks/github/{webhookToken}`（HMAC-SHA256 署名検証）として `/api/**` 外へ配置。`docs/03_interface.md`・`docs/04_display.md`・`docs/screens/` を同期更新する。 |
| **II. コーディング規約と日本語ドキュメント（必須）** | PASS | PASS | Google Java Style（2 スペース・K&R・120 文字・ワイルドカード import 禁止）および日本語 Javadoc・コメントを厳守する。 |
| **III. テスト・品質ゲートの遵守（必須）** | PASS | PASS | 暗号化・メッセージ解析・Webhook 署名検証・自動完了化・権限境界・フロントエンド画面の単体／統合テストを追加し、`mvn test` / `mvn checkstyle:check` / `mvn spotless:check` を `backend`・`frontend` 双方で全パスさせる。 |
| **IV. データベース整合性とマイグレーション規律** | PASS | PASS | `DDL/01_create_tables.sql` へ 3 テーブルを追加し、既存環境向け冪等マイグレーション `DDL/06_create_github_repositories.sql`（`CREATE TABLE IF NOT EXISTS`）を追加、`docs/02_table_design.md` を同期する。 |
| **V. 最小変更・既存資産の再利用・セキュリティ衛生** | PASS | PASS | 既存の `AuthorizationService`・`IssueActualDateService`・`IssueRollupService`・`IssueJournalFormatterService` を再利用。PAT・Webhook シークレットは AES-256-GCM 暗号化＋平文非露出を徹底。 |

## Project Structure

### Documentation (this feature)

```text
specs/019-github-repo-integration/
├── plan.md                                # 本実装計画書
├── research.md                            # Phase 0 技術調査・設計判断
├── data-model.md                          # Phase 1 テーブル定義・制約・Webhook 状態遷移
├── quickstart.md                          # Phase 1 検証手順・E2E シナリオ
├── contracts/
│   └── api-and-webhook-contract.md        # Phase 1 REST API / Webhook / UI コントラクト
└── tasks.md                               # Phase 2 タスク一覧（/speckit-tasks で生成）
```

### Source Code (repository root)

```text
DDL/
├── 01_create_tables.sql                   # project_repositories, repository_commits, issue_commits 追加
└── 06_create_github_repositories.sql      # 新規: 既存 DB 向け冪等 CREATE TABLE / INDEX

backend/
├── src/main/resources/
│   └── application.yml                    # app.crypto.secret プロパティ追加（既定値フォールバック付き）
├── src/main/java/org/parfait/prjmgr/backend/
│   ├── security/
│   │   └── SecurityConfig.java            # /webhooks/github/** を JWT フィルタ対象外へ追加（HMAC 検証必須）
│   ├── entity/
│   │   ├── ProjectRepository.java         # 新規: 連携リポジトリエンティティ
│   │   ├── RepositoryCommit.java          # 新規: コミットエンティティ
│   │   ├── IssueCommitId.java             # 新規: 複合主キー
│   │   └── IssueCommit.java               # 新規: チケット・コミット紐付けエンティティ
│   ├── repository/
│   │   ├── ProjectRepositoryRepository.java # 新規
│   │   ├── RepositoryCommitRepository.java  # 新規
│   │   └── IssueCommitRepository.java       # 新規
│   ├── dto/
│   │   ├── ProjectRepositoryRequest.java    # 新規
│   │   ├── ProjectRepositoryResponse.java   # 新規（平文トークン・シークレット非含有）
│   │   ├── RepositoryConnectionTestResponse.java # 新規
│   │   ├── RepositoryCommitResponse.java    # 新規
│   │   └── GitHubWebhookResponse.java       # 新規
│   ├── service/
│   │   ├── SecretCryptoService.java         # 新規: AES-256-GCM 暗号化・復号 + HMAC-SHA256 署名検証
│   │   ├── GitHubApiClient.java             # 新規: GitHub 接続テストインターフェース
│   │   ├── RestClientGitHubApiClient.java   # 新規: Spring RestClient 実装
│   │   ├── CommitMessageParser.java         # 新規: #ID 参照およびクローズキーワード解析
│   │   ├── ProjectRepositoryService.java    # 新規: 設定 CRUD・接続テスト・コミット一覧・チケット紐付け取得
│   │   └── GitHubWebhookService.java        # 新規: 署名検証・ブランチ判定・冪等保存・紐付け・自動完了化
│   └── controller/
│       ├── ProjectRepositoryController.java # 新規: @RequestMapping("/api") 配下に /projects/{projectId}/repository/** および /issues/{issueId}/commits を配置
│       └── GitHubWebhookController.java     # 新規: POST /webhooks/github/{webhookToken}
└── src/test/java/org/parfait/prjmgr/backend/
    ├── SecretCryptoAndCommitParserTest.java # 新規: 暗号化・復号・HMAC 検証・キーワード解析の単体テスト
    └── GitHubRepoIntegrationTest.java       # 新規: 設定 CRUD・権限・接続テスト・Webhook・自動完了化・冪等性の統合テスト

frontend/
├── src/main/resources/
│   └── application.yml                    # app.webhook.public-base-url プロパティ追加（未設定時は backend.api.base-url フォールバック）
├── src/main/java/org/parfait/prjmgr/frontend/
│   ├── dto/
│   │   └── ApiDtos.java                   # ProjectRepositoryDto / Request / ConnectionTestDto / RepositoryCommitDto 追加
│   ├── client/
│   │   └── BackendApiClient.java          # リポジトリ設定 CRUD・接続テスト・コミット一覧・チケット関連コミット取得メソッド追加
│   └── controller/
│       ├── ProjectRepositoryController.java # 新規: /projects/{id}/repository 画面・保存・接続テスト・削除
│       └── IssueController.java           # 詳細画面モデルへ relatedCommits を追加
├── src/main/resources/templates/
│   ├── projects/
│   │   ├── detail.html                    # ヘッダー操作ボタンへ「リポジトリ」リンク追加
│   │   └── repository.html                # 新規: GitHub リポジトリ連携設定＆コミット一覧画面
│   └── issues/
│       └── detail.html                    # 「関連コミット」カード追加
└── src/test/java/org/parfait/prjmgr/frontend/controller/
    └── FrontendControllersTest.java       # リポジトリ画面表示・保存・接続テスト・チケット詳細関連コミット表示テスト追加

docs/
├── 01_overview.md                         # リポジトリ連携の記述同期
├── 02_table_design.md                     # 新規 3 テーブル定義追加
├── 03_interface.md                        # REST API 6 本＋Webhook 仕様追加
├── 04_display.md                          # 新規画面およびプロジェクト詳細・チケット詳細の変更反映
├── 10_setup_manual.md                     # APP_CRYPTO_SECRET・Webhook 設定手順追記
├── 11_use_manual.md                       # GitHub リポジトリ連携の利用手順追記
├── 99_implement.md                        # リポジトリ連携を「実装済み」へ更新
└── screens/
    ├── README.md                          # 新規画面 SCR-16 の索引追加
    ├── SCR-06_projects_detail.md          # 「リポジトリ」ボタン追加反映
    ├── SCR-12_issues_detail.md            # 「関連コミット」カード追加反映
    └── SCR-16_projects_repository.md      # 新規: GitHub リポジトリ連携・コミット一覧画面定義書
```

**Structure Decision**: 既存の `backend/`・`frontend/`・`DDL/`・`docs/` 構成を維持し、リポジトリ連携・Webhook 処理を独立したエンティティ／サービス／コントローラ群として追加する。

## Complexity Tracking

憲法（Constitution）違反はないため、該当事項なし。
