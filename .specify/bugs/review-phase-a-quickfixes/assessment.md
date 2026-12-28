# Bug Assessment: レビュー指摘残存 High＋設定乖離・副作用の即時解消（6 項目）

- **Slug**: review-phase-a-quickfixes
- **Created**: 2026-12-28
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> レビュー指摘残存 High＋設定乖離・副作用の即時解消
>
> 1. SEC-H1（FE）: BackendApiClient 残り 7 メソッド（globalSearch, listNews, listWikiPages, getCalendar, getKanban, getTimeReportSummary, getActivities）のクエリ変数バインド統一
> 2. SEC-H2（BE）: IssueController / TimeEntryController の Pageable ソート列ホワイトリスト検証
> 3. PERF-H1（DDL/Infra）＋ SEC-M6（Compose/Log）
> 4. BUG-M1（BE）＋ ARCH-M5（BE Test）

出典：`docs/98_review_result.md`（2026-12-28 版）Phase A 該当 6 項目（`SEC-H1`, `SEC-H2`, `PERF-H1`, `SEC-M6`, `BUG-M1`, `ARCH-M5`）。

## Symptom

Step 1〜4 のレビュー対応後に実施した全体再監査において、以下 6 件の残存高優先度課題・設定乖離・副作用が検出されている。

1. **SEC-H1（FE：`BackendApiClient` 残り 7 メソッドでの `{...}` 入力 500 クラッシュ）**: 全画面ヘッダーの横断検索バー（`globalSearch`）をはじめ、ニュース検索（`listNews`）、Wiki 検索（`listWikiPages`）、カレンダー（`getCalendar`）、カンバン（`getKanban`）、工数集計（`getTimeReportSummary`）、活動（`getActivities`）で自由入力文字列を直接 `uriBuilder.queryParam(name, value)` へ渡して `builder.build()` しているため、検索欄に `{test}` 等を入力すると Spring の URI テンプレート展開が失敗し未捕捉 `IllegalArgumentException` で 500 クラッシュする。期待動作は自由入力文字列がテンプレート変数として解釈されず安全に URL エンコード送信されること。
2. **SEC-H2（BE：`Pageable` 未検証 `sort` による任意 JPA 関連列走査）**: `GET /api/issues` および `GET /api/time-entries` が `pageable.getSort()` を許可リスト検証せず `JpaSpecificationExecutor#findAll(spec, pageable)` へそのまま渡しているため、認証済みユーザーが `?sort=author.passwordHash,asc` や `?sort=user.passwordHash,asc`、`?sort=author.email,asc` 等を指定すると DB 側で機密列による `ORDER BY`（順序オラクルおよび未インデックス JOIN＋巨大列ソート負荷）が実行される。期待動作は許可されたソートキーのみ受け付け、許可外キーは HTTP 400 で拒否すること。
3. **PERF-H1（DDL/Infra：`DDL/12` の 11 性能インデックスが `DDL/01`・`compose.yaml` に未反映）**: `DDL/12_add_issue_version_and_indexes.sql` で追加した 11 本の性能インデックスが `DDL/01_create_tables.sql` に反映されておらず、`compose.yaml` も `DDL/01_create_tables.sql` のみ `/docker-entrypoint-initdb.d/` へマウントしているため、新規構築・Docker 起動環境では 11 本のインデックスが 1 つも作成されない。期待動作は新規構築・既存マイグレーションの双方で 11 本のインデックスが確実に適用されること。
4. **SEC-M6（Compose/Log：`compose.yaml` の既定 `DEBUG` 上書きと `webhookPath` ログ非マスク）**: 両モジュールの `application.yml` を `INFO` 既定化した後も、`compose.yaml` が `APP_LOG_LEVEL: ${APP_LOG_LEVEL:-DEBUG}` で上書きしており Docker 起動時は既定で `DEBUG` ログが有効になっている。また `HttpLoggingFilter` と `RestClientLoggingInterceptor` の機密キー正規表現（`password|secret|token`）が `webhookPath`（`/webhooks/github/<webhookToken>`）を対象外としており、`DEBUG` 有効時に Webhook トークン付きパスが平文でログ出力される。期待動作は `compose.yaml` の既定値も `INFO` とし、`DEBUG` 有効時も `webhookPath`（および `/webhooks/github/...`）がマスクされること。
5. **BUG-M1（BE：`GlobalExceptionHandler` の汎用 `Exception` ハンドラによる Spring MVC 標準 4xx の 500 化副作用）**: Step 3 で `ResponseEntityExceptionHandler` 非継承のまま `@ExceptionHandler(Exception.class)` を追加した結果、`HttpRequestMethodNotSupportedException`（405）・`HttpMediaTypeNotSupportedException`（415）・`NoResourceFoundException`（404）・`MissingServletRequestPartException`（400）等のクライアント起因エラーが 500 Internal Server Error（＋`ERROR` ログ）に化ける。期待動作は適切な 4xx ステータスと統一 `ErrorResponse` を返却すること。
6. **ARCH-M5（BE Test：`GlobalSearchIntegrationTest` のテスト実行順序依存）**: `GlobalSearchIntegrationTest#seedSixTypes` がマスタ（`Tracker`・`IssueStatus`・`Priority`）を事前投入せず `findAll().get(0)` に依存しているため、全体テスト時は他テスト投入データに依存して偶然パスするが、`mvn test -Dtest=GlobalSearchIntegrationTest` の単独実行では `IndexOutOfBoundsException` で失敗する。期待動作は単独実行でも 100% パスすること。

