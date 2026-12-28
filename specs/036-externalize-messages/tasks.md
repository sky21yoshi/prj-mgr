---
description: "プログラム内メッセージの外部ファイル化・多言語対応（036-externalize-messages）の実装タスク一覧"
---

# Tasks: プログラム内メッセージの外部ファイル化・多言語対応

**Input**: Design documents from `/specs/036-externalize-messages/`

**Prerequisites**: `plan.md`, `spec.md`, `research.md`, `data-model.md`, `contracts/i18n-contract.md`, `quickstart.md`

**Tests**: プロジェクト憲法（III. テスト・品質ゲートの遵守）および US3 に従い、両モジュールのカタログ整合性テスト・日英切替テストを作成・実行します。

**Organization**: ユーザーストーリー（US1〜US3）および機能領域単位で段階的に実装・検証できる順序に編成しています。

## Format: `[ID] [P?] [Story] Description`

- **[P]**: 並列実行可能（異なるファイルかつ未完了タスクへの依存なし）
- **[Story]**: 対応するユーザーストーリー（`[US1]`, `[US2]`, `[US3]`）

---

## Phase 1: Setup (i18n 基盤設定・カタログ雛形)

**Purpose**: Backend・Frontend の UTF-8 `MessageSource` 設定と日英メッセージカタログ雛形を整備する

- [X] T001 [P] Backend 設定ファイルに `spring.messages`（`encoding=UTF-8`, `fallback-to-system-locale=false`, `use-code-as-default-message=true`）を追加する in `backend/src/main/resources/application.yml`
- [X] T002 [P] Frontend 設定ファイルに `spring.messages`（`encoding=UTF-8`, `fallback-to-system-locale=false`, `use-code-as-default-message=true`）を追加する in `frontend/src/main/resources/application.yml`
- [X] T003 [P] Backend の既定（`ja`）および英語（`en`）メッセージカタログ雛形を `data-model.md` の配置ファイル・キー命名規則（`<domain>.<category>.<detail>`）・UTF-8 制約に従って作成する in `backend/src/main/resources/messages.properties` および `backend/src/main/resources/messages_en.properties`
- [X] T004 [P] Frontend の既定（`ja`）および英語（`en`）メッセージカタログ雛形を `data-model.md` の配置ファイル・キー命名規則・UTF-8 制約に従って作成する in `frontend/src/main/resources/messages.properties` および `frontend/src/main/resources/messages_en.properties`

---

## Phase 2: Foundational (ロケール解決・共通ヘルパー・言語伝播)

**Purpose**: 両モジュールのロケール解決、共通メッセージ解決ヘルパー、および Frontend → Backend 間の `Accept-Language` 自動伝播を実装する

**⚠️ CRITICAL**: 本フェーズ完了後に各ユーザーストーリーの実装を開始する

