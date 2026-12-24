---
description: "Wiki（ドキュメント・議事録管理）の実装（031-project-wiki）タスクリスト"
---

# Tasks: Wiki（ドキュメント・議事録管理）の実装

**Input**: Design documents from `/specs/031-project-wiki/`
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/wiki-api.md`, `quickstart.md`

**Tests**: 本リポジトリの憲法（Constitution III）に基づき、Backend 統合テスト・差分単体テスト・Frontend MockMvc テスト・Wiki リンクプリプロセッサ単体テストを含めます。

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

**Purpose**: `wiki_pages` および `wiki_page_revisions` テーブルを定義し、新規構築および既存 DB 向けマイグレーションの整合を確保する

- [X] T001 [P] `DDL/01_create_tables.sql` へ `wiki_pages`・`wiki_page_revisions` テーブルおよびインデックス定義を追加する（`data-model.md` セクション 1 準拠） in `DDL/01_create_tables.sql`
- [X] T002 [P] 既存 DB 向け冪等マイグレーション SQL（`CREATE TABLE IF NOT EXISTS` / `CREATE INDEX IF NOT EXISTS`）を作成する in `DDL/10_create_wiki_tables.sql`

---

## Phase 2: Foundational (エンティティ・リポジトリ・DTO・API クライアント基盤)

**Purpose**: 全ユーザーストーリーで共通利用するエンティティ・リポジトリ・DTO 群・Frontend API クライアントを整備する

**⚠️ CRITICAL**: Phase 2 完了後にユーザーストーリー実装（Phase 3〜5）を開始する

- [X] T003 [P] `WikiPage` エンティティを作成する（`data-model.md` の `WikiPage.project`, `WikiPage.parent`, `WikiPage.title`, `WikiPage.content`, `WikiPage.version`, `WikiPage.author`, `WikiPage.updatedBy`, `WikiPage.createdAt`, `WikiPage.updatedAt` 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/entity/WikiPage.java`
- [X] T004 [P] `WikiPageRevision` エンティティを作成する（`data-model.md` の `WikiPageRevision.wikiPage`, `WikiPageRevision.version`, `WikiPageRevision.title`, `WikiPageRevision.content`, `WikiPageRevision.changeComment`, `WikiPageRevision.author`, `WikiPageRevision.createdAt` 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/entity/WikiPageRevision.java`
- [X] T005 [P] `WikiPageRepository`（プロジェクト別取得・タイトル重複検索・子ページ取得・親参照一括解除 `clearParentReference`）を作成する（depends on T003） in `backend/src/main/java/org/parfait/prjmgr/backend/repository/WikiPageRepository.java`
- [X] T006 [P] `WikiPageRevisionRepository`（ページ別版番号降順取得・特定版取得・活動タイムライン期間取得）を作成する（depends on T004） in `backend/src/main/java/org/parfait/prjmgr/backend/repository/WikiPageRevisionRepository.java`
- [X] T007 [P] Backend Wiki DTO 群（`WikiPageRequest`［`data-model.md` の `WikiPageRequest.title`, `WikiPageRequest.content`, `WikiPageRequest.parentId`, `WikiPageRequest.changeComment`, `WikiPageRequest.expectedVersion` 準拠］、`WikiPageListItemResponse`, `WikiPageResponse`, `WikiRevisionResponse`, `WikiDiffLine`［`data-model.md` の `WikiDiffLine.type` 準拠］, `WikiDiffResponse`）を作成する in `backend/src/main/java/org/parfait/prjmgr/backend/dto/WikiPageRequest.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/WikiPageListItemResponse.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/WikiPageResponse.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/WikiRevisionResponse.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/WikiDiffLine.java`, `backend/src/main/java/org/parfait/prjmgr/backend/dto/WikiDiffResponse.java`
- [X] T008 [P] Frontend `ApiDtos` へ Wiki 用 DTO 群（`WikiBreadcrumbDto`, `WikiPageListItemDto`, `WikiPageDto`, `WikiPageRequest`, `WikiRevisionDto`, `WikiDiffLineDto`, `WikiDiffDto`）を追加する（`data-model.md` セクション 2 準拠） in `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java`
- [X] T009 Frontend `BackendApiClient` へ Wiki API 呼び出しメソッド群（`listWikiPages`, `getWikiPage`, `createWikiPage`, `updateWikiPage`, `deleteWikiPage`, `listWikiRevisions`, `getWikiRevision`, `diffWikiRevisions`, `restoreWikiRevision`, `exportWikiPage`）を追加する（`contracts/wiki-api.md` セクション 1 準拠、depends on T008） in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: DB・エンティティ・リポジトリ・DTO・API 通信基盤が整い、各ユーザーストーリーの実装を開始可能

---

## Phase 3: User Story 1 - プロジェクト単位の Wiki ページ作成・閲覧・編集と階層整理 (Priority: P1) 🎯 MVP

**Goal**: プロジェクト単位で Wiki ページの作成・閲覧・編集（マークダウン編集／プレビュー切替・サニタイズ）、階層ツリー一覧、キーワード検索、パンくず・子ページ一覧、および `[[ページタイトル]]` Wiki リンクを提供する

**Independent Test**: プロジェクト内で親ページ・子ページを作成し、一覧の階層表示・キーワード検索・詳細画面のマークダウン描画・パンくず・`[[ページタイトル]]` リンク・本文編集が単独動作することを検証できる

### Implementation for User Story 1

- [X] T010 [US1] Backend `WikiService` にプロジェクト別一覧（階層ツリー DFS 整列・深さ算出・`q` タイトル／本文検索）、詳細取得（パンくず・子ページ・`canEdit`/`canDelete` 算出）、新規作成（タイトル一意・親ページ同一プロジェクト検証・第 1 版自動記録）、更新（`WikiPageRequest.expectedVersion` 楽観ロック検証・循環参照検証・変更なし判定 `unchanged`・新版記録）を実装する（`data-model.md` セクション 3 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/service/WikiService.java`
- [X] T011 [US1] Backend `WikiController` に `GET/POST /api/projects/{projectId}/wiki` および `GET/PUT /api/projects/{projectId}/wiki/{pageId}` エンドポイントを追加する（`contracts/wiki-api.md` セクション 1 準拠、depends on T010） in `backend/src/main/java/org/parfait/prjmgr/backend/controller/WikiController.java`
- [X] T012 [P] [US1] Frontend `WikiLinkPreprocessor` を作成し、コードフェンスおよびインラインコード外の `[[ページタイトル]]` を同一プロジェクト内の既存ページリンクまたは新規作成リンクへ変換してから既存 `MarkdownRenderer` へ渡せるようにする（`research.md` セクション 4 準拠） in `frontend/src/main/java/org/parfait/prjmgr/frontend/service/WikiLinkPreprocessor.java`
- [X] T013 [US1] Frontend `WikiController` に一覧（`GET /projects/{projectId}/wiki`）、新規作成（`GET/POST /projects/{projectId}/wiki/new`, `POST /projects/{projectId}/wiki`）、詳細（`GET /projects/{projectId}/wiki/{pageId}`）、編集（`GET/POST /projects/{projectId}/wiki/{pageId}/edit`）ハンドラを実装する（`contracts/wiki-api.md` セクション 2 準拠、depends on T012） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/WikiController.java`
- [X] T014 [P] [US1] Frontend の Wiki 一覧・詳細・作成／編集テンプレート（`list.html`, `detail.html`, `form.html`：既存 `data-markdown-editor` 再利用）を作成し、`projects/detail.html` へ「Wiki」ナビゲーションボタンを追加する in `frontend/src/main/resources/templates/wiki/list.html`, `frontend/src/main/resources/templates/wiki/detail.html`, `frontend/src/main/resources/templates/wiki/form.html`, `frontend/src/main/resources/templates/projects/detail.html`

**Checkpoint**: User Story 1（MVP：Wiki 一覧・検索・階層・作成・閲覧・編集・Wiki リンク）が動作可能

---

## Phase 4: User Story 2 - 版管理（更新履歴・過去版閲覧・差分比較・復元）とページ削除 (Priority: P2)

**Goal**: 版履歴一覧・過去版閲覧・2 版間の行単位差分比較・過去版復元（新版作成）、および子ページの親設定を自動解除する安全なページ削除を提供する

**Independent Test**: 複数回編集したページの履歴一覧・過去版閲覧・2 版差分表示・過去版復元（新版生成）と、親ページ削除時に子ページがルート階層へ移行することを単独検証できる

### Implementation for User Story 2

- [X] T015 [P] [US2] Backend `WikiDiffService` を作成し、LCS による行単位差分計算（`data-model.md` の `WikiDiffLine.type` 準拠、旧／新行番号付与、大規模行数ガード付き）を実装する（`research.md` セクション 3 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/service/WikiDiffService.java`
- [X] T016 [US2] Backend `WikiService` および `WikiController` へ版履歴一覧（`GET .../revisions`）、過去版詳細（`GET .../revisions/{version}`）、2 版間差分（`GET .../diff`）、過去版復元（`POST .../revisions/{version}/restore`）、および子ページ保護付き削除（`DELETE .../{pageId}`）を追加する（`data-model.md` セクション 3・`contracts/wiki-api.md` 準拠、depends on T015） in `backend/src/main/java/org/parfait/prjmgr/backend/service/WikiService.java`, `backend/src/main/java/org/parfait/prjmgr/backend/controller/WikiController.java`
- [X] T017 [US2] Frontend `WikiController` へ版履歴一覧・過去版閲覧・2 版間差分表示・過去版復元 POST・ページ削除 POST ハンドラを追加する（`contracts/wiki-api.md` セクション 2 準拠） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/WikiController.java`
- [X] T018 [P] [US2] Frontend の版履歴・過去版閲覧テンプレート（`revisions.html`）および 2 版差分比較テンプレート（`diff.html`）を作成し、`detail.html` へ履歴リンク・確認ダイアログ付き削除ボタンを連携する in `frontend/src/main/resources/templates/wiki/revisions.html`, `frontend/src/main/resources/templates/wiki/diff.html`, `frontend/src/main/resources/templates/wiki/detail.html`

**Checkpoint**: User Story 1 + User Story 2（Wiki 編集＋版履歴・差分・復元・安全削除）が動作可能

---

## Phase 5: User Story 3 - アクセス権限制御・同時編集保護・活動連携・エクスポート (Priority: P3)

**Goal**: 活動タイムラインへの `WIKI_UPDATED` 連携、単一ページの `.md` エクスポートを提供し、権限制御・同時編集保護・Wiki リンク XSS 防御を含む全機能を自動テストで完全検証する

**Independent Test**: 公開／非公開プロジェクトと権限別ユーザーでの制御、古い `expectedVersion` での 409 競合拒否、活動タイムラインへの「Wiki更新」表示とリンク、`.md` ダウンロード、および自動テスト全合格を検証できる

### Implementation for User Story 3

- [X] T019 [US3] Backend `WikiService`・`WikiController` へマークダウンエクスポート（`GET /api/projects/{projectId}/wiki/{pageId}/export`）を追加し、`ActivityService` へ `WIKI_UPDATED` イベント集約を追加する（`research.md` セクション 6・`contracts/wiki-api.md` 準拠） in `backend/src/main/java/org/parfait/prjmgr/backend/service/WikiService.java`, `backend/src/main/java/org/parfait/prjmgr/backend/controller/WikiController.java`, `backend/src/main/java/org/parfait/prjmgr/backend/service/ActivityService.java`
- [X] T020 [US3] Frontend `WikiController` へ `.md` エクスポートハンドラ（`GET /projects/{projectId}/wiki/{pageId}/export`）を追加し、`ActivityController` および `templates/activities/index.html` へ `WIKI_UPDATED` 種別フィルタ・バッジ・Wiki 詳細リンクを追加する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/WikiController.java`, `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ActivityController.java`, `frontend/src/main/resources/templates/activities/index.html`

