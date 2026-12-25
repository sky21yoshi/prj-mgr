# Tasks: 横断検索（チケット・Wiki・コメント・コミット・ニュース・ニュースコメント）

**Input**: Design documents from `/specs/034-global-search/`  
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/search-api.md`, `contracts/search-ui.md`, `quickstart.md`

**Tests**: 本プロジェクト憲法（Constitution III）に基づき、Backend 統合テストおよび Frontend 単体テスト（ハイライト XSS テスト・コントローラテスト）を含める。

**Organization**: ユーザーストーリー単位（P1 → P2）でフェーズ分割し、新規テーブルなしで既存 6 データソースを安全かつ高速に横断検索する。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）
- 各タスクに正確なファイルパスを明記する

---

## Phase 1: Foundational（リポジトリ拡張・共通 DTO・セッションキー）

**Purpose**: 全ユーザーストーリーの土台となる JPA Specification 基盤・REST 契約 DTO・検索条件キーの整備

**⚠️ CRITICAL**: 本フェーズ完了後に各ユーザーストーリーの実装を開始する

- [X] T001 [P] 既存 4 リポジトリ（`backend/src/main/java/org/parfait/prjmgr/backend/repository/WikiPageRepository.java`, `IssueJournalRepository.java`, `RepositoryCommitRepository.java`, `NewsCommentRepository.java`）に `JpaSpecificationExecutor` を追加する
- [X] T002 [P] Backend 横断検索 DTO（`GlobalSearchItemResponse.java`, `GlobalSearchResponse.java`）を `backend/src/main/java/org/parfait/prjmgr/backend/dto/` に作成する（`contracts/search-api.md` および `data-model.md` §4 準拠）
- [X] T003 [P] Frontend 横断検索 DTO（`GlobalSearchItemDto`, `GlobalSearchResponseDto`）を `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に追加する
- [X] T004 [P] `SearchFilterSessionStore` に `SCREEN_SEARCH = "search"` 定数を `frontend/src/main/java/org/parfait/prjmgr/frontend/web/SearchFilterSessionStore.java` へ追加する

**Checkpoint**: 基盤準備完了 — User Story 1〜3 の実装を開始可能

---

## Phase 2: User Story 1 - 6 種別の一括横断検索と詳細遷移 (Priority: P1) 🎯 MVP

**Goal**: 共通ヘッダーのクイック検索欄および `/search` 画面から、チケット・Wiki・チケットコメント・コミット・ニュース・ニュースコメントの 6 種別を一括横断検索し、安全に強調表示されたスニペットとリンクで各詳細画面へ直接遷移できるようにする

**Independent Test**: 6 種別すべてに共通キーワードを登録し、ヘッダー検索欄から `/search?q=...` を開いて全 6 種別のヒット表示・キーワード強調・各詳細リンク遷移・複数語 AND・タイトルのみ検索が動作することを単独検証できること

- [X] T005 [US1] `GlobalSearchService` を `backend/src/main/java/org/parfait/prjmgr/backend/service/GlobalSearchService.java` に実装する（6 種別の `Specification` 動的検索、`cb.like(..., '\\')` ワイルドカードエスケープ、種別別 `count(spec)` ファセット集計、最新最大 200 件統合ソート・20 件ページング、スニペット抜粋生成、`data-model.md` の `GlobalSearchQuery.q`, `GlobalSearchQuery.types`, `GlobalSearchQuery.projectId`, `GlobalSearchQuery.titleOnly`, `GlobalSearchQuery.page`, `GlobalSearchQuery.size` 制約準拠）
- [X] T006 [US1] Backend `GlobalSearchController`（`GET /api/search`）を `backend/src/main/java/org/parfait/prjmgr/backend/controller/GlobalSearchController.java` に実装する
- [X] T007 [P] [US1] HTML エスケープ先行の安全 `<mark>` ハイライト描画ヘルパー `frontend/src/main/java/org/parfait/prjmgr/frontend/service/SearchHighlightHelper.java` および単体テスト `frontend/src/test/java/org/parfait/prjmgr/frontend/service/SearchHighlightHelperTest.java` を作成する
- [X] T008 [US1] `BackendApiClient`（`frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`）に `globalSearch(...)` を追加し、Frontend `GlobalSearchController`（`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/GlobalSearchController.java`）に `GET /search`（検索条件保持・`?reset=1` クリア・ハイライト整形）を実装する
- [X] T009 [P] [US1] 横断検索画面テンプレート `frontend/src/main/resources/templates/search/index.html`（検索フォーム・6 種別チェックボックス・プロジェクト選択・タイトルのみ検索・種別別ファセット件数・200 件超過バナー・ハイライト済み結果一覧・6 種別詳細リンク・ページング）を作成する
- [X] T010 [P] [US1] 共通ヘッダー `frontend/src/main/resources/templates/fragments/layout.html` にログイン中ユーザー向けの「検索」リンク（`/search`）およびクイック検索入力欄（Enter で `/search?q=...` 遷移）を追加する