## Reproduction

1. **SEC-H1**: ログイン後、ヘッダーの横断検索ボックスに `{test}` を入力して検索実行（またはニュース／Wiki／カレンダー／カンバン画面のキーワード欄に `{test}` を入力）する → `BackendApiClient#globalSearch` 等が `builder.queryParam("q", "{test}").build()` を呼び、`IllegalArgumentException: Not enough variable values available to expand 'test'` で 500 エラーになる。
2. **SEC-H2**: 認証済み JWT で `GET /api/issues?sort=author.passwordHash,asc` または `GET /api/time-entries?sort=user.passwordHash,asc` を呼び出す → 400 で拒否されず 200 OK で `users.password_hash` ソート結果が返却される。
3. **PERF-H1**: `compose.yaml`（`./DDL/01_create_tables.sql` のみ初期化マウント）で新規 PostgreSQL コンテナを起動し、`pg_indexes` を確認する → `DDL/12_add_issue_version_and_indexes.sql` の 11 本（`idx_project_members_user_id` 等）が存在しない。
4. **SEC-M6**: `APP_LOG_LEVEL` 環境変数未設定で `docker compose up` する → `compose.yaml:47,64` により `APP_LOG_LEVEL=DEBUG` で起動し、`GET/PUT /api/projects/{id}/repository` 実行時にレスポンス JSON の `"webhookPath":"/webhooks/github/<token>"` がログへ平文出力される。
5. **BUG-M1**: 未対応 HTTP メソッド（例：`DELETE /api/health`）、未対応 `Content-Type`（例：`text/plain` で `POST /api/auth/login`）、または存在しないパス（例：`GET /api/nonexistent`）へリクエストを送る → 405 / 415 / 404 ではなく 500 Internal Server Error かつ `ERROR` ログが出力される。
6. **ARCH-M5**: `backend/` で `mvn test -Dtest=GlobalSearchIntegrationTest` を単独実行する → `seedSixTypes` の `trackerRepository.findAll().get(0)` で `IndexOutOfBoundsException` が発生しテスト失敗する。

## Suspected Code Paths

- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java:1125-1155, 2025-2085, 2110-2160, 2208-2227, 2485-2515, 2567-2593, 2778-2807` — 7 メソッド（`getActivities`, `getCalendar`, `getKanban`, `listWikiPages`, `getTimeReportSummary`, `listNews`, `globalSearch`）が自由入力文字列をテンプレート変数バインドせず直接 `builder.queryParam(...)`＋`builder.build(...)` へ渡している（`SEC-H1`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java:86, 116-123` — `clampPageable` が `pageable.getSort()` を未検証のまま通過させている（`SEC-H2`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/controller/TimeEntryController.java:56-62` — 同様に `pageable.getSort()` を未検証のまま `PageRequest.of(..., pageable.getSort())` へ渡している（`SEC-H2`）。
- `DDL/01_create_tables.sql:78-235`・`DDL/12_add_issue_version_and_indexes.sql:1-40`・`compose.yaml:31-33` — `DDL/12` の 11 本の性能インデックスが `DDL/01` に未反映で、`compose.yaml` は `DDL/01` のみ初期化マウントしている（`PERF-H1`）。
- `compose.yaml:47, 64` — `APP_LOG_LEVEL: ${APP_LOG_LEVEL:-DEBUG}` が両サービスで `DEBUG` 既定のまま（`SEC-M6`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java:31-34, 127-130` — `SENSITIVE_JSON_FIELD_PATTERN` が `password|secret|token` のみで `webhookPath` をマスクしない（`SEC-M6`）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java:20-22, 102-104` — 同様に `webhookPath` をマスクしない（`SEC-M6`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java:162-169` — Spring MVC 標準 4xx 例外（`HttpRequestMethodNotSupportedException`, `HttpMediaTypeNotSupportedException`, `NoResourceFoundException`, `MissingServletRequestPartException` 等）のハンドラがなく汎用 `@ExceptionHandler(Exception.class)` に吸い込まれる（`BUG-M1`）。
- `backend/src/test/java/org/parfait/prjmgr/backend/GlobalSearchIntegrationTest.java:237-240` — `seedSixTypes` がマスタ存在を前提に `findAll().get(0)` を直接呼出している（`ARCH-M5`）。

## Root Cause Hypothesis

6 項目すべてコード・DDL・設定ファイル上で直接確認できる明確な原因に基づく不具合／設定乖離である（**confidence: high**）。具体的には、Step 2〜3 の局所修正時に (1) `BackendApiClient` のテンプレート変数バインド適用が `searchIssues`/`getGantt` の 2 箇所に留まったこと（`SEC-H1`）、(2) `Pageable` 強化がサイズ上限のみでソート列ホワイトリストが未実施だったこと（`SEC-H2`）、(3) `DDL/12` のインデックス定義と `application.yml` の `INFO` 既定化がそれぞれ `DDL/01`・`compose.yaml` へ横展開されず、`webhookPath` キーも正規表現対象外だったこと（`PERF-H1`, `SEC-M6`）、(4) `GlobalExceptionHandler` への汎用 `Exception` ハンドラ追加時に Spring MVC 標準 4xx 例外の個別ハンドリングが漏れたこと（`BUG-M1`）、(5) 統合テスト作成時に共有 H2 コンテキスト上の先行テストデータへ暗黙依存したこと（`ARCH-M5`）が直接原因である。

## Proposed Remediation

**Preferred**:

1. **SEC-H1（`BackendApiClient.java`）**:
   - `BackendApiClient` 内に共通の安全クエリパラメータ追加ヘルパー（例：`addEncodedQueryParam(UriBuilder builder, Map<String, Object> uriVars, String name, String value)`：`String varKey = "qp" + uriVars.size(); builder.queryParam(name, "{" + varKey + "}"); uriVars.put(varKey, value);`）を導入する。
   - 対象 7 メソッド（`getActivities`, `getCalendar`, `getKanban`, `listWikiPages`, `getTimeReportSummary`, `listNews`, `globalSearch`）すべての文字列クエリパラメータ（`types` の複数要素含む）をこのヘルパー経由で設定し、`builder.build(uriVars)` で展開する（パス変数 `{projectId}` がある `listWikiPages` も `uriVars.put("projectId", projectId)` を同マップへ入れて `builder.build(uriVars)` で安全に展開する）。併せて `searchIssues` / `getGantt` も同ヘルパーへ統一して保守性を高める。
