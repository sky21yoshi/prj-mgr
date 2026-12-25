# Tasks: ニュース（お知らせ）＋マイページ連携

**Input**: Design documents from `/specs/033-project-news-mypage/`  
**Prerequisites**: `plan.md` (required), `spec.md` (required), `research.md`, `data-model.md`, `contracts/news-api.md`, `contracts/news-ui.md`, `quickstart.md`

**Tests**: 本プロジェクト憲法（Constitution III）に基づき、新機能の自動テスト（Backend 統合テスト・Frontend コントローラテスト）を各ユーザーストーリーに含める。

**Organization**: ユーザーストーリー単位（P1 → P2）でフェーズ分割し、各ストーリーが独立して実装・検証できるように構成する。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイル・未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`, `[US4]`）
- 各タスクに正確なファイルパスを明記する

---

## Phase 1: Setup（DDL・マイグレーション整備）

**Purpose**: データベーススキーマおよび冪等マイグレーション SQL の準備

- [X] T001 冪等なマイグレーション SQL（`news` / `news_comments` テーブルおよびインデックス、`data-model.md` の `News.project`, `News.title`, `News.summary`, `News.content`, `News.pinned`, `News.author`, `News.createdAt`, `News.updatedAt`, `NewsComment.news`, `NewsComment.user`, `NewsComment.content`, `NewsComment.createdAt`, `NewsComment.updatedAt` 定義準拠）を `DDL/11_create_news_tables.sql` に作成する
- [X] T002 `DDL/11_create_news_tables.sql` と同一のテーブル・インデックス定義を `DDL/01_create_tables.sql` へ同期追記する

---

## Phase 2: Foundational（エンティティ・リポジトリ・共通 DTO）

**Purpose**: 全ユーザーストーリーの土台となる永続化層・リポジトリ・REST 契約 DTO の構築

**⚠️ CRITICAL**: 本フェーズ完了後に各ユーザーストーリーの実装を開始する

- [X] T003 [P] `News` JPA エンティティを `backend/src/main/java/org/parfait/prjmgr/backend/entity/News.java` に作成する（`data-model.md` の `News.project`, `News.title`, `News.summary`, `News.content`, `News.pinned`, `News.author`, `News.createdAt`, `News.updatedAt` 制約準拠）
- [X] T004 [P] `NewsComment` JPA エンティティを `backend/src/main/java/org/parfait/prjmgr/backend/entity/NewsComment.java` に作成する（`data-model.md` の `NewsComment.news`, `NewsComment.user`, `NewsComment.content`, `NewsComment.createdAt`, `NewsComment.updatedAt` 制約準拠）
- [X] T005 [P] `NewsRepository`（`JpaSpecificationExecutor<News>`、活動タイムライン向け日時範囲検索クエリ含む）を `backend/src/main/java/org/parfait/prjmgr/backend/repository/NewsRepository.java` に作成する
- [X] T006 [P] `NewsCommentRepository`（ニュース別コメント昇順取得および複数ニュース ID 一括コメント件数集計クエリ含む）を `backend/src/main/java/org/parfait/prjmgr/backend/repository/NewsCommentRepository.java` に作成する
- [X] T007 [P] Backend ニュース系 DTO（`NewsRequest.java`, `NewsSummaryResponse.java`, `NewsDetailResponse.java`, `NewsCommentRequest.java`, `NewsCommentResponse.java`, `NewsPermissionResponse.java`）を `backend/src/main/java/org/parfait/prjmgr/backend/dto/` に作成する（`contracts/news-api.md` および `data-model.md` の `News.project`, `News.title`, `News.summary`, `News.content`, `News.pinned`, `NewsComment.content` 制約準拠）
- [X] T008 [P] Frontend ニュース系 DTO レコード（`NewsSummaryDto`, `NewsDetailDto`, `NewsCommentDto`, `NewsRequest`, `NewsCommentRequest`, `NewsPermissionDto`）を `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` に追加する

**Checkpoint**: 基盤（DDL・Entity・Repository・DTO）準備完了 — 各ユーザーストーリーの実装を開始可能

---

## Phase 3: User Story 1 - ニュース（お知らせ）の投稿・一覧・詳細閲覧・編集・削除 (Priority: P1) 🎯 MVP

**Goal**: プロジェクトニュースおよびシステム管理者専用の「システム全体のお知らせ」の投稿・一覧（ピン留め優先・新しい順・検索・ページング）・詳細（マークダウン描画）・編集・削除をエンドツーエンドで実現する

**Independent Test**: プロジェクトニュースおよびシステム全体のお知らせをマークダウンプレビュー付きで投稿し、横断一覧・プロジェクト別一覧でのピン留め優先ソート・キーワード／スコープ検索・検索条件保持・詳細描画・編集・確認ダイアログ付き削除が単独で検証できること

- [X] T009 [US1] `NewsService` にニュース一覧（横断・スコープ `ALL`/`GLOBAL`/`PROJECT`・プロジェクト別・キーワード検索・`pinned DESC, createdAt DESC, id DESC` ページング）・権限確認・詳細取得・作成・更新・削除ロジックを `backend/src/main/java/org/parfait/prjmgr/backend/service/NewsService.java` に実装する（`data-model.md` の `News.project`, `News.title`, `News.summary`, `News.content`, `News.pinned` バリデーションおよびロール権限チェック適用）
- [X] T010 [US1] `NewsController` に `GET /api/news`, `GET /api/news/permissions`, `GET /api/news/{id}`, `POST /api/news`, `PUT /api/news/{id}`, `DELETE /api/news/{id}` を `backend/src/main/java/org/parfait/prjmgr/backend/controller/NewsController.java` に実装する
- [X] T011 [P] [US1] `SearchFilterSessionStore` に `SCREEN_NEWS = "news"` および `projectNewsScreenKey(Long projectId)` を `frontend/src/main/java/org/parfait/prjmgr/frontend/web/SearchFilterSessionStore.java` に追加する
- [X] T012 [US1] `BackendApiClient` にニュース一覧・権限確認・詳細・作成・更新・削除の REST API 呼び出しメソッドを `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` に追加する
- [X] T013 [US1] Frontend `NewsController` に `/news`, `/projects/{projectId}/news`, `/news/new`, `/projects/{projectId}/news/new`, `/news/{id}`, `/news/{id}/edit`, 作成・更新・削除ハンドラ（検索条件保持・`MarkdownRenderer` によるサニタイズ描画・権限別表示制御フラグ連携）を `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/NewsController.java` に実装する
- [X] T014 [P] [US1] ニュース画面テンプレート（一覧 `list.html`・詳細 `detail.html`・作成／編集 `form.html`：マークダウン編集／プレビュー切替、ピン留めバッジ、「全体」ラベル、確認ダイアログ付き削除）を `frontend/src/main/resources/templates/news/` に作成する
- [X] T015 [P] [US1] 共通ヘッダー `frontend/src/main/resources/templates/fragments/layout.html`（`/news`）およびプロジェクト詳細 `frontend/src/main/resources/templates/projects/detail.html`（`/projects/{id}/news`）へ「お知らせ」ナビゲーション導線を追加する
- [X] T016 [US1] Backend 統合テスト `backend/src/test/java/org/parfait/prjmgr/backend/NewsIntegrationTest.java` および Frontend コントローラテスト `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/NewsControllerTest.java` を作成し、US1 の CRUD・システム全体／プロジェクト別・検索・ピン留め優先ソート・バリデーション・検索条件保持を検証する

**Checkpoint**: User Story 1（MVP）が単独で動作・テスト可能

---

## Phase 4: User Story 2 - マイページ（トップページ）への最新ニュース連携 (Priority: P1)

**Goal**: ログイン後のトップページ（マイページ）の上部サマリーカード直下に、閲覧可能な最新ニュース（システム全体＋プロジェクト横断）を最大 5 件表示する

**Independent Test**: 複数プロジェクト・システム全体のお知らせが混在する状態でマイページを開き、ピン留め優先・新しい順で最大 5 件・タイトル詳細リンク・プロジェクト名/全体ラベル・要約・投稿者・投稿日時・0 件時空状態・「すべて見る」リンクが既存マイページを壊さず動作することを単独検証できること

- [X] T017 [US2] `HomeController` の `index` メソッドを更新し、`apiClient.listNews(token, null, null, null, 0, 5)` で取得した最新 5 件を `latestNews` モデル属性へ設定する処理を `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/HomeController.java` に追加する
- [X] T018 [US2] `frontend/src/main/resources/templates/index.html` の上部サマリーカード直下に「最新のお知らせ」セクション（最大 5 件、タイトル詳細リンク、プロジェクト名または「全体」ラベル、ピン留めバッジ、要約、投稿者、投稿日時、0 件時空状態メッセージ、「すべて見る」リンク）を追加する
- [X] T019 [US2] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/HomeControllerTest.java` を更新し、マイページへの「最新のお知らせ」連携表示・0 件時の空状態表示・未ログイン時の非表示を検証するテストを追加する

