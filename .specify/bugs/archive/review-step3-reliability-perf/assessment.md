# Bug Assessment: レビュー指摘対応 Step3 堅牢性・データ整合性・性能の底上げ（15 項目）

- **Slug**: review-step3-reliability-perf
- **Created**: 2026-12-25
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> レビュー指摘対応Step3 堅牢性・データ整合性・性能の底上げ:
>
> - BUG-H6 / BUG-H7 / BUG-M1 / BUG-M6 / BUG-M7 / BUG-M8 / BUG-M9（@Version 楽観ロック、GlobalExceptionHandler 拡充、401 専用例外化、2 段以上循環参照防止、最後管理者保護、ロードマップ二重計上修正、境界値バリデーション）
> - PERF-H1〜H5 / PERF-M1〜M3（一括取得 API、予実レポート／横断検索／ニュース一覧／Wiki 一覧の N+1 解消、バルク DELETE、DB インデックス追加、アクティブタブ限定取得）

出典：`docs/98_review_result.md` の Step 3 改善ロードマップ該当 15 項目（※ `PERF-H5` のうちバイナリログ除外は Step 2 `review-step2-security` で対応済みのため、Step 3 では派生削除のバルク DELETE 化を対象とする）。

## Symptom

データ整合性・例外ハンドリング・認証セッション復帰および大規模データ時の応答性能に関して、以下の不具合・ボトルネックが発生している。

### 堅牢性・データ整合性（7 項目）

1. **BUG-H6（楽観ロック欠如）**: `WikiPage.version` に JPA `@Version` がなく事前 `if` 比較のみのため、同時更新時に双方通過して `wiki_page_revisions` 一意制約違反（HTTP 500）が発生する。また `WikiService#restoreRevision` の版競合検証や `Issue` の同時編集保護（`@Version`）が不足している。
2. **BUG-H7（例外ハンドラ不足・上限表記不一致）**: `GlobalExceptionHandler` に `HttpMessageNotReadableException`・`MethodArgumentTypeMismatchException`・`MissingServletRequestParameterException`・`DataIntegrityViolationException`・`ObjectOptimisticLockingFailureException`・`PropertyReferenceException`（不正 `sort` 指定）および汎用 `Exception` のハンドラが欠落しており、400/409 であるべきケースが 500 や非統一形式になる。また `handleMaxUploadSize` の 10MB 表記と `application.yml`（12MB）が乖離している。
3. **BUG-M1（401 セッション切れの誤捕捉）**: Frontend の 16 コントローラ内の `catch (BackendApiException ex)` が HTTP 401（セッション切れ）まで捕捉してしまい、`FrontendExceptionHandler` による自動ログアウト＆`/login` リダイレクトが機能しない。Ajax エンドポイントも 401 時にセッションを破棄していない。
4. **BUG-M6（2 段以上の循環参照許可）**: `IssueService`・`IssueBulkCsvService`・`ProjectService` の親子検証が自己参照（`parentId.equals(id)`）のみであり、A→B→A 等の 2 段以上の循環参照を登録できてしまう。
5. **BUG-M7（最後のシステム管理者の自己降格）**: `UserService#updateProfile`（および管理者更新）で有効なシステム管理者が 1 名のみの場合でも自己降格（`admin=false`）でき、システム管理者 0 名の永久ロックアウトが発生し得る。
6. **BUG-M8（ロードマップ予定工数の親子二重計上）**: `RoadmapService` が子を持つ親チケットの `estimatedHours` を除外せずに合算しているため、`IssueRollupService` の合算値と子チケット値が二重計上され `overBudget` 判定も誤る。
7. **BUG-M9（数値・文字列長・年範囲の境界値バリデーション不足）**: `IssueRequest.estimatedHours` / `TimeEntryRequest.hours` の負値・`NUMERIC(8,2)` 桁あふれ、テンプレート変数展開後 255 文字超過、`HolidayService` の極端な年指定に対する事前検証がなく DB/日時例外で 500 になる。

### パフォーマンス（8 項目）