- [X] T005 [P] Backend に `AcceptHeaderLocaleResolver`（既定 `ja`、対応 `ja`/`en`）と `LocalValidatorFactoryBean#setValidationMessageSource(messageSource)` 統合設定を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/config/MessageConfig.java`
- [X] T006 [P] Backend に `MessageSource` 共通ラッパー `MessageResolver`（`LocaleContextHolder` 自動参照・未定義キーフォールバック・単体テスト互換用 `defaultInstance()` 提供）を実装する in `backend/src/main/java/org/parfait/prjmgr/backend/util/MessageResolver.java`
- [X] T007 [P] Frontend に `UserAwareLocaleResolver`（ログイン中 `currentUser.language()` 優先、未ログイン時は `?lang=ja`/`?lang=en` のセッション保存値、既定 `ja`）と `LocaleChangeInterceptor` を実装する in `frontend/src/main/java/org/parfait/prjmgr/frontend/config/WebI18nConfig.java`
- [X] T008 [P] Frontend に標準 `MessageSource` から直接生成可能な `MessageResolver` および `data-model.md` の作業分類マッピング（DB 保存値不変・表示ラベル日英切替）を実装する `ActivityLabelHelper` を作成する（既存 `@WebMvcTest` 互換のため `MessageSource` ベース設計とする） in `frontend/src/main/java/org/parfait/prjmgr/frontend/web/MessageResolver.java` および `frontend/src/main/java/org/parfait/prjmgr/frontend/web/ActivityLabelHelper.java`
- [X] T009 Frontend の `GlobalModelAttributes` へ標準 `MessageSource` 注入により現在ロケール情報および `activityLabels` ヘルパーを追加し、既存 `@WebMvcTest` が追加 `@Import` なしで動作することを維持する（T008 に依存） in `frontend/src/main/java/org/parfait/prjmgr/frontend/web/GlobalModelAttributes.java`
- [X] T010 Frontend の `BackendApiClient` へ `Accept-Language` ヘッダーを自動付与するリクエストインターセプタを追加する（HTTP リクエスト上のロケールが `en` の場合のみ `"en"`、未設定・非 Web スレッド・その他は OS 既定に依存せず `"ja"` へ正規化） in `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`

**Checkpoint**: 両モジュールの i18n 基盤・ロケール解決・`Accept-Language` 伝播が完了し、US1・US2 を並行展開できる状態

---

## Phase 3: User Story 1 - ユーザー向けメッセージを一元管理ファイルから参照して表示する（Backend 全面外部化） (Priority: P1) 🎯 MVP

**Goal**: Backend の全例外ハンドラ・Bean Validation・全 34 サービスのユーザー向けエラーメッセージおよび業務ラベルを `messages.properties` / `messages_en.properties` へ移行し、`Accept-Language` に応じて日本語・英語で応答できるようにする

**Independent Test**: `Accept-Language: ja` および `Accept-Language: en` で主要 API のエラー・バリデーション・活動種別・履歴差分を呼び出し、それぞれ日本語・英語のメッセージファイル定義文言が返却されることで単独検証できる

### Implementation for User Story 1

- [X] T011 [P] [US1] `GlobalExceptionHandler` および `SecurityConfig`（`AuthenticationEntryPoint` / `AccessDeniedHandler`）等の 401/403・例外レスポンスメッセージを `MessageResolver` 経由へ移行する（T006 に依存） in `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java` および `backend/src/main/java/org/parfait/prjmgr/backend/security/SecurityConfig.java`
- [X] T012 [P] [US1] Backend 全 DTO の Jakarta Bean Validation アノテーション（`@NotBlank`, `@NotNull`, `@Size`, `@DecimalMin`, `@Digits`, `@Pattern`, `@Email` 等）の `message` 属性を `{validation.*}` キーへ移行する（T005 に依存） in `backend/src/main/java/org/parfait/prjmgr/backend/dto/*.java`
- [X] T013 [P] [US1] 認証・認可・ユーザー・グループ・プロジェクト・バージョン・祝日系サービス（`AuthService`, `AuthorizationService`, `UserService`, `ProjectService`, `HolidayService` 等）のユーザー向けエラーメッセージを `MessageResolver` 経由へ移行する（直接 `new` する既存単体テスト向けに後方互換コンストラクタを維持、T006 に依存） in `backend/src/main/java/org/parfait/prjmgr/backend/service/`
- [X] T014 [P] [US1] チケット・履歴差分・添付ファイル・テンプレート・一括編集／CSV 系サービス（`IssueService`, `IssueBulkCsvService`, `IssueTemplateService`, `IssueAttachmentService`, `IssueJournalFormatterService`, `IssueRollupService` 等）のエラー・履歴表示ラベルを `MessageResolver` 経由へ移行する（直接 `new` する既存単体テスト向けに後方互換コンストラクタを維持、T006 に依存） in `backend/src/main/java/org/parfait/prjmgr/backend/service/`
- [X] T015 [P] [US1] 工数・レポート・活動・ロードマップ・ガント・カレンダー・カンバン・Wiki・お知らせ・横断検索・GitHub 連携系サービス（`TimeEntryService`, `TimeReportService`, `ActivityService`, `RoadmapService`, `GanttService`, `CalendarService`, `KanbanService`, `WikiService`, `NewsService`, `GlobalSearchService`, `ProjectRepositoryService`, `GitHubWebhookService` 等）のエラー・種別ラベルを `MessageResolver` 経由へ移行する（直接 `new` する既存単体テスト向けに後方互換コンストラクタを維持、T006 に依存） in `backend/src/main/java/org/parfait/prjmgr/backend/service/`
- [X] T016 [US1] Backend の `messages.properties`（`ja`）および `messages_en.properties`（`en`）に T011〜T015 で使用した全キーを漏れなく登録し、`data-model.md` のキー一致・非空・プレースホルダー整合制約を満たす（T011〜T015 に依存） in `backend/src/main/resources/messages.properties` および `backend/src/main/resources/messages_en.properties`

**Checkpoint**: Backend 全面外部化（US1 / MVP）が完了し、`Accept-Language: ja/en` による API メッセージ切替が動作する状態

---

## Phase 4: User Story 2 - 画面ラベル・確認ダイアログ・通知文言・CSV の外部化と日英切替（Frontend 全面外部化） (Priority: P2)

**Goal**: Frontend の全 22 コントローラ・全 36 Thymeleaf テンプレート・全 5 静的 JS・2 CSV エクスポータを外部化し、未ログイン時簡易言語切替およびログインユーザー言語設定（`ja` / `en`）によりシステム全体が日本語・英語で切り替わる状態を実現する

**Independent Test**: 未ログイン状態で `?lang=en` / `?lang=ja`、ログイン状態でプロフィール言語設定 `en` / `ja` を切り替え、全主要画面の見出し・ラベル・ボタン・フラッシュ通知・確認ダイアログ・作業分類表示・CSV ヘッダーが正しく切り替わることで検証できる

### Implementation for User Story 2

- [X] T017 [P] [US2] 共通レイアウト（ナビゲーション・アラート・未ログイン時簡易言語切替リンク `日本語 / English`）、ホーム・エラー・認証・プロフィール画面テンプレートを `#{...}` へ移行する（T007, T009 に依存） in `frontend/src/main/resources/templates/fragments/layout.html`, `index.html`, `error.html`, `auth/*.html`, `profile/*.html`
- [X] T018 [P] [US2] 認証・ホーム・プロフィール・管理・プロジェクト・ロードマップ・リポジトリ系コントローラ（`AuthController`, `HomeController`, `ProfileController`, `AdminUserController`, `AdminGroupController`, `AdminHolidayController`, `ProjectController`, `RoadmapController`, `ProjectRepositoryController`, `FrontendExceptionHandler` 等）のフラッシュ・エラーメッセージを標準 `MessageSource` ベースの `MessageResolver` 経由へ移行する（既存 `@WebMvcTest` 互換維持、T008 に依存） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/` および `frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java`
- [X] T019 [P] [US2] チケット・テンプレート・工数・レポート・ガント・カレンダー・カンバン・活動・Wiki・お知らせ・横断検索系コントローラ（`IssueController`, `IssueTemplateController`, `TimeEntryController`, `TimeReportController`, `GanttController`, `CalendarController`, `KanbanController`, `ActivityController`, `WikiController`, `NewsController`, `GlobalSearchController` 等）のフラッシュ・エラーメッセージを標準 `MessageSource` ベースの `MessageResolver` 経由へ移行する（既存 `@WebMvcTest` 互換維持、T008 に依存） in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/`
- [X] T020 [P] [US2] 全 5 静的 JavaScript ファイル（`confirm-action.js`, `gantt-chart.js`, `issue-list-selection.js`, `markdown-preview.js`, `milestone-status.js`）内のハードコード文言を `data-*` 属性読取へ移行する in `frontend/src/main/resources/static/js/*.js`
- [X] T021 [P] [US2] プロジェクト・ロードマップ・リポジトリ・管理画面テンプレートを `#{...}` へ全面移行し、JS 用 `data-*` メッセージ属性を付与する（T020 に依存） in `frontend/src/main/resources/templates/projects/*.html` および `frontend/src/main/resources/templates/admin/*.html`
- [X] T022 [P] [US2] チケット・テンプレート系テンプレート（一覧・詳細・起票編集・一括編集・一括起票・CSV インポート・テンプレート一覧／編集）を `#{...}` へ全面移行し、JS 用 `data-*` メッセージ属性を付与する（T020 に依存） in `frontend/src/main/resources/templates/issues/*.html` および `frontend/src/main/resources/templates/issue-templates/*.html`
- [X] T023 [P] [US2] 工数・予実レポート・ガント・カレンダー・カンバン・活動系テンプレートを `#{...}` へ全面移行し、作業分類表示へ `ActivityLabelHelper`（DB 保存値不変・表示のみ日英切替）を適用する（T008, T009, T020 に依存） in `frontend/src/main/resources/templates/time-entries/*.html`, `gantt/*.html`, `calendar/*.html`, `kanban/*.html`, `activities/*.html`
- [X] T024 [P] [US2] Wiki・お知らせ・横断検索系テンプレートを `#{...}` へ全面移行する（T020 に依存） in `frontend/src/main/resources/templates/wiki/*.html`, `news/*.html`, `search/*.html`
- [X] T025 [P] [US2] `IssueCsvCodec` および `TimeReportCsvExporter` の CSV 列ヘッダー・ラベルを `MessageResolver` 経由（`ja` / `en` 動的切替）へ移行し、作業分類は `ActivityLabelHelper` 経由で表示ラベル出力する（T008 に依存） in `frontend/src/main/java/org/parfait/prjmgr/frontend/service/IssueCsvCodec.java` および `frontend/src/main/java/org/parfait/prjmgr/frontend/service/TimeReportCsvExporter.java`
- [X] T026 [US2] Frontend の `messages.properties`（`ja`）および `messages_en.properties`（`en`）に T017〜T025 で使用した全キーを漏れなく登録し、`data-model.md` のキー一致・非空・プレースホルダー整合制約を満たす（T017〜T025 に依存） in `frontend/src/main/resources/messages.properties` および `frontend/src/main/resources/messages_en.properties`

**Checkpoint**: Frontend 全面外部化・日英切替（US2）が完了し、全画面・通知・確認ダイアログ・CSV が `ja`/`en` で動作する状態

---

## Phase 5: User Story 3 - キー整合性・フォールバック・既存挙動保証（テスト） (Priority: P3)

**Goal**: 日英メッセージカタログの完全整合・未定義キーフォールバック・日英切替および既存全機能のリグレッションゼロを自動テストで固定化する

**Independent Test**: 両モジュールのカタログ整合性テスト・日英切替テスト・既存全テストを実行し、全件パスすることを確認できる

### Implementation for User Story 3

- [X] T027 [P] [US3] Backend メッセージカタログ整合性テストを新規作成し、`messages.properties` と `messages_en.properties` のキー完全一致・非空・プレースホルダー番号一致・未定義キーフォールバックを検証する（T016 に依存） in `backend/src/test/java/org/parfait/prjmgr/backend/MessageCatalogConsistencyTest.java`
- [X] T028 [P] [US3] Backend i18n 統合テストを新規作成し、`Accept-Language: ja` / `Accept-Language: en` / 未指定・未対応言語に応じたエラーメッセージ・Bean Validation・活動種別・履歴差分ラベルの切替を検証する（T016 に依存） in `backend/src/test/java/org/parfait/prjmgr/backend/BackendI18nIntegrationTest.java`
- [X] T029 [P] [US3] Frontend メッセージカタログ整合性テストを新規作成し、`messages.properties` と `messages_en.properties` のキー完全一致・非空・プレースホルダー番号一致・未定義キーフォールバックを検証する（T026 に依存） in `frontend/src/test/java/org/parfait/prjmgr/frontend/MessageCatalogConsistencyTest.java`
- [X] T030 [P] [US3] Frontend i18n MockMvc テストを新規作成し、未ログイン `?lang=en`/`?lang=ja` 切替、ログインユーザー `language=en`/`ja` による画面ラベル・フラッシュメッセージ・作業分類表示・CSV ヘッダー切替、および `BackendApiClient` の `Accept-Language` 伝播を検証する（T026 に依存） in `frontend/src/test/java/org/parfait/prjmgr/frontend/FrontendI18nControllerTest.java`

**Checkpoint**: 日英カタログ整合性・フォールバック・多言語切替の自動検証が確立

---

## Phase 6: Polish & Cross-Cutting Concerns

**Purpose**: 設計ドキュメント同期および両モジュールの品質ゲート検証を完了する

- [X] T031 [P] API 仕様書・画面仕様書・画面共通仕様へ `Accept-Language` 連携・多言語切替・メッセージ外部化仕様を同期更新する in `docs/03_interface.md`, `docs/04_display.md`, `docs/screens/README.md`
- [X] T032 Backend および Frontend で `mvn spotless:apply`・`mvn spotless:check checkstyle:check test spotbugs:check` を実行し、全テスト成功・Lint 違反 0 件および `quickstart.md` の検証基準を確認する（T027〜T031 に依存）

---

## Dependencies & Execution Order

### Phase Dependencies

- **Phase 1 (Setup)**: 依存なし・`T001`〜`T004` を並列実行可能
- **Phase 2 (Foundational)**: Phase 1 完了後に `T005`〜`T008`, `T010` を並列実行可能（`T009` は `T008` に依存）。Phase 2 完了が US1・US2 の前提
- **Phase 3 (US1 - P1 MVP: Backend 全面外部化)**: Phase 2 完了後に `T011`〜`T015` を並列実行 → `T016` でカタログ完成
- **Phase 4 (US2 - P2: Frontend 全面外部化)**: Phase 2 完了後に US1 と並列進行可能（`T017`〜`T020`, `T025` 並列 → `T021`〜`T024` 並列 → `T026` でカタログ完成）
- **Phase 5 (US3 - P3: テスト)**: `T016` 完了後に `T027`・`T028`、`T026` 完了後に `T029`・`T030` を並列実行
- **Phase 6 (Polish)**: `T031`（ドキュメント同期）→ `T032`（両モジュール品質ゲート一括検証）

### Implementation Strategy

1. **MVP（Phase 1 + Phase 2 + Phase 3）**: まず Backend の i18n 基盤と全メッセージ外部化を完了し、`Backend` 単体でビルド・テストをパスさせる。
2. **Incremental（Phase 4）**: Frontend のコントローラ・静的 JS・全 36 テンプレート・CSV をドメイン単位で外部化し、`Frontend` のテストを随時確認しながら進める。
3. **Verification（Phase 5 + Phase 6）**: カタログ整合性テスト・日英切替テスト・ドキュメント同期・両モジュール全品質ゲートを実行して完了する。

---

## Phase 7: Convergence

- [X] T033 `ProfileController#updateProfile` および `AuthController#login`/`#register` で更新・認証後の `user.language()` ロケールを即時反映してフラッシュメッセージを解決するよう修正する in `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProfileController.java` および `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AuthController.java` per contracts/i18n-contract.md 1.2 / US2/AC1 / FR-004 (partial)
- [X] T034 `BackendI18nIntegrationTest` に HTTP エンドポイント経由の `Accept-Language: ja/en` による活動種別・履歴差分ラベル（または業務エラー応答）切替検証を追加する in `backend/src/test/java/org/parfait/prjmgr/backend/BackendI18nIntegrationTest.java` per T028 / SC-004 (partial)
- [X] T035 `FrontendI18nControllerTest` にフラッシュメッセージの日英切替（言語変更・ログイン直後の即時反映含む）および画面テンプレート上の作業分類表示ラベル日英切替（DB 保存値不変）の MockMvc 検証を追加する in `frontend/src/test/java/org/parfait/prjmgr/frontend/FrontendI18nControllerTest.java` per T030 / FR-009 / SC-004 (partial)
- [X] T036 Backend メッセージカタログの ID/番号プレースホルダーを `{n,number,#}` へ統一し、両モジュールの `MessageCatalogConsistencyTest` に `null`/特殊文字引数の安全フォーマットおよび `en` キー欠落時の `ja` フォールバック検証を追加する in `backend/src/main/resources/messages.properties`, `backend/src/main/resources/messages_en.properties`, `backend/src/test/java/org/parfait/prjmgr/backend/MessageCatalogConsistencyTest.java`, `frontend/src/test/java/org/parfait/prjmgr/frontend/MessageCatalogConsistencyTest.java` per FR-006 / SC-004 / spec Edge Cases (partial)
