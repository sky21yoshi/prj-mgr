# Tasks: 添付ファイル（チケットへの画像・資料添付）機能の追加

**Input**: Design documents from `/specs/026-issue-attachments/`
**Prerequisites**: plan.md (required), spec.md (required for user stories), research.md, data-model.md, contracts/, quickstart.md

**Tests**: 本プロジェクト憲法（Constitution 原則 III）に基づき、`backend` および `frontend` の単体・MockMvc 統合テストを含める。

**Organization**: Tasks are grouped by user story to enable independent implementation and testing of each story.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: Which user story this task belongs to (e.g., US1, US2, US3)
- Include exact file paths in descriptions

## Path Conventions

- **Web app**: `DDL/`, `backend/src/`, `frontend/src/`, `docs/` at repository root

---

## Phase 1: Setup（DDL・マルチパート設定・エンティティ・リポジトリ・DTO）

**Purpose**: `issue_attachments` テーブル定義・冪等マイグレーション SQL、マルチパート上限設定、エンティティ・リポジトリ・DTO を整備する

- [X] T001 [P] `DDL/01_create_tables.sql` へ `issue_attachments` テーブル（`specs/026-issue-attachments/data-model.md` §1 準拠：`BYTEA`・`ON DELETE CASCADE`・インデックス）を追記し、既存 DB 向けの冪等マイグレーション `DDL/08_create_issue_attachments.sql`（`CREATE TABLE IF NOT EXISTS`）を新規作成する
- [X] T002 [P] `backend/src/main/resources/application.yml` に `spring.servlet.multipart`（`max-file-size: 12MB`, `max-request-size: 12MB`）を追加し、`frontend/src/main/resources/application.yml` の `spring.servlet.multipart` を `12MB` へ引き上げる
- [X] T003 [P] `backend/src/main/java/org/parfait/prjmgr/backend/entity/IssueAttachment.java` を新規作成し、`specs/026-issue-attachments/data-model.md` §1 の `issue_attachments` カラム定義（`content` は `@Basic(fetch = FetchType.LAZY)`・`BYTEA`、`@Lob` 不使用）に一致させる
- [X] T004 [P] `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueAttachmentResponse.java` を新規作成し、`specs/026-issue-attachments/data-model.md` の `IssueAttachmentResponse.id`、`IssueAttachmentResponse.issueId`、`IssueAttachmentResponse.fileName`、`IssueAttachmentResponse.contentType`、`IssueAttachmentResponse.fileSize`、`IssueAttachmentResponse.description`、`IssueAttachmentResponse.imagePreviewable`、`IssueAttachmentResponse.uploaderId`、`IssueAttachmentResponse.uploaderName`、`IssueAttachmentResponse.createdAt` を定義する
- [X] T005 `backend/src/main/java/org/parfait/prjmgr/backend/repository/IssueAttachmentRepository.java` を新規作成し、バイナリ列 `content` を取得しないメタデータ一覧クエリ `findMetadataByIssueId(Long issueId)`、件数カウント `countByIssueId(Long issueId)`、ID＋チケット ID 検索 `findByIdAndIssueId(Long id, Long issueId)`、および連動削除 `deleteByIssueId(Long issueId)` を実装する（depends on T003, T004）
- [X] T006 [P] `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に `IssueAttachmentDto` を追加し、`specs/026-issue-attachments/data-model.md` の `IssueAttachmentResponse` 各フィールドと一致させる

---

## Phase 2: Foundational（添付ファイル API・例外ハンドラ・フロントエンド API クライアント基盤）

**Purpose**: すべてのユーザーストーリーの土台となる添付ファイルサービス・REST API・チケット削除連動・例外ハンドリング・フロントエンド API クライアントを構築する

**⚠️ CRITICAL**: No user story work can begin until this phase is complete

- [X] T007 `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueAttachmentService.java` を新規作成し、`AuthorizationService` による権限検証（一覧・ダウンロード＝`requireProjectView`、アップロード・削除＝`requireProjectPermission(..., "ISSUE_EDIT")`）、0 バイト拒否・10MB 上限・20 件上限・許可拡張子検証（HTML/SVG/実行形式拒否）・ファイル名無害化・`imagePreviewable` 判定、追加／削除時の `IssueJournal` 自動記録、およびダウンロード本体取得を `specs/026-issue-attachments/data-model.md` に準拠して実装する（depends on T005）
- [X] T008 `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java` の `deleteIssue` に `issueAttachmentRepository.deleteByIssueId(id)` を追加し、H2 / PostgreSQL 双方でチケット削除時の連動削除を保証する（depends on T005）
- [X] T009 `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueAttachmentController.java` を新規作成し、`GET /api/issues/{issueId}/attachments`、`POST /api/issues/{issueId}/attachments`、`GET /api/issues/{issueId}/attachments/{attachmentId}/download`（`inline` パラメータ・`X-Content-Type-Options: nosniff`・RFC 5987 UTF-8 ファイル名）、`DELETE /api/issues/{issueId}/attachments/{attachmentId}` を `specs/026-issue-attachments/contracts/attachment-api.md` に準拠して実装する（depends on T007）
- [X] T010 [P] `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java` に `MaxUploadSizeExceededException` の `400 Bad Request` ハンドラを追加し、`frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java` の `handleMaxUploadSize` をリクエスト URI に応じてチケット詳細画面（`/issues/{id}`）または CSV インポート画面へ適切にリダイレクトするよう拡張する
- [X] T011 `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に `listIssueAttachments(token, issueId)`、`uploadIssueAttachment(token, issueId, file, description)`、`downloadIssueAttachment(token, issueId, attachmentId, inline)`、`deleteIssueAttachment(token, issueId, attachmentId)` を追加する（depends on T006, T009）