2. **SEC-H2（`IssueController.java`, `TimeEntryController.java`＋共通ヘルパー）**:
   - `Pageable` のページ番号・サイズ上限（500）および**許可ソート列ホワイトリスト検証**を行う共通ユーティリティ（例：`backend/.../controller/PageableUtils.java`）または各コントローラの検証ロジックを導入する。
   - 許可ソート列（既存画面・テストとの互換性を完全維持）：
     - `IssueController`: `id`, `subject`, `createdAt`, `updatedAt`, `startDate`, `dueDate`, `actualStartDate`, `actualEndDate`, `estimatedHours`, `doneRatio`, `project.id`, `project.name`, `tracker.id`, `tracker.displayOrder`, `status.id`, `status.displayOrder`, `priority.id`, `priority.displayOrder`, `version.id`, `version.dueDate`
     - `TimeEntryController`: `id`, `spentOn`, `hours`, `activityName`, `createdAt`, `updatedAt`, `project.id`, `issue.id`
   - `pageable.getSort()` に許可リスト外のプロパティ（例：`author.passwordHash`, `user.passwordHash`, `author.email` 等）が含まれていた場合は `IllegalArgumentException("ソート指定が不正です: " + order.getProperty())` を送出し、`GlobalExceptionHandler` で HTTP 400 を返却する。
3. **PERF-H1（`DDL/01_create_tables.sql`）**:
   - `DDL/12_add_issue_version_and_indexes.sql` で定義された 11 本のインデックス（`idx_project_members_user_id`, `idx_time_entries_project_spent_on`, `idx_time_entries_created_at_desc`, `idx_issues_project_created_at_desc`, `idx_issues_updated_at_desc`, `idx_issues_version_id`, `idx_issues_start_date`, `idx_issues_due_date`, `idx_issue_journals_created_at_desc`, `idx_issue_watchers_user_id`, `idx_user_group_members_user_id`）を `DDL/01_create_tables.sql` の各テーブル定義直下へ統合反映する。既存 DB 環境向けの冪等マイグレーション `DDL/12_add_issue_version_and_indexes.sql` はそのまま保持する。
4. **SEC-M6（`compose.yaml`, `HttpLoggingFilter.java`, `RestClientLoggingInterceptor.java`）**:
   - `compose.yaml:47, 64` の `APP_LOG_LEVEL: ${APP_LOG_LEVEL:-DEBUG}` を `APP_LOG_LEVEL: ${APP_LOG_LEVEL:-INFO}` へ変更する。
   - `HttpLoggingFilter` および `RestClientLoggingInterceptor` の `SENSITIVE_JSON_FIELD_PATTERN` に `webhookPath` を追加（`password|secret|token|webhookPath`）し、さらにテキスト内の `/webhooks/github/[A-Za-z0-9_-]+` も `/webhooks/github/***` へマスクする二重防御とする。
5. **BUG-M1（`GlobalExceptionHandler.java`）**:
   - Spring MVC 標準 4xx 例外の `@ExceptionHandler` を追加する：
     - `HttpRequestMethodNotSupportedException` → 405 Method Not Allowed
     - `HttpMediaTypeNotSupportedException` → 415 Unsupported Media Type
     - `HttpMediaTypeNotAcceptableException` → 406 Not Acceptable
     - `NoResourceFoundException` → 404 Not Found
     - `MissingServletRequestPartException` / `ServletRequestBindingException` → 400 Bad Request
6. **ARCH-M5（`GlobalSearchIntegrationTest.java`）**:
   - `seedSixTypes` の冒頭（または `@BeforeEach`）で `Tracker`・`IssueStatus`・`Priority` が空の場合に最小マスタを投入する `ensureMastersExist()` を追加し、他テストに依存せず単独実行で確実にパスするようにする。

**Alternatives** (optional):