8. **PERF-H1（チケット一括編集の最大 500 回直列 HTTP 通信）**: `IssueController#populateBulkEditModel` が選択チケット ID ごとに `apiClient.getIssue` を直列ループ呼び出ししている。
9. **PERF-H2（予実レポートの全件ロード＆大量 N+1）**: `TimeReportService#getBudgetReport` が `issueRepository.findAll()` で全チケットを無条件ロードし LAZY 関連で大量 N+1 を発生させている。また `getBudgetReport` / `getSummary` / `TimeEntryService#summarizeTimeEntries` が全 `TimeEntry` をメモリロードして集計している。
10. **PERF-H3（横断検索の大量 N+1）**: `GlobalSearchService` が 6 種別最大各 200 件を取得後、DTO 変換で LAZY 関連を参照して数百〜数千回の N+1 クエリを発行している。
11. **PERF-H4（ニュース一覧・Wiki 一覧の N+1＆巨大本文ロード）**: `NewsService#listNews` が行ごとに `hasProjectPermission` を最大 3 回呼び（非管理者 100 件で最大 600 クエリ＋関連 N+1）、`WikiService#listPages` が一覧画面のために全ページの巨大 `content` 列をロードし `updatedBy` で N+1 を起こしている。
12. **PERF-H5（派生削除による大量ヒープロード）**: `IssueAttachmentRepository#deleteByIssueId` 等の派生削除メソッドが削除前に全エンティティ（添付最大 200MB の `byte[]` を含む）を SELECT ロードしてから 1 件ずつ削除している。
13. **PERF-M1（非アクティブタブの無駄な重い集計・重複 API 呼び出し）**: `TimeReportController` が非アクティブなタブの重い集計 API も毎回両方実行し、`AdminHolidayController` が祝日一覧を二重取得、`WikiController#export` がタイトル取得のためだけに本文付き `getWikiPage` を追加呼び出ししている。
14. **PERF-M2（頻出クエリ向け DB インデックス不足）**: `project_members(user_id)`・`time_entries(project_id, spent_on)` / `(created_at DESC)`・`issues(project_id, created_at DESC)` / `(updated_at DESC)` / `(version_id)` / `(start_date)` / `(due_date)`・`issue_journals(created_at DESC)`・`issue_watchers(user_id)`・`user_group_members(user_id)` のインデックスが不足している。
15. **PERF-M3（`IssueService` N+1・`Pageable` 上限未制御・一括 CSV ループクエリ・`MyPageService` 全件ロード）**: `hibernate.default_batch_fetch_size` 未設定、`IssueController`/`TimeEntryController` の `Pageable` サイズ上限未制御、`IssueBulkCsvService` のループ内個別クエリ、`MyPageService` の全件ロード後上位 10 件切り出しが存在する。

## Reproduction

1. **BUG-H6**: 同一 Wiki ページへ同時に 2 リクエストで更新を送る → 事前 `if` 比較を通過して `wiki_page_revisions` 一意制約違反（500）となる。
2. **BUG-H7**: 不正 JSON ボディや `?sort=nonExistentField`・型不一致パスパラメータ（`/api/issues/abc`）を送る → 共通 400 `ErrorResponse` ではなく 500 や Spring 既定エラー形式になる。
3. **BUG-M1**: セッション内 JWT を期限切れ／無効化した状態でチケット編集フォーム保存やカンバン移動を行う → コントローラの `catch (BackendApiException)` に捕捉され `/login` へ自動遷移しない。
4. **BUG-M6**: チケット A の親を B、B の親を A に更新（またはプロジェクト A→B→A）する → 自己参照チェックのみのため循環構造が保存される。
5. **BUG-M7**: 有効なシステム管理者が 1 名のみの状態で `PUT /api/users/me` に `admin: false` を送る → 200 で降格が通り、システム管理者が 0 名になる。
6. **BUG-M8**: 親チケット（子合計 10h がロールアップ済み）と子チケット（計 10h）が同一バージョンに属する状態でロードマップを表示 → 予定工数合計が 20h（二重計上）になる。
7. **BUG-M9**: `estimatedHours: -1` や `9999999.99`、または `HolidayService` に `year=999999` を送信 → 事前 400 ではなく 500 になる。
8. **PERF-H1〜H5 / PERF-M1〜M3**: チケット複数選択の一括編集表示・予実レポート・横断検索・ニュース一覧・Wiki 一覧・添付付きチケット削除・工数レポートタブ切替時に、SQL ログおよび API 呼び出し回数を観測すると多数の直列 API 呼び出し・N+1 クエリ・全件 SELECT が発生する。