**Checkpoint**: Foundation ready - user story UI and tests can now proceed

---

## Phase 3: User Story 1 - チケットへのファイル添付・一覧確認・ダウンロード (Priority: P1) 🎯 MVP

**Goal**: チケット詳細画面に「添付ファイル」カードを追加し、ファイルアップロード・メタデータ一覧表示・原本ダウンロードを行えるようにする

**Independent Test**: チケット詳細画面から資料ファイルを添付し、一覧表示・原本一致ダウンロード・変更履歴記録が機能することで検証できる

### Implementation & Tests for User Story 1

- [X] T012 [US1] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` を更新し、`detail` で `attachments` をモデルへ渡し、`POST /issues/{id}/attachments`（アップロード）および `GET /issues/{id}/attachments/{attachmentId}/download`（ダウンロード中継）を実装する（depends on T011）
- [X] T013 [P] [US1] `frontend/src/main/resources/static/css/style.css` に添付ファイルカード・一覧・画像サムネイルプレビュー用スタイル（`.attachment-list`, `.attachment-item`, `.attachment-thumb`, `.attachment-meta`）を追加する
- [X] T014 [US1] `frontend/src/main/resources/templates/issues/detail.html` に「添付ファイル」カード（件数バッジ `N / 20 件`、0 件空状態、一覧［ファイル名ダウンロードリンク・サイズ・説明・アップロード者・登録日時・ダウンロードボタン］、およびアップロードフォーム［ファイル選択・説明・上限案内］）を `specs/026-issue-attachments/contracts/attachment-ui.md` に準拠して追加する（depends on T012, T013）
- [X] T015 [P] [US1] `backend/src/test/java/org/parfait/prjmgr/backend/service/IssueAttachmentServiceTest.java` を新規作成し、0 バイト拒否・10MB 超過拒否・20 件上限拒否・禁止拡張子（`html`/`svg`/`exe`）拒否・パストラバーサルファイル名無害化・`imagePreviewable` 判定・`IssueJournal` 自動記録を単体テストで検証する

---

## Phase 4: User Story 2 - 画像ファイルのインラインプレビュー表示 (Priority: P1)

**Goal**: PNG / JPEG / GIF / WebP の添付画像について、チケット詳細画面上でサムネイルプレビュー表示およびクリック原寸表示を行えるようにする

**Independent Test**: PNG 画像と PDF ファイルを添付したチケット詳細画面を開き、PNG のみインラインプレビューサムネイルが表示され、PDF は通常ダウンロード行となることで検証できる

### Implementation for User Story 2

- [X] T016 [US2] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` に `GET /issues/{id}/attachments/{attachmentId}/preview`（`inline=true` 中継）を追加する（depends on T012）
- [X] T017 [US2] `frontend/src/main/resources/templates/issues/detail.html` の添付ファイル一覧に、`imagePreviewable == true` 時のみ表示されるサムネイルプレビュー（`<img src="/issues/{id}/attachments/{attId}/preview">`、クリックで別タブ原寸表示）を追加する（depends on T014, T016）