**Checkpoint**: User Story 1（MVP）がエンドツーエンドで動作可能

---

## Phase 3: User Story 2 - 種別・プロジェクト絞り込み、種別別件数、検索条件保持の検証 (Priority: P1)

**Goal**: 複数語 AND 検索・タイトルのみ検索・6 種別ファセット件数・プロジェクト絞り込み・検索条件セッション保持およびクリア動作を自動テストで完全に保証する

**Independent Test**: 複数種別・複数プロジェクトのデータを用いて、種別別件数バッジの正確性・種別絞り込み・プロジェクト絞り込み・`titleOnly`・詳細画面往復後の検索条件復元および `reset=1` クリアを単独検証できること

- [X] T011 [US2] Backend 統合テスト `backend/src/test/java/org/parfait/prjmgr/backend/GlobalSearchIntegrationTest.java` を作成し、6 種別一括検索・複数語 AND（最大 5 語）・`titleOnly`（タイトル系 3 種別限定）・種別別ファセット件数・プロジェクト絞り込み・空キーワード・200 文字超過 400・ワイルドカード記号（`%`, `_`, `\`）安全検索を検証する
- [X] T012 [US2] Frontend コントローラテスト `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/GlobalSearchControllerTest.java` を作成し、検索画面表示・種別／プロジェクト／`titleOnly` 絞り込み・検索条件セッション保存／復元／`reset=1` クリア・空検索状態・6 種別遷移先リンク・200 件超過バナーを検証する

**Checkpoint**: User Story 1 + User Story 2 の機能および自動テストが完了

---

## Phase 4: User Story 3 - アクセス権限制御と非公開プロジェクト保護 (Priority: P2)

**Goal**: 非公開プロジェクトの 6 種別データが未権限ユーザーの検索結果・種別別件数に一切露出しないこと、および未ログイン保護・XSS 防止を自動テストで厳密に保証する

**Independent Test**: 非公開プロジェクトに固有キーワードを含む 6 種別データを登録し、未参加ユーザーで検索した際に結果 0 件・全ファセット 0 件・プロジェクト直接指定 403 となり、未ログインは `/login` へリダイレクトされることを単独検証できること

- [X] T013 [US3] `backend/src/test/java/org/parfait/prjmgr/backend/GlobalSearchIntegrationTest.java` に権限保護テスト（非公開プロジェクト未参加ユーザーからの 6 種別ヒット 0 件・ファセット件数 0 件、非公開プロジェクト ID 直接指定の 403 拒否、システム全体のお知らせおよびコメントの閲覧可能確認、未ログイン 401 拒否）を追加し、必要に応じて `GlobalSearchService.java` の認可判定を補正する
- [X] T014 [US3] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/GlobalSearchControllerTest.java` に未ログイン時の `/login` リダイレクトおよび HTML/スクリプト文字列を含む検索結果・キーワードの安全エスケープ検証テストを追加する

**Checkpoint**: 全 3 ユーザーストーリーのセキュリティ・権限境界・XSS 防止が検証完了

---

## Phase 5: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質検証）

**Purpose**: 設計書・画面設計書一式の同期更新および両モジュールのビルド・テスト・Lint・SpotBugs 総合確認

- [X] T015 [P] 設計ドキュメント一式（`docs/03_interface.md`, `docs/04_display.md`, `docs/05_uml.md`, `docs/06_file.md`, `docs/11_use_manual.md`, `docs/99_implement.md`, `docs/screens/README.md`, `docs/screens/SCR-29_search.md`）を横断検索の実装内容に合わせて同期更新する
- [X] T016 Backend / Frontend 両モジュールで `mvn clean test checkstyle:check spotless:check spotbugs:check` を実行し、`specs/034-global-search/quickstart.md` の検証基準を満たすことを確認する

---

## Dependencies & Execution Order

- **Phase 1 (T001–T004)**: 即時開始可能（全 4 タスク並列可能）
- **Phase 2 (T005–T010)**: Phase 1 完了後に開始（T007, T009, T010 は他ファイルと並列可能）
- **Phase 3 (T011–T012)**: Phase 2 完了後に実施（T011 と T012 は並列可能）
- **Phase 4 (T013–T014)**: Phase 3 完了後に実施（T013 と T014 は並列可能）
- **Phase 5 (T015–T016)**: 全ユーザーストーリー完了後に実施

## Implementation Strategy

- **MVP First**: Phase 1 + Phase 2（`T001`〜`T010`）で 6 種別横断検索・ヘッダークイック検索欄・安全ハイライト描画が動作可能。
- **Incremental Verification**: Phase 3（機能・条件保持テスト）→ Phase 4（非公開プロジェクト保護・XSS テスト）→ Phase 5（全ドキュメント同期＋両モジュール最終検証）で完了。