- **PERF-H1 代替案**: `DDL/01_create_tables.sql` ではなく `compose.yaml` に `./DDL/12_add_issue_version_and_indexes.sql:/docker-entrypoint-initdb.d/03_...` をマウントする案もあるが、プロジェクト方針として `DDL/01_create_tables.sql` が最新フルスキーマの正（Single Source of Truth、現に `DDL/02`〜`11` と `issues.version` も `DDL/01` へ統合済み）であるため、`DDL/01` への統合が最も一貫性が高い。
- **BUG-M1 代替案**: `GlobalExceptionHandler` で `ResponseEntityExceptionHandler` を継承する案もあるが、既存ハンドラ（`handleValidation`, `handleNotReadable`, `handleMissingParam` 等）のシグネチャ衝突や応答フォーマット変更リスクを避けるため、明示的な `@ExceptionHandler` 追加の方が最小差分かつ既存 `ErrorResponse` 形式を 100% 維持できる。

**Files likely to change**:

- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/controller/TimeEntryController.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java`
- `DDL/01_create_tables.sql`
- `compose.yaml`
- 関連テストファイル：
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java`
  - `backend/src/test/java/org/parfait/prjmgr/backend/config/HttpLoggingFilterTest.java`
  - `backend/src/test/java/org/parfait/prjmgr/backend/Step3ReliabilityAndPerfTest.java`（または新規 `PhaseAQuickfixesTest.java`）
  - `backend/src/test/java/org/parfait/prjmgr/backend/GlobalSearchIntegrationTest.java`
- ドキュメント同期（必要に応じ `docs/02_table_design.md`, `docs/10_setup_manual.md`）

**Tests to add or update**:

- **SEC-H1**: `BackendApiClientTest` で 7 メソッドすべて（`globalSearch`, `listNews`, `listWikiPages`, `getCalendar`, `getKanban`, `getTimeReportSummary`, `getActivities`）に `{test}&size=9999` を渡しても 500 クラッシュせず安全にエンコード送信されることを検証。
- **SEC-H2**: `GET /api/issues?sort=author.passwordHash,asc` および `GET /api/time-entries?sort=user.passwordHash,asc` が 400 Bad Request で拒否され、許可済みソートキー（例：`createdAt,desc`・`spentOn,desc`）は 200 OK となる統合テストを追加。
- **PERF-H1**: `DDL/01_create_tables.sql` に `DDL/12_add_issue_version_and_indexes.sql` の全 11 インデックス名が含まれることを静的検証。
- **SEC-M6**: `HttpLoggingFilterTest` および `BackendApiClientTest`（`RestClientLoggingInterceptor`）で `"webhookPath":"/webhooks/github/secret-token-123"` が `"***"` へマスクされることを検証し、`compose.yaml` に `APP_LOG_LEVEL:-DEBUG` が残っていないことを確認。
- **BUG-M1**: 未対応メソッド（405）・未対応 `Content-Type`（415）・存在しないパス（404）に対して統一 `ErrorResponse` かつ 4xx ステータスが返る統合テストを追加。
- **ARCH-M5**: `Set-Location backend; mvn test -Dtest=GlobalSearchIntegrationTest` の単独実行が 2/2 パスすることを検証。

## Risks & Considerations

- **SEC-H2 の既存画面／テストとのソートキー互換性**: 既存の画面・クライアント・テストが `GET /api/issues` や `GET /api/time-entries` へ渡しているすべての `sort` パラメータ（`createdAt`, `updatedAt`, `spentOn`, `id` 等）を `/speckit-bug-fix` 時に全件検索し、許可リスト漏れによる既存機能破壊がないよう確認すること。
- **BUG-M1 の Spring Boot 3.x / Spring Security との相互作用**: 未認証リクエストに対して Spring Security の `AuthenticationEntryPoint`（401）が優先されるパスと、認証済みでの 404/405/415 の挙動が既存 `SecurityTest` 等を壊さないことを全テストで確認すること。
- **SEC-H1 の複数値 `types` パラメータ**: `getActivities` と `globalSearch` は `List<String> types` を複数回 `queryParam("types", ...)` で積む仕様のため、同一変数名で上書きせず `qp0`, `qp1`, ... のようにユニークな変数名で `Map` へ登録すること。

## Open Questions

- 現時点で仕様上の未確定事項なし（6 項目すべて原因・修正方針・検証方法が明確であり、`/speckit-bug-fix slug=review-phase-a-quickfixes` へそのまま進行可能）。