---

## Phase 5: User Story 3 - 添付ファイルの削除と権限・セキュリティ保護 (Priority: P2)

**Goal**: 編集権限者による確認ダイアログ付き添付削除を提供し、非公開プロジェクトの厳格な閲覧制御・権限不足拒否・チケット削除連動を統合テストで検証する

**Independent Test**: 非公開プロジェクト非メンバーによる全操作が `403`、閲覧専用メンバーのアップロード／削除が `403`、編集権限者による削除＋履歴記録およびチケット削除連動が機能することで検証できる

### Implementation & Tests for User Story 3

- [X] T018 [US3] `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` に `POST /issues/{id}/attachments/{attachmentId}/delete` を追加し、`frontend/src/main/resources/templates/issues/detail.html` の各添付行へ確認ダイアログ付き「削除」ボタンを追加する（depends on T017）
- [X] T019 [P] [US3] `backend/src/test/java/org/parfait/prjmgr/backend/controller/IssueAttachmentControllerIntegrationTest.java` を新規作成し、未認証 `401`、非公開プロジェクト非メンバー `403`（一覧・ダウンロード・プレビュー・アップロード・削除）、閲覧専用メンバー `403`（アップロード・削除）、アップロード→一覧→画像インラインプレビュー（`inline` / `nosniff`）→非画像強制 `attachment`→日本語ファイル名ダウンロード→削除→変更履歴記録→チケット削除時連動削除を MockMvc 統合テストで検証する
- [X] T020 [P] [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueAttachmentFrontendTest.java` を新規作成し、チケット詳細での添付一覧・画像プレビュー表示／非画像非表示、アップロード、ダウンロード／プレビュー中継、および削除を MockMvc テストで検証する（既存 `IssueControllerTest` 等のモック互換も確認）

---

## Phase 6: Polish & Cross-Cutting Concerns（ドキュメント同期・品質ゲート）

**Purpose**: 設計ドキュメント一式を同期更新し、全モジュールのテスト・Checkstyle・Spotless・JaCoCo を検証する

- [X] T021 [P] `docs/02_table_design.md` に `issue_attachments` を追記し、`docs/03_interface.md`・`docs/04_display.md`・`docs/11_use_manual.md`・`docs/99_implement.md`・`docs/screens/SCR-12_issues_detail.md` へ添付ファイル機能を反映する
- [X] T022 `backend` および `frontend` の双方で `mvn spotless:apply test checkstyle:check spotless:check` を実行して違反・失敗 0 件を確認し、`specs/026-issue-attachments/quickstart.md` に沿った最終確認を行う

---

## Dependencies & Execution Order

### Phase Dependencies
- **Phase 1 (Setup)**: T001〜T004, T006 は並列実行可能。T005 は T003・T004 に依存
- **Phase 2 (Foundational)**: Phase 1 完了後に T007 / T008 → T009 → T011、T010 は並列可能
- **Phase 3–5 (US1 → US2 → US3)**: T013 / T015 / T019 / T020 は並列実行可能。`IssueController.java`（T012 → T016 → T018）および `detail.html`（T014 → T017 → T018）は順次統合
- **Phase 6 (Polish)**: T021（ドキュメント同期）と T022（品質ゲート）で完了