## Suspected Code Paths

- `backend/src/main/java/org/parfait/prjmgr/backend/entity/WikiPage.java:43-44` / `Issue.java:19-97` / `service/WikiService.java:186-225, 325-351` — `@Version` 欠如・`restoreRevision` 版競合未検証（BUG-H6）。
- `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java:18-127` — 400/409/500 系ハンドラ不足・上限表記不一致（BUG-H7）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java:2728-2745` / `web/FrontendExceptionHandler.java:71-83` / 各コントローラ — 401 が業務例外と同じ `BackendApiException` として送出され誤捕捉される（BUG-M1）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/{IssueService,IssueBulkCsvService,ProjectService}.java` — 親子循環検知が自己参照のみ（BUG-M6）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/UserService.java:328-345` — 最後の有効システム管理者チェック欠落（BUG-M7）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/RoadmapService.java:241-243` — 親チケット `estimatedHours` の二重計上（BUG-M8）。
- `backend/src/main/java/org/parfait/prjmgr/backend/dto/{IssueRequest,TimeEntryRequest}.java` / `service/{IssueTemplateService,HolidayService}.java` — 数値・展開長・年範囲の事前検証不足（BUG-M9）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java:1611-1620` / `backend/.../controller/IssueController.java` — 一括編集時の ID ループ直列 API 呼び出し（PERF-H1）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/{TimeReportService,TimeEntryService}.java` — `issueRepository.findAll()`・全 `TimeEntry` ロード集計（PERF-H2）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/GlobalSearchService.java:180-273, 421-511` — 6 種別の LAZY 関連 N+1（PERF-H3）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/{NewsService,WikiService}.java` / `repository/WikiPageRepository.java` — 行ごと権限クエリ・一覧での巨大 `content` ロードと N+1（PERF-H4）。
- `backend/src/main/java/org/parfait/prjmgr/backend/repository/{IssueAttachmentRepository,WikiPageRevisionRepository,NewsCommentRepository,IssueJournalRepository}.java` — 派生 `deleteBy*` による全件 SELECT 後削除（PERF-H5）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/{TimeReportController,AdminHolidayController,WikiController}.java` — 非アクティブタブ取得・二重取得・不要本文取得（PERF-M1）。
- `DDL/01_create_tables.sql` — 頻出クエリ向けインデックス不足（PERF-M2）。
- `backend/src/main/resources/application.yml` / `controller/{IssueController,TimeEntryController}.java` / `service/{IssueBulkCsvService,MyPageService}.java` — `default_batch_fetch_size` 未設定・`Pageable` サイズ上限未制御・バッチ未対応（PERF-M3）。

## Root Cause Hypothesis

15 項目すべてがコード・DDL 上で直接確認できる明確な堅牢性／性能欠陥である（**confidence: high**）。機能追加を段階的に積み重ねる中で、共通の例外変換・401 分離・循環検知・楽観ロック・バッチ取得／バルク削除／インデックス整備が後回しになり、小規模データ・単一ユーザー前提の実装が残存したことが根本原因である。

## Proposed Remediation

**Preferred**（変更範囲が大きいため、整合性・API 互換性を保ちつつ段階的・最小差分で適用する）:

### A. 堅牢性・データ整合性（BUG-H6, BUG-H7, BUG-M1, BUG-M6, BUG-M7, BUG-M8, BUG-M9）

1. **BUG-H6（`@Version` 楽観ロック）**:
   - `WikiPage.version` に `@Version` を付与し、`WikiService#updatePage` / `restoreRevision` での版番号更新・競合検証を JPA 楽観ロックと整合させる（`ObjectOptimisticLockingFailureException` は `GlobalExceptionHandler` で 409 Conflict へ変換）。
   - `Issue` エンティティにも楽観ロック用 `version` 列（`@Version private int version = 0;`）を追加する場合は、`DDL/01_create_tables.sql` および新規 `DDL/12_add_issue_version_and_indexes.sql` へ `ALTER TABLE issues ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 0;` を追加し、既存 API 互換性を保つためリクエスト側 `version` は任意（または内部同時更新保護として機能）とする。