### Tests for User Stories 1–3

- [X] T021 [P] [US3] Backend 差分単体テスト `WikiDiffServiceTest`（追加・削除・変更なし・空本文・改行差異）を作成する in `backend/src/test/java/org/parfait/prjmgr/backend/service/WikiDiffServiceTest.java`
- [X] T022 [P] [US3] Backend 統合テスト `WikiIntegrationTest`（CRUD・タイトル重複 409・親階層＆循環参照 400・変更なし保存・楽観ロック競合 409・版履歴／過去版閲覧／差分／復元・親削除時の子ページ保護・権限マトリクス［閲覧のみ／開発者／管理者／システム管理者／非公開 PJ 外／未認証］・`.md` エクスポート・`ActivityService` `WIKI_UPDATED` 連携）を作成する in `backend/src/test/java/org/parfait/prjmgr/backend/WikiIntegrationTest.java`
- [X] T023 [P] [US3] Frontend 単体テスト `WikiLinkPreprocessorTest`（既存／未作成リンク変換・コードブロック内無視・XSS 無害化）および MockMvc テスト `WikiControllerTest`（一覧・検索・詳細・作成／編集・変更なし・競合エラー・履歴・差分・復元・削除・エクスポート・権限別ボタン制御）を作成する in `frontend/src/test/java/org/parfait/prjmgr/frontend/service/WikiLinkPreprocessorTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/WikiControllerTest.java`