**Checkpoint**: User Story 1 + User Story 2（マイページ連携）がエンドツーエンドで動作・テスト可能

---

## Phase 5: User Story 3 - ニュースへのコメント機能と活動タイムライン連携 (Priority: P2)

**Goal**: ニュース詳細画面でのコメント投稿・編集・削除（マークダウン描画・編集済み表示）および活動タイムラインへの `NEWS_CREATED` イベント連携を実現する

**Independent Test**: ニュース詳細画面でコメントの投稿・編集（編集済みラベル表示）・確認ダイアログ付き削除および一覧コメント件数反映が動作し、活動タイムラインにニュース投稿イベントが表示されて詳細画面へ遷移できることを単独検証できること

- [X] T020 [US3] `NewsService`（`backend/src/main/java/org/parfait/prjmgr/backend/service/NewsService.java`）および `NewsController`（`backend/src/main/java/org/parfait/prjmgr/backend/controller/NewsController.java`）にコメント投稿・編集・削除（`POST /api/news/{id}/comments`, `PUT /api/news/{id}/comments/{commentId}`, `DELETE /api/news/{id}/comments/{commentId}`、`data-model.md` の `NewsComment.content`, `NewsComment.updatedAt` 制約準拠）を実装する
- [X] T021 [P] [US3] `ActivityService`（`backend/src/main/java/org/parfait/prjmgr/backend/service/ActivityService.java`）に `TYPE_NEWS_CREATED = "NEWS_CREATED"` 定数およびニュース投稿イベント集約ロジック（`projectId` 指定時は対象プロジェクトのみ、未指定時は閲覧可能プロジェクト＋システム全体のお知らせ）を追加する
- [X] T022 [US3] `BackendApiClient`（`frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`）および Frontend `NewsController`（`frontend/src/main/java/org/parfait/prjmgr/frontend/controller/NewsController.java`）にコメント投稿・編集・削除ハンドラを追加する
- [X] T023 [P] [US3] `frontend/src/main/resources/templates/news/detail.html` にコメント一覧（サニタイズ済みマークダウン描画・編集済み表示・インライン編集フォーム・確認ダイアログ付き削除）およびコメント投稿フォームを追加する
- [X] T024 [P] [US3] 活動タイムライン画面 `frontend/src/main/resources/templates/activities/list.html` およびマイページ最近の活動 `frontend/src/main/resources/templates/index.html` で `NEWS_CREATED` 種別フィルタ・ラベル・`/news/{sourceId}` リンクを追加する
- [X] T025 [US3] `backend/src/test/java/org/parfait/prjmgr/backend/NewsIntegrationTest.java` および `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/NewsControllerTest.java` にコメント投稿・編集・削除・ニュース削除時カスケード削除および活動タイムライン `NEWS_CREATED` 連携のテストを追加する