2. **BUG-H7（`GlobalExceptionHandler` 拡充）**:
   - `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `PropertyReferenceException` → 400 Bad Request（共通 `ErrorResponse`）。
   - `ObjectOptimisticLockingFailureException`, `DataIntegrityViolationException` → 409 Conflict（共通 `ErrorResponse`）。
   - 汎用 `Exception` → 500 Internal Server Error（内部スタックトレースを露出しない統一メッセージ＋エラーログ記録）。
   - `handleMaxUploadSize` のメッセージ表記を `application.yml` と整合させる（または「アップロード可能なファイルサイズ上限を超えています」へ統一）。
3. **BUG-M1（401 専用例外化）**:
   - `BackendApiClient#toBackendApiException`（または `execute` / `executeVoid`）で HTTP 401 を `UnauthorizedSessionException`（`BackendApiException` を継承しない独立 `RuntimeException`）として送出する。これにより 16 コントローラの `catch (BackendApiException ex)` で 401 が誤捕捉されず、`FrontendExceptionHandler#handleUnauthorized` で確実にセッション破棄＋`/login` リダイレクトされる。Ajax エンドポイント（`IssueController#getIssueSummary`, `KanbanController#moveIssueStatus` 等）は `UnauthorizedSessionException` を捕捉してセッション破棄後に 401 JSON を返す。
4. **BUG-M6（2 段以上循環参照防止）**:
   - `IssueService`・`IssueBulkCsvService`・`ProjectService` に、`WikiService#validateNoCycle` と同様の祖先チェーン走査（`visited` セットによる安全停止付き）による循環検知を導入する。
5. **BUG-M7（最後のシステム管理者保護）**:
   - `UserRepository#countByAdminTrueAndActiveTrue()` を追加し、`UserService#updateProfile`（および `updateUser` の管理者降格・無効化時）で有効システム管理者が 1 名以下の場合は `IllegalArgumentException("有効なシステム管理者が 1 名しか存在しないため降格できません")` で拒否する。
6. **BUG-M8（ロードマップ予定工数二重計上修正）**:
   - `RoadmapService` で `issueRepository.findParentIdsWithChildren(...)` を呼び出し、子を持つ親チケットを `estimatedTotal` 合算から除外する（`TimeReportService` と同一仕様）。
7. **BUG-M9（境界値バリデーション）**:
   - `IssueRequest.estimatedHours` に `@DecimalMin("0.0")` / `@Digits(integer = 6, fraction = 2)`、`TimeEntryRequest.hours` に `@DecimalMin("0.01")` / `@Digits(integer = 6, fraction = 2)` を追加。
   - `IssueTemplateService` の変数展開後 `resolvedSubject.length() > 255` チェックを追加し 400 を返す。
   - `HolidayService` の年指定に範囲チェック（例：`1900 <= year <= 2100`）を追加し 400 を返す。

### B. パフォーマンス（PERF-H1〜H5, PERF-M1〜M3）

8. **PERF-H1（チケット一括取得 API）**:
   - Backend `IssueController` / `IssueService` に `POST /api/issues/batch-get`（または `GET /api/issues/batch?ids=...`、上限 500 件、閲覧権限フィルタ済み）を追加し、Frontend `BackendApiClient#getIssuesByIds` 経由で `IssueController#populateBulkEditModel` の直列ループを 1 回の API 呼び出しへ置換する。
9. **PERF-H2（予実レポート・工数集計の最適化）**:
   - `TimeReportService#getBudgetReport` の `issueRepository.findAll()` を、閲覧可能プロジェクト ID 絞り込み＋`JOIN FETCH`（`project`, `tracker`, `status`, `version`）付きクエリへ置換する。
   - `TimeEntryRepository` へ SQL `SUM` / `COUNT` / `GROUP BY` 集計クエリを追加し、`TimeEntryService#summarizeTimeEntries`・`TimeReportService#getBudgetReport`（チケット別実績工数合計）のメモリ全件ロードを解消する。