**Checkpoint**: 全ユーザーストーリー（US1〜US3）の動作およびセキュリティ境界が自動テストで検証済み

---

## Phase 6: Polish & Cross-Cutting Concerns (ドキュメント同期・品質ゲート)

**Purpose**: 設計ドキュメント一式を同期し、Backend・Frontend 両モジュールのテスト・Checkstyle・Spotless 品質ゲートを通過させる

- [X] T024 [P] テーブル定義書・API 仕様書・画面レイアウト定義書・画面詳細設計書（目次・プロジェクト詳細・活動・新規 SCR-26）・利用マニュアルを更新する in `docs/02_table_design.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/README.md`, `docs/screens/SCR-08_projects_detail.md`, `docs/screens/SCR-23_activities.md`, `docs/screens/SCR-26_wiki.md`, `docs/11_use_manual.md`
- [X] T025 Backend・Frontend 両モジュールで `mvn spotless:apply test checkstyle:check spotless:check` を実行し、全テスト合格・Checkstyle 違反 0 件・Spotless 準拠を確認する（`quickstart.md` 検証） in `backend/pom.xml`, `frontend/pom.xml`

---

## Dependencies & Execution Order

- **Phase 1 (Setup)**: T001・T002 並列可
- **Phase 2 (Foundational)**: Phase 1 後（T003・T004・T007・T008 並列可 → T005・T006・T009）
- **Phase 3 (US1 - P1 MVP)**: Phase 2 完了後（Backend T010→T011、Frontend T012→T013・T014）
- **Phase 4 (US2 - P2)**: Phase 3 完了後（Backend T015→T016、Frontend T017・T018）
- **Phase 5 (US3 - P3)**: Phase 4 完了後（実装 T019→T020、テスト T021・T022・T023 並列可）
- **Phase 6 (Polish)**: Phase 5 完了後（T024 → T025）

## Implementation Strategy

- **MVP First**: Phase 1〜3（T001〜T014）完了時点でプロジェクト単位の Wiki 一覧・検索・階層・作成・閲覧・編集・Wiki リンクが単独動作可能。
- **Incremental Delivery**: Phase 4（版履歴・差分・復元・安全削除）→ Phase 5（活動連携・エクスポート・全テスト）→ Phase 6（設計書同期・品質ゲート）の順に段階的に仕上げる。

---

## Phase 7: Convergence

- [X] T026 閲覧専用ユーザーに対して Wiki 一覧画面の「新規ページ作成」ボタンを非表示にし、直接 `/new`・`/{pageId}/edit` へアクセスした場合も権限チェックで拒否するよう Backend の権限判定レスポンス（例: `GET /api/projects/{projectId}/wiki/permissions` または一覧取得時の権限情報）と Frontend `WikiController`・`templates/wiki/list.html`・自動テスト（`WikiIntegrationTest` / `WikiControllerTest`）を補完する per US3/AC2, FR-010 (partial)