**Checkpoint**: User Story 3（コメント＋活動タイムライン連携）が単独で動作・テスト可能

---

## Phase 6: User Story 4 - アクセス権限制御と非公開プロジェクト保護 (Priority: P2)

**Goal**: 非公開プロジェクトのニュース秘匿、システム全体のお知らせの管理者限定操作、閲覧専用ユーザーの操作ボタン非表示・API 拒否、および他者コメントの編集・削除権限制御を厳密に保証する

**Independent Test**: 公開／非公開プロジェクト・権限の異なるユーザー（未所属・閲覧のみ・編集可・プロジェクト管理者・システム管理者）を用いて、マイページ・一覧・詳細・作成・編集・削除・コメント・活動タイムラインの許可／拒否および UI ボタン非表示を網羅検証できること

- [X] T026 [US4] `backend/src/test/java/org/parfait/prjmgr/backend/NewsIntegrationTest.java` に権限マトリクステスト（非公開プロジェクト未参加ユーザーからの一覧・詳細・活動タイムライン・直接操作 403 拒否、一般ユーザーによるシステム全体お知らせ作成／編集／削除 403 拒否、閲覧専用ユーザーによる作成／編集／削除 403 拒否、一般メンバーによる他者コメント編集／削除 403 拒否、プロジェクト管理者による他者コメント削除許可）を追加し、必要に応じて `backend/src/main/java/org/parfait/prjmgr/backend/service/NewsService.java` の認可判定を補正する
- [X] T027 [US4] `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/NewsControllerTest.java` に閲覧専用ユーザーおよび非管理者での新規投稿・編集・削除・システム全体投稿選択肢の非表示制御テストを追加し、必要に応じて `frontend/src/main/resources/templates/news/` テンプレートの表示条件を補正する