10. **PERF-H3（横断検索の N+1 解消）**:
    - `GlobalSearchService` の各 `Specification`（`Issue`, `WikiPage`, `IssueJournal`, `RepositoryCommit`, `News`, `NewsComment`）に `query.getResultType() != Long.class` ガード付きの `root.fetch(...)` を適用し、DTO 変換時の LAZY N+1 を解消する。
11. **PERF-H4（ニュース一覧・Wiki 一覧の最適化）**:
    - `NewsService#listNews` / `getPermissions` で所属プロジェクト・ロール情報を 1 クエリで取得し、行ごとの権限判定を O(1) メモリ判定化＋`project` / `author` の fetch 適用。
    - `WikiPageRepository` へ `content` 列を除外し `updatedBy` を `JOIN` した一覧 DTO プロジェクションクエリを追加し、`WikiService#listPages` から利用する。
12. **PERF-H5（バルク DELETE 化）**:
    - `IssueAttachmentRepository#deleteByIssueId`、`WikiPageRevisionRepository#deleteByWikiPageId`、`NewsCommentRepository#deleteByNewsId`、`IssueJournalRepository#deleteByIssueId` を `@Modifying @Query("DELETE FROM ...")` の単一バルク DELETE クエリへ変更する（必要に応じて関連子テーブルの削除順序・`clearAutomatically`/`flushAutomatically` を担保）。
13. **PERF-M1（Frontend 不要・重複 API 呼び出し削減）**:
    - `TimeReportController#report` はアクティブタブ（`summary` または `budget`）の集計 API のみ実行する。
    - `AdminHolidayController` は祝日一覧を 1 回取得しメモリ上で年リスト抽出／絞り込みを行う。
    - `WikiController#export` は Backend の `Content-Disposition` レスポンスヘッダを中継し、`getWikiPage` の重複呼び出しを削除する。
14. **PERF-M2（DB インデックス追加）**:
    - `DDL/01_create_tables.sql` および冪等マイグレーション `DDL/12_add_issue_version_and_indexes.sql`（`CREATE INDEX IF NOT EXISTS`）へ不足インデックス 11 本を追加する。
15. **PERF-M3（バッチフェッチ・`Pageable` 上限・`MyPageService` 最適化）**:
    - `backend/src/main/resources/application.yml` に `spring.jpa.properties.hibernate.default_batch_fetch_size: 50` を設定する。
    - `IssueController` / `TimeEntryController` の `Pageable` サイズに上限（例：最大 500、既定 20。既存の一覧最大 500 件仕様を壊さない上限とする）を適用する。
    - `MyPageService` の上位 10 件取得に `PageRequest.of(0, 10)` 等を適用して DB 側で件数制限する。

**Alternatives** (optional):

- **BUG-H6 の `Issue` `@Version` 導入範囲**: `WikiPage.version` は既存列への `@Version` 付与のみで DDL 変更不要だが、`Issue` への `@Version` 追加は `issues.version` 列の DDL 追加を伴う。既存 DB との互換性は `ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 0` で担保可能。
- **PERF-M3 の `Pageable` 上限**: チケット一覧画面の「表示件数」選択（最大 500 件）との整合性を保つため、上限は 100 ではなく **500** とするのが安全。

**Files likely to change**:

- Backend Entities / DDL / Config:
  - `DDL/01_create_tables.sql`, `DDL/12_add_issue_version_and_indexes.sql`（新規）
  - `backend/src/main/resources/application.yml`
  - `backend/src/main/java/org/parfait/prjmgr/backend/entity/{WikiPage,Issue}.java`
- Backend Exception / DTO / Repositories / Services / Controllers:
  - `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/dto/{IssueRequest,TimeEntryRequest}.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/repository/{UserRepository,IssueRepository,TimeEntryRepository,WikiPageRepository,IssueAttachmentRepository,WikiPageRevisionRepository,NewsCommentRepository,IssueJournalRepository}.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/service/{WikiService,IssueService,IssueBulkCsvService,ProjectService,UserService,RoadmapService,IssueTemplateService,HolidayService,TimeReportService,TimeEntryService,GlobalSearchService,NewsService,MyPageService}.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/controller/{IssueController,TimeEntryController}.java`
