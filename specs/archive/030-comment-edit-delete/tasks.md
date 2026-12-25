---
description: "コメントの削除・編集機能の実装（030-comment-edit-delete）タスクリスト"
---

# Tasks: コメントの削除・編集機能の実装

**Input**: Design documents from `/specs/030-comment-edit-delete/`
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/comment-api.md`, `quickstart.md`

**Tests**: 本リポジトリの憲法（Constitution III）に基づき、Backend 統合テスト・Frontend MockMvc テストを含めます。

**Organization**: ユーザーストーリー単位（P1 → P2 → P3）で独立実装・独立検証できるよう構成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）
- すべてのタスクに対象ファイルパスを明記

## Path Conventions

- **DDL**: `DDL/`
- **Backend**: `backend/src/main/java/org/parfait/prjmgr/backend/` / `backend/src/test/java/org/parfait/prjmgr/backend/`
- **Frontend**: `frontend/src/main/java/org/parfait/prjmgr/frontend/` / `frontend/src/main/resources/` / `frontend/src/test/java/org/parfait/prjmgr/frontend/`
- **Docs**: `docs/`

---

## Phase 1: Setup (データベース・マイグレーション整備)

**Purpose**: `issue_journals` へ `updated_at` カラムを追加し、新規構築および既存 DB 向けマイグレーションの整合を確保する

- [X] T001 [P] `DDL/01_create_tables.sql` の `issue_journals` テーブル定義へ `updated_at TIMESTAMPTZ` を追加する（`data-model.md` セクション 1 準拠） in `DDL/01_create_tables.sql`
- [X] T002 [P] 既存 DB 向け冪等マイグレーション SQL（`ALTER TABLE issue_journals ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;`）を作成する in `DDL/09_add_issue_journal_updated_at.sql`

---

## Phase 2: Foundational (エンティティ・DTO・認可補助・API クライアント基盤)

**Purpose**: 全ユーザーストーリーで共通利用するエンティティ拡張・DTO 拡張・認可判定メソッド・Frontend API クライアントを整備する

**⚠️ CRITICAL**: Phase 2 完了後にユーザーストーリー実装（Phase 3〜5）を開始する

- [X] T003 [P] `IssueJournal` エンティティへ `updatedAt` フィールドおよび getter/setter を追加する（`data-model.md` の `IssueJournal.updatedAt` 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/entity/IssueJournal.java`
- [X] T004 [P] `AuthorizationService` へ非例外のプロジェクト権限判定メソッド `hasProjectPermission(Long projectId, Long userId, String permission)` を追加する in `backend/src/main/java/org/parfait/prjmgr/backend/service/AuthorizationService.java`
- [X] T005 `IssueJournalResponse` へ `updatedAt` と `editable` を追加し、既存コンストラクタ互換を維持する（`data-model.md` の `IssueJournalResponse.updatedAt`, `IssueJournalResponse.editable` 準拠、depends on T003） in `backend/src/main/java/org/parfait/prjmgr/backend/dto/IssueJournalResponse.java`
- [X] T006 [P] Frontend の `ApiDtos.IssueJournalDto` へ `updatedAt` と `editable` を追加し、既存コンストラクタ互換を維持する（`data-model.md` セクション 3 準拠） in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [X] T007 Frontend の `BackendApiClient` へ `updateJournal(token, issueId, journalId, notes)`（`PUT`）および `deleteJournal(token, issueId, journalId)`（`DELETE`）を追加する（`contracts/comment-api.md` 準拠、depends on T006） in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: DB・エンティティ・DTO・認可・API 通信基盤が整い、各ユーザーストーリーの実装を開始可能

---

## Phase 3: User Story 1 - 投稿済みコメントの編集 (Priority: P1) 🎯 MVP

**Goal**: 権限保持者がチケット詳細画面内のインライン編集フォーム（マークダウン編集／プレビュー切替付き）でコメントを編集・保存し、編集済み日時表示およびマークダウン描画を即時反映できるようにする

**Independent Test**: コメント投稿後に投稿者本人で編集・プレビュー・保存を行い、本文更新・`updatedAt` 記録・「（編集済み: 日時）」表示・空文字エラー拒否を単独検証できる

### Implementation for User Story 1

- [X] T008 [US1] Backend の `IssueService` に `findJournals` での `editable` フラグ付与および `updateJournal(issueId, journalId, request, userId)` を実装する（チケット所属一致 404、コメント本文存在 400、新 `IssueJournalRequest.notes` 非空白検証 400、操作権限検証 403、`IssueJournal.updatedAt` 記録、`data-model.md` セクション 4 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T009 [US1] Backend の `IssueController` に `PUT /api/issues/{issueId}/journals/{journalId}` エンドポイントを追加する（`@Valid @RequestBody IssueJournalRequest`、`contracts/comment-api.md` 準拠、depends on T008） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java`
- [X] T010 [US1] Frontend の `IssueController` に `POST /issues/{id}/journals/{journalId}/edit` ハンドラ（空白チェック・`apiClient.updateJournal` 呼び出し・成功／エラーフラッシュ付きリダイレクト）を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java`
- [X] T011 [US1] Frontend の `templates/issues/detail.html` に、編集済み表示（「（編集済み: 日時）」）、`j.editable` 時のみ表示する「編集」ボタン、および既存 `data-markdown-editor` を再利用したインライン編集フォーム（保存・キャンセル開閉 JS 付き）を追加する in `frontend/src/main/resources/templates/issues/detail.html`