**Checkpoint**: 全 4 ユーザーストーリーの権限制御およびセキュリティ境界が検証完了

---

## Phase 7: Polish & Cross-Cutting Concerns（ドキュメント同期・最終品質検証）

**Purpose**: プロジェクト設計書・画面仕様書の同期およびビルド・テスト・Lint・SpotBugs 総合確認

- [X] T028 [P] 設計ドキュメント一式（`docs/01_overview.md`, `docs/02_table_design.md`, `docs/03_interface.md`, `docs/04_display.md`, `docs/05_uml.md`, `docs/06_file.md`, `docs/11_use_manual.md`, `docs/99_implement.md`, `docs/screens/README.md`, 関連 `docs/screens/SCR-*.md`）をニュース＋マイページ連携の実装内容に合わせて同期更新する
- [X] T029 Backend / Frontend 両モジュールで `mvn clean test checkstyle:check spotless:check spotbugs:check` を実行し、`specs/033-project-news-mypage/quickstart.md` の検証基準を満たすことを確認する

---

## Dependencies & Execution Order

### Phase Dependencies

- **Setup (Phase 1: T001–T002)**: 即時開始可能
- **Foundational (Phase 2: T003–T008)**: Phase 1 完了後に開始（全ユーザーストーリーの前提）
- **User Story 1 (Phase 3: T009–T016)**: Phase 2 完了後に開始（MVP 中核）
- **User Story 2 (Phase 4: T017–T019)**: Phase 3 の T010 / T012（`GET /api/news` および `BackendApiClient.listNews`）完了後に開始可能
- **User Story 3 (Phase 5: T020–T025)**: Phase 3 の T009 / T010 / T013 / T014 完了後に開始可能
- **User Story 4 (Phase 6: T026–T027)**: Phase 3・Phase 5 完了後に権限制御の総合検証として実施
- **Polish (Phase 7: T028–T029)**: 全ユーザーストーリー完了後に実施

### Parallel Opportunities

- **Phase 2**: T003, T004, T005, T006, T007, T008 は別ファイルのため全件並列実行可能
- **Phase 3 (US1)**: T011（セッションストア）と Backend 実装（T009–T010）は並列可能、T014（テンプレート）と T015（ナビゲーション導線）は並列可能
- **Phase 5 (US3)**: T021（活動タイムライン Backend）は T020（コメント Backend）と並列可能、T023（詳細画面コメント UI）と T024（活動タイムライン UI）は並列可能

---

## Parallel Example: Foundational (Phase 2)

```text
並列実行可能:
- T003: backend/.../entity/News.java
- T004: backend/.../entity/NewsComment.java
- T005: backend/.../repository/NewsRepository.java
- T006: backend/.../repository/NewsCommentRepository.java
- T007: backend/.../dto/News*.java
- T008: frontend/.../dto/ApiDtos.java
```

---

## Implementation Strategy

### MVP First（User Story 1 + User Story 2）

1. Phase 1（DDL）＋ Phase 2（Entity / Repository / DTO）を完了
2. Phase 3（US1: ニュース CRUD・一覧・検索・詳細）を実装・テスト
3. Phase 4（US2: マイページ上部サマリー直下への最新 5 件連携）を実装・テスト
4. この時点で主要価値（お知らせ投稿〜マイページ自動周知）が完全に稼働

### Incremental Delivery

1. MVP（Phase 1〜4）完了後、Phase 5（US3: コメント機能＋活動タイムライン連携）を追加
2. Phase 6（US4: 権限マトリクス・UI ボタン非表示の網羅検証）を実施
3. Phase 7（`docs/` 同期＋全モジュールテスト・Checkstyle・Spotless・SpotBugs 最終確認）で完了

---

## Phase 8: Convergence

- [X] T030 `docs/05_uml.md`, `docs/06_file.md`, `docs/11_use_manual.md` にニュース（お知らせ）・コメント・マイページ連携・活動タイムライン連携の設計・ファイル一覧・利用手順を追記する per T028 (partial)
- [X] T031 `docs/screens/SCR-01_dashboard.md`, `docs/screens/SCR-08_projects_detail.md`, `docs/screens/SCR-23_activities.md` にマイページ「最新のお知らせ」セクション・プロジェクト詳細の「お知らせ」導線・活動タイムラインの `NEWS_CREATED` 種別および遷移リンクを反映する per T028 (partial)