- Frontend:
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/{IssueController,KanbanController,TimeReportController,AdminHolidayController,WikiController}.java`
- 関連テストファイル（Backend / Frontend 既存テスト更新および新規テスト追加）
- 関連ドキュメント（`docs/02_table_design.md`, `docs/03_interface.md`, `docs/screens/README.md` 等）

**Tests to add or update**:

- **BUG-H6**: `WikiIntegrationTest` で版競合（同時更新・`restoreRevision` 競合）が 409 Conflict になることを検証。
- **BUG-H7**: 不正 JSON・型不一致・不正 `sort` 指定で統一 `ErrorResponse`（400）が返るテスト。
- **BUG-M1**: `BackendApiClient` が 401 を `UnauthorizedSessionException` として送出し、業務例外 `catch` を持つコントローラ（例：`IssueController`・`NewsController`）でも 401 時にセッション破棄＋`/login` リダイレクトされる MockMvc テスト。
- **BUG-M6**: チケット／プロジェクトの 2 段循環参照（A→B→A）が 400 で拒否されるテスト。
- **BUG-M7**: 最後の有効システム管理者の自己降格が 400 で拒否され、管理者が 2 名以上いれば降格成功するテスト。
- **BUG-M8**: `RoadmapServiceTest` / `RoadmapControllerIntegrationTest` で親子チケットの予定工数が二重計上されないことを検証。
- **BUG-M9**: 負の工数・桁あふれ・255 文字超テンプレート展開・範囲外年指定が 400 で拒否されるテスト。
- **PERF-H1**: `POST /api/issues/batch-get` の認可・一括取得テスト、および Frontend `IssueBulkEditCsvControllerTest` で 1 回の `getIssuesByIds` 呼び出しに集約されることを検証。
- **PERF-H2〜H5 / PERF-M1〜M3**: 予実レポート・横断検索・ニュース一覧・Wiki 一覧・添付削除・`TimeReportController` アクティブタブ限定呼び出し（非アクティブタブ API 未呼び出し `never()` 検証）・`AdminHolidayController` 単一呼び出し検証・`WikiController#export` 単一呼び出し検証。

## Risks & Considerations

- **変更規模の大きさ**: 15 項目が Backend・Frontend・DDL にまたがるため、1 つずつ確実にテストを通しながら適用し、既存 113（Backend）＋ 123（Frontend）テストを一切壊さないよう注意すること。
- **JPA `@Version` と `WikiService` の手動バージョン管理の競合（BUG-H6）**: `WikiPage.version` に `@Version` を付けると、Hibernate が UPDATE 時に自動で `version` を +1 インクリメントする。既存の `WikiService#updatePage` や `restoreRevision` で `page.setVersion(page.getVersion() + 1)` を手動実行している場合、二重インクリメントや意図しない挙動にならないよう、`WikiService` のバージョン採番とリビジョン保存ロジックを慎重に整合させること。
- **バルク DELETE と永続化コンテキストの整合性（PERF-H5）**: `@Modifying(clearAutomatically = true, flushAutomatically = true)` を付けると同一トランザクション内の管理エンティティがデタッチされる。`IssueService#deleteIssue` 等でバルク削除後に `issueRepository.delete(issue)` を呼ぶ場合、デタッチによる例外が起きないよう `flushAutomatically = true` のみとするか削除順序を確認すること。
- **`TimeReportControllerTest` の既存アサーション（PERF-M1）**: Step 1 で更新した `TimeReportControllerTest` や既存テストが、`tab=summary` と `tab=budget` の両 API が同時に呼ばれる前提になっていないか確認し、アクティブタブのみ呼ばれる新仕様へ合わせてテストを更新すること。
- **401 例外変更の影響（BUG-M1）**: `HomeController#index` では 401 時にトップページを未ログイン表示へフォールバックする特殊仕様があるため、`UnauthorizedSessionException` を受けた際の挙動が壊れないよう `HomeController` も確認すること。

## Open Questions

- 現時点で仕様上のブロッカーとなる未確定事項なし（`Pageable` 上限は既存チケット一覧の最大 500 件表示に合わせて 500、`Issue` `@Version` は既存 DB 互換の `DEFAULT 0` 列追加として進行可能）。