**Checkpoint**: User Story 1（MVP：コメント編集・プレビュー・編集済み表示）が動作可能

---

## Phase 4: User Story 2 - 投稿済みコメントの削除と属性変更履歴の保護 (Priority: P2)

**Goal**: 確認ダイアログ付きでコメントを削除でき、コメントのみの履歴はレコード削除、属性変更差分付き履歴は差分を保持してコメント本文のみ消去する

**Independent Test**: コメントのみ履歴と属性変更＋コメント履歴の 2 種を削除し、前者は一覧から除去、後者は属性変更差分が保持されてコメント本文のみ消去されることを単独検証できる

### Implementation for User Story 2

- [X] T012 [US2] Backend の `IssueService` に `deleteJournal(issueId, journalId, userId)` を実装し、所属・コメント本文存在・権限を検証のうえ、属性差分が空なら物理削除、属性差分があれば `notes = null`・`updatedAt = null` で更新して差分を保護する（`data-model.md` セクション 4 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java`
- [X] T013 [US2] Backend の `IssueController` に `DELETE /api/issues/{issueId}/journals/{journalId}`（`204 No Content`）エンドポイントを追加する（depends on T012） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java`
- [X] T014 [US2] Frontend の `IssueController` に `POST /issues/{id}/journals/{journalId}/delete` ハンドラ（`apiClient.deleteJournal` 呼び出し・成功／エラーフラッシュ付きリダイレクト）を追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java`
- [X] T015 [US2] Frontend の `templates/issues/detail.html` に、`j.editable` 時のみ表示する確認ダイアログ付き「削除」ボタン（POST フォーム）を追加する in `frontend/src/main/resources/templates/issues/detail.html`

**Checkpoint**: User Story 1 + User Story 2（コメント編集＋監査証跡保護付き削除）が動作可能

---

## Phase 5: User Story 3 - 操作権限の厳格な制御とセキュリティ保護 (Priority: P3)

**Goal**: 投稿者本人・プロジェクト管理者・システム管理者のみが編集・削除でき、他ユーザー・非公開プロジェクト外ユーザー・不整合チケット ID・コメントなし履歴を確実に拒否することをテストで完全検証する

**Independent Test**: 5 パターンの権限ユーザーおよび境界ケース（属性差分保護・別チケット ID・空白本文・削除済み対象・UI ボタン表示制御）を自動テストで完全検証できる

### Tests for User Stories 1–3

- [X] T016 [P] [US3] Backend 統合テスト `IssueCommentEditDeleteIntegrationTest` を作成し、本人／プロジェクト管理者／システム管理者の編集・削除成功、一般他メンバー 403、非公開 PJ 外 403、別チケット ID 404、空白・コメントなし履歴 400、コメントのみ削除 vs 属性差分保持、`updatedAt`・`editable` フラグ、未認証 401 を検証する in `backend/src/test/java/org/parfait/prjmgr/backend/IssueCommentEditDeleteIntegrationTest.java`
- [X] T017 [P] [US3] Frontend MockMvc テスト `IssueCommentEditDeleteTest` を作成し、`editable=true/false` に応じた編集・削除ボタンとインラインフォーム表示、`updatedAt` あり時の編集済み表示、編集・削除 POST 成功リダイレクト、空白入力エラー、API エラー（403/404）ハンドリングを検証する in `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueCommentEditDeleteTest.java`

**Checkpoint**: 全ユーザーストーリー（US1〜US3）の動作およびセキュリティ境界がテストで検証済み

---

## Phase 6: Polish & Cross-Cutting Concerns (ドキュメント同期・品質ゲート)

**Purpose**: 設計ドキュメントを同期し、Backend・Frontend 両モジュールのテスト・Checkstyle・Spotless 品質ゲートを通過させる

- [X] T018 [P] テーブル定義書・API 仕様書・画面レイアウト定義書・チケット詳細画面詳細設計書・利用マニュアルを更新する in `docs/02_table_design.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/SCR-12_issues_detail.md`, `docs/11_use_manual.md`
- [X] T019 Backend・Frontend 両モジュールで `mvn spotless:apply clean test checkstyle:check spotless:check` を実行し、全テスト合格・Checkstyle 違反 0 件・Spotless 準拠を確認する（`quickstart.md` 検証） in `backend/pom.xml`, `frontend/pom.xml`

---

## Dependencies & Execution Order

- **Phase 1 (Setup)**: T001・T002 並列可
- **Phase 2 (Foundational)**: Phase 1 後（T003・T004・T006 並列可 → T005・T007）
- **Phase 3 (US1 - P1 MVP)**: Phase 2 完了後（Backend T008→T009、Frontend T010・T011）
- **Phase 4 (US2 - P2)**: Phase 3 完了後（Backend T012→T013、Frontend T014・T015）
- **Phase 5 (US3 - P3)**: Phase 4 完了後（T016・T017 並列可）
- **Phase 6 (Polish)**: Phase 5 完了後（T018 → T019）
