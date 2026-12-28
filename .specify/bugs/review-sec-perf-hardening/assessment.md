# Bug Assessment: セキュリティ残存 Medium 完遂＋DB 集計・N+1 性能ボトルネック解消（13 項目）

- **Slug**: review-sec-perf-hardening
- **Created**: 2026-12-28
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> セキュリティ残存 Medium 完遂＋性能ボトルネック解消
>
> - セキュリティ残存 Medium 一掃（SEC-M1〜M5, SEC-M7, SEC-M8）
>   - 非公開プロジェクト境界の完全閉塞（SEC-M1 CSV 非公開識別子秘匿、SEC-M2 親プロジェクト権限、SEC-M3 関連チケット非公開フィルタ、SEC-M7 工数元プロジェクト権限）
>   - SEC-M4 LIKE エスケープ共通化、SEC-M5 セッション Cookie secure/タイムアウト、SEC-M8 シークレット検証のフェイルクローズ化（本番稼働前必須）
> - DB 集計・N+1 残存解消（PERF-H2, PERF-M2〜M5, PERF-M1 即効部）
>   - PERF-H2: TimeReportService / TimeEntryService の TimeEntry 全件メモリロードを SQL GROUP BY/SUM/COUNT へ移行
>   - PERF-M2: GlobalSearchService の二重 COUNT(*) 全表スキャン＆二重 LEFT JOIN 解消
>   - PERF-M3 / PERF-M4: WikiService 検索時プロジェクション化、NewsService fetch 追加、残り 3 リポジトリのバルク DELETE 化
>   - PERF-M1（即効部）: TimeReportController の budget タブ不要 listUsers 削減、getMasters 短期キャッシュ導入

出典：`docs/98_review_result.md`（2026-12-28 版）および優先実行ロードマップ Step 3 該当 13 項目。

## Symptom

本番運用およびデータ量増加への耐性確保の観点で、以下のセキュリティ上の認可境界漏れ・設定リスク（7 項目）および DB 集計／N+1／不要通信の性能ボトルネック（6 項目）が残存している。

### A. セキュリティ残存 Medium（7 項目）

1. **SEC-M1（CSV `UPSERT` での非公開プロジェクト識別子漏洩＆存在列挙）**: `IssueBulkCsvService` で権限のない非公開プロジェクトのチケット ID や親チケット ID を指定した際、エラー文に `targetProject.getIdentifier()` が含まれて非公開識別子が漏洩し、未存在と権限不足が区別される。
2. **SEC-M2（親プロジェクト指定の IDOR）**: `ProjectService#createProject` / `updateProject` で `request.parentId()` の閲覧／管理権限を未検証のため、一般ユーザーが非公開プロジェクトを親に指定したり存在を判定できる。
3. **SEC-M3（関連チケット一覧での非公開プロジェクト露出）**: `IssueService#findRelations` が起点チケットの閲覧権限のみ確認し、相手側チケットが非公開プロジェクトに属していても関連レコードを全件返却している。
4. **SEC-M4（LIKE ワイルドカード未エスケープ）**: `IssueService` および `NewsService` のキーワード検索で `\`, `%`, `_` がエスケープされず `cb.like(...)` に渡されている。
5. **SEC-M5（セッション Cookie `secure`・アイドルタイムアウト未設定）**: `frontend/src/main/resources/application.yml` に `server.servlet.session.cookie.secure` および `server.servlet.session.timeout` が未設定。
6. **SEC-M7（工数本人更新・削除時の元プロジェクト権限未検証）**: `TimeEntryService#updateTimeEntry`（本人更新時）は移動先 `targetProjectId` のみ検証し、`deleteTimeEntry`（本人削除時）はプロジェクト権限を未検証のため、非公開プロジェクトから除名／`TIME_LOG` 剥奪後も自身の過去工数を削除・別プロジェクトへ移動できる。
7. **SEC-M8（シークレット厳格検証のフェイルオープン設計）**: `JwtTokenProvider`・`SecretCryptoService` の `strictMode` が `prod` プロファイルまたは `APP_SECURITY_STRICT_SECRETS=true` のオプトイン時のみ有効であり、プロファイル未指定（デフォルト／`compose.yaml`）では既定開発鍵＋JWT 鍵フォールバックで起動が通ってしまう。

### B. DB 集計・N+1 残存解消（6 項目）

8. **PERF-H2（`TimeEntry` 全件メモリロード集計）**: `TimeReportService#getBudgetReport`（全期間）・`getSummary`（対象期間全件・`targetUserId`/`activityName` まで Java ループフィルタ）・`TimeEntryService#summarizeTimeEntries`（`findAll(spec)` 全件ロード）がいずれも SQL `GROUP BY`/`SUM`/`COUNT` を使わず全 `TimeEntry` エンティティを JVM ヒープへロードして集計している。
9. **PERF-M2（横断検索の二重 `COUNT(*)` 全表 LIKE スキャン＆二重 `LEFT JOIN`）**: `GlobalSearchService` が 6 種別で `count(spec)` 実行直後に `Page` を返す `findAll(spec, req)` を呼ぶため、ページング用の 2 回目の `COUNT(*)` が毎回走る。また `buildNewsSpec` / `buildNewsCommentSpec` で `fetch` と `join` を併用し SQL 上で二重 `LEFT JOIN` が発生している。
10. **PERF-M3（Wiki 検索時巨大 `content` 全件ロード＆News 未 fetch・`findAll()`）**: `WikiService#listPages` はキーワード検索あり時に依然 `findByProjectIdOrderByTitleAsc` で全ページの `content` をロード＋`updatedBy` N+1 が発生。`NewsService#listNews` の `Specification` に `project`/`author` の `fetch` がなく、`getPermissions` で管理者時に `projectRepository.findAll()` を実行している。
11. **PERF-M4（派生削除のバルク DELETE 化漏れ 3 件）**: `IssueCommitRepository#deleteByCommitRepositoryId`、`RepositoryCommitRepository#deleteByRepositoryId`、`UserGroupMemberRepository#deleteByIdGroupId` が派生削除メソッドのまま全件 SELECT 後 1 件ずつ削除している。
12. **PERF-M5（一括 CSV のループ内個別クエリ＆`MyPageService` 全件ロード）**: `IssueBulkCsvService` が最大 500 行ループ内で個別に `findById` / `hasChildren` を発行している。
13. **PERF-M1 即効部（不要 `listUsers`・`getMasters` 毎回取得）**: `TimeReportController` が作業者フィルタを使わない `budget` タブでも毎回 `apiClient.listUsers(token)` を呼び出している。また変更頻度の低い `BackendApiClient#getMasters` が毎リクエスト実行されている。

## Reproduction

1. **SEC-M1**: 非公開プロジェクト B のチケット ID を指定し、権限のないユーザーで `POST /api/issues/import`（`UPSERT`）を実行する → エラーメッセージに非公開プロジェクト B の識別子が含まれる。
2. **SEC-M2**: 一般ユーザーが非公開プロジェクトの ID を `parentId` にして `POST /api/projects`（または `PUT /api/projects/{id}`）を送る → 権限エラーにならず親子設定が通る。
3. **SEC-M3**: 公開プロジェクトのチケット A と非公開プロジェクトのチケット B を関連付け、部外者ユーザーで `GET /api/issues/{A}/relations` を呼ぶ → 非公開チケット B の関連レコードが返却される。
4. **SEC-M4**: チケット一覧またはニュース一覧のキーワードに `%` や `_` を入力して検索する → 文字リテラルではなくワイルドカードとして全件ヒットする。
5. **SEC-M5**: `frontend/src/main/resources/application.yml` を確認すると `session.cookie.secure` と `session.timeout` が未定義。
6. **SEC-M7**: プロジェクト A で工数を記録した後、そのユーザーをプロジェクト A から除名し、`DELETE /api/time-entries/{id}` または `PUT /api/time-entries/{id}`（別プロジェクト B へ移動）を実行する → 403 にならず成功する。
7. **SEC-M8**: `SPRING_PROFILES_ACTIVE` 未指定・`JWT_SECRET`/`APP_CRYPTO_SECRET` 未設定でバックエンドを起動する → 既定開発鍵で起動が成功してしまう。
8. **PERF-H2 / PERF-M2〜M5 / PERF-M1**: 工数集計／予実レポート・横断検索・Wiki キーワード検索・ニュース一覧・CSV インポート・工数レポート `budget` タブ表示時の SQL ログおよび API 呼び出しを観測すると、全件ロード・二重 `COUNT(*)`・二重 `LEFT JOIN`・個別ループクエリ・不要 `listUsers`・`getMasters` 毎回呼び出しが発生する。

## Suspected Code Paths

- `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueBulkCsvService.java:597-641, 791-807` — 非公開プロジェクト識別子のエラー文露出およびループ内個別 `findById`/`hasChildren`（`SEC-M1`, `PERF-M5`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectService.java:100-165, 360-366` — `createProject`/`updateProject` の `parentId` 権限チェック欠落（`SEC-M2`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueService.java:364-372, 808-814` — `findRelations` 非公開フィルタ欠落および LIKE 未エスケープ（`SEC-M3`, `SEC-M4`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/NewsService.java:107-177, 198-206` — LIKE 未エスケープ、`project`/`author` 未 fetch、`getPermissions` の `projectRepository.findAll()`（`SEC-M4`, `PERF-M3`）。
- `frontend/src/main/resources/application.yml:1-10` — `session.cookie.secure`・`session.timeout` 未設定（`SEC-M5`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeEntryService.java:89-99, 141-179` — 本人更新・削除時の元プロジェクト権限未検証および `summarizeTimeEntries` 全件ロード（`SEC-M7`, `PERF-H2`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtTokenProvider.java:50-76`・`service/SecretCryptoService.java:49-98`・`backend/src/main/resources/application.yml:29-36`・`compose.yaml:44-52` — `strictMode` のオプトイン設計（`SEC-M8`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeReportService.java:103-131, 195-204`・`repository/TimeEntryRepository.java:53-84` — `TimeEntry` 全件メモリロード集計（`PERF-H2`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/GlobalSearchService.java:195-278, 405-455` — 二重 `COUNT(*)`・二重 `LEFT JOIN`（`PERF-M2`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/WikiService.java:97-125`・`repository/WikiPageRepository.java` — 検索時の `content` 全件ロード（`PERF-M3`）。
- `backend/src/main/java/org/parfait/prjmgr/backend/repository/{IssueCommitRepository,RepositoryCommitRepository,UserGroupMemberRepository}.java` — 派生削除 3 件（`PERF-M4`）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeReportController.java:120-143`・`client/BackendApiClient.java`（`getMasters`） — `budget` タブ不要 `listUsers`・`getMasters` 毎回呼び出し（`PERF-M1`）。

## Root Cause Hypothesis

13 項目すべてコード・設定ファイル上で直接確認できる明確なセキュリティ／性能課題である（**confidence: high**）。認可チェックの横展開漏れ（CSV・親プロジェクト・関連チケット・工数本人操作）、フェイルオープンなシークレット既定、および機能追加時に小規模データ前提で実装したメモリ集計・二重クエリ・派生削除がそのまま残存したことが直接原因である。

## Proposed Remediation

**Preferred**:

### A. セキュリティ残存 Medium（7 項目）

1. **SEC-M1（`IssueBulkCsvService.java`）**:
   - `UPSERT` 時の既存チケット不在・編集権限不足・親チケット権限不足のエラーメッセージから非公開プロジェクト識別子（`targetProject.getIdentifier()`）を除去し、「指定されたチケットが存在しないか編集権限がありません (ID=...)」等の統一メッセージへ変更する（権限のない非公開プロジェクトの所属不一致チェックも権限不足時はスキップまたは統一メッセージとする）。
2. **SEC-M2（`ProjectService.java`）**:
   - `createProject` および `updateProject` で `request.parentId() != null` の場合、親プロジェクトに対する `authorizationService.requireProjectView(candidateParent, operatorUserId)`（変更がない既存親維持時を除く、または常に）を検証し、非公開プロジェクトへの無権限紐付け・存在判定を遮断する。
3. **SEC-M3（`IssueService.java`）**:
   - `findRelations(Long issueId, Long userId)` で `authorizationService.findAccessibleProjectIds(userId)`（管理者はスキップ）を取得し、`relation.getIssueFrom()` と `relation.getIssueTo()` の双方のプロジェクトが閲覧可能な関連のみ返却する。
4. **SEC-M4（共通 `LikePatternUtils`＋`IssueService`, `NewsService`, `GlobalSearchService`）**:
   - `backend/.../service/LikePatternUtils.java`（`escapeLike(String)`・`toContainsPattern(String)`・`ESCAPE_CHAR = '\\'`）を新設し、`IssueService`・`NewsService`・`GlobalSearchService` の全 `cb.like(..., pattern, '\\')` を共通化する。
5. **SEC-M5（`frontend/src/main/resources/application.yml`）**:
   - `server.servlet.session.timeout: ${SESSION_TIMEOUT:24h}` および `server.servlet.session.cookie.secure: ${SESSION_COOKIE_SECURE:false}` を追加する（本番 HTTPS 環境では `SESSION_COOKIE_SECURE=true` を設定）。
6. **SEC-M7（`TimeEntryService.java`）**:
   - `updateTimeEntry`（本人更新時）で `originalProjectId` に対する `TIME_LOG` 権限も必須検証する（`originalProjectId` と `targetProjectId` が異なる場合は双方検証）。
   - `deleteTimeEntry`（本人削除時）でも `entry.getProject().getId()` に対する `TIME_LOG` 権限を必須検証する。
7. **SEC-M8（`JwtTokenProvider.java`, `SecretCryptoService.java`, `backend/src/main/resources/application.yml`, `compose.yaml`）**:
   - `isRelaxedProfile(Environment)`（アクティブプロファイルに `dev` または `test` を含む場合のみ `true`）を導入し、**デフォルト（プロファイル未指定）を含むそれ以外はすべて厳格モード（フェイルクローズ）**とする（`app.security.strict-secrets` が明示的に `true` なら `dev`/`test` でも厳格化）。
   - `backend/src/test/resources/application.yml` には既に 32 バイト以上の独立した `app.jwt.secret`・`app.crypto.secret` が設定済みのため、既存全テスト（プロファイル未指定）はそのまま通る。ローカル開発用の `compose.yaml` には `SPRING_PROFILES_ACTIVE: ${SPRING_PROFILES_ACTIVE:-dev}`（または環境変数での本番鍵指定ガイド）を設定して開発起動互換性を維持する。

### B. DB 集計・N+1 残存解消（6 項目）

8. **PERF-H2（`TimeEntryRepository.java`, `TimeEntryService.java`, `TimeReportService.java`）**:
   - **`TimeEntryService#summarizeTimeEntries`**: `EntityManager` の Criteria API で同一 `Specification` 条件のまま `SELECT COALESCE(SUM(hours), 0), COUNT(id)` を 1 クエリ実行し、`findAll(spec)` 全件ロードを廃止する。
   - **`TimeReportService#getBudgetReport`**: `TimeEntryRepository` に `SELECT t.issue.id, COALESCE(SUM(t.hours), 0) FROM TimeEntry t WHERE t.project.id IN :projectIds AND t.issue IS NOT NULL GROUP BY t.issue.id` および `SELECT t.project.id, COALESCE(SUM(t.hours), 0) FROM TimeEntry t WHERE t.project.id IN :projectIds AND t.issue IS NULL GROUP BY t.project.id` の 2 本の SQL 集計クエリを追加し、`findForBudgetReport` の全期間全件ロードを廃止する。
   - **`TimeReportService#getSummary`**: `TimeEntryRepository` に `(:targetUserId IS NULL OR t.user.id = :targetUserId)`・`(:activityName IS NULL OR t.activityName = :activityName)` を WHERE 句へ組み込んだ集計用クエリ（`GROUP BY` による軸別集計および日別 `spentOn` 集計 `SELECT t.spentOn, SUM(t.hours), COUNT(t.id) ... GROUP BY t.spentOn` → Java 側で日／週／月バケット合算）を追加し、エンティティ全件ロードと Java 側フィルタを廃止する（H2・PostgreSQL 双方で完全互換な標準 JPQL）。
9. **PERF-M2（`GlobalSearchService.java`）**:
   - 選択中の種別（`selectedTypes.contains(type)`）では事前 `count(spec)` を廃止し、`findAll(spec, req)` の返り値 `Page#getTotalElements()` をそのまま `facetCounts` へ格納する（未選択種別のみ `count(spec)` を実行）。これにより選択種別の全表 `LIKE` カウント回数を半減させる。
   - `buildNewsSpec` / `buildNewsCommentSpec` で `isDataQuery(query)` 時は `Fetch` を `Join` へキャスト再利用し、二重 `LEFT JOIN` を解消する。
10. **PERF-M3（`WikiPageRepository.java`, `WikiService.java`, `NewsService.java`, `ProjectRepository.java`）**:
    - `WikiPageRepository` にキーワード検索対応の軽量 DTO プロジェクションクエリ（`content` 列を返却せず `WHERE w.project.id = :projectId AND (LOWER(w.title) LIKE :pattern ESCAPE '\\' OR LOWER(w.content) LIKE :pattern ESCAPE '\\')`＋`LEFT JOIN w.updatedBy`）を追加し、`WikiService#listPages` 検索あり時の `content` 全件メモリロード＆N+1 を解消する。
    - `NewsService#listNews` の `Specification` に `isDataQuery(query)` ガード付き `root.fetch("project", JoinType.LEFT)` / `root.fetch("author", JoinType.LEFT)`（`Fetch` を `Join` へ再利用）を追加し、`getPermissions` 管理者時は `projectRepository.findAllIds()`（`SELECT p.id FROM Project p ORDER BY p.id ASC`）へ置換する。
11. **PERF-M4（`IssueCommitRepository.java`, `RepositoryCommitRepository.java`, `UserGroupMemberRepository.java`）**:
    - 3 リポジトリの派生削除メソッドを `@Modifying(flushAutomatically = true) @Query("DELETE FROM ...")` の単一バルク DELETE へ変更する（`IssueCommitRepository` はサブクエリ `WHERE ic.commit.id IN (SELECT c.id FROM RepositoryCommit c WHERE c.repository.id = :repositoryId)` で H2/PostgreSQL 両対応）。
12. **PERF-M5（`IssueBulkCsvService.java`）**:
    - CSV `UPSERT` 処理の事前検証フェーズで、全行の更新対象 `id` 群および参照 `parentId` 群を収集し、`issueRepository.findAllById(allIds)` および `issueRepository.findParentIdsWithChildren(allIds)` で一括事前ロードして `Map<Long, Issue>` 参照へ切り替える。
13. **PERF-M1 即効部（`TimeReportController.java`, `BackendApiClient.java`）**:
    - `TimeReportController#report` で `apiClient.listUsers(token)` を `summary` タブ時のみ実行し、`budget` タブ時は `List.of()` とする。
    - `BackendApiClient#getMasters` に短期 TTL キャッシュ（例：60 秒、`volatile` キャッシュレコード＋タイムスタンプ判定、テストでの別ポート／別 URL でも安全にインスタンス単位保持）を導入する。

**Alternatives** (optional):

- **PERF-H2 の期間推移（週／月）集計**: PostgreSQL 固有の `DATE_TRUNC` を使うと H2 テスト DB と互換性が崩れるため、DB 側で `GROUP BY t.spentOn`（日付単位、1 ヶ月で最大 31 行・1 年でも最大 366 行）まで圧縮し、Java 側で `DAILY`/`WEEKLY`/`MONTHLY` へ合算する方式が H2/PostgreSQL 完全互換かつ十分に高速。
- **SEC-M8 のローカル開発互換**: `compose.yaml` に `SPRING_PROFILES_ACTIVE: ${SPRING_PROFILES_ACTIVE:-dev}` を入れることで、`docker compose up` の開発体験を壊さず、本番環境（`SPRING_PROFILES_ACTIVE=prod` またはプロファイル未指定で単独 jar 起動）をフェイルクローズで保護できる。

**Files likely to change**:

- Backend 新規：
  - `backend/src/main/java/org/parfait/prjmgr/backend/service/LikePatternUtils.java`
- Backend 更新：
  - `backend/src/main/java/org/parfait/prjmgr/backend/service/{IssueBulkCsvService,ProjectService,IssueService,NewsService,TimeEntryService,TimeReportService,GlobalSearchService,WikiService,SecretCryptoService}.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtTokenProvider.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/repository/{TimeEntryRepository,WikiPageRepository,ProjectRepository,IssueCommitRepository,RepositoryCommitRepository,UserGroupMemberRepository}.java`
  - `backend/src/main/resources/application.yml`
- Frontend / Infra 更新：
  - `frontend/src/main/resources/application.yml`
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeReportController.java`
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
  - `compose.yaml`
- テストファイル（新規／更新）：
  - `backend/src/test/java/org/parfait/prjmgr/backend/SecPerfHardeningTest.java`（新規：`SEC-M1〜M4`, `SEC-M7`, `SEC-M8`, `PERF-H2`, `PERF-M3` 統合検証）
  - `backend/src/test/java/org/parfait/prjmgr/backend/SecretCryptoAndCommitParserTest.java`（更新：デフォルトプロファイルでのフェイルクローズ検証）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/TimeReportControllerTest.java`（更新：`budget` タブで `listUsers` 未呼び出し検証）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java`（更新：`getMasters` キャッシュによるバックエンド呼び出し回数削減検証）

**Tests to add or update**:

- **SEC-M1**: 非公開プロジェクトのチケット ID に対する CSV `UPSERT` エラーメッセージに非公開プロジェクト識別子が含まれないことを検証。
- **SEC-M2**: 閲覧権限のない非公開プロジェクトを `parentId` に指定したプロジェクト作成・更新が 403 で拒否されることを検証。
- **SEC-M3**: 公開チケットと非公開チケットの関連取得（`GET /api/issues/{id}/relations`）で部外者には非公開側関連が除外されることを検証。
- **SEC-M4**: チケット検索・ニュース検索で `%`・`_` キーワードがワイルドカード展開されずリテラル一致のみ返すことを検証。
- **SEC-M7**: プロジェクトから除名／`TIME_LOG` 剥奪された本人の過去工数更新・削除が 403 で拒否されることを検証。
- **SEC-M8**: プロファイル未指定（デフォルト）の `Environment` で既定鍵・空暗号鍵が `IllegalStateException` で fail-fast し、`dev` / `test` プロファイル明示時のみ緩和されることを検証。
- **PERF-H2 / PERF-M2〜M5**: 既存の `TimeReportIntegrationTest`, `GlobalSearchIntegrationTest`, `WikiIntegrationTest`, `NewsIntegrationTest`, `IssueBulkEditCsvTest`, `GitHubRepoIntegrationTest` 全パスに加え、`summarizeTimeEntries`・予実レポート・多軸集計・Wiki キーワード検索の正確性を検証。
- **PERF-M1**: `TimeReportControllerTest` で `tab=budget` 時に `apiClient.listUsers` が呼ばれないこと（`never()`）、および `BackendApiClientTest` で `getMasters` の連続 2 回呼び出しが HTTP 1 回で済むことを検証。

## Risks & Considerations

- **SEC-M8 の既存 `@SpringBootTest` および開発起動への影響**: `backend/src/test/resources/application.yml` に 32 バイト以上の独立したテスト鍵が既に設定されているため既存 `@SpringBootTest` は問題なく起動する見込みだが、`JwtTokenProvider` / `SecretCryptoService` を `@Autowired` 経由でプロファイル未指定で生成している全テストを必ず確認すること。また `compose.yaml` には `SPRING_PROFILES_ACTIVE: ${SPRING_PROFILES_ACTIVE:-dev}` を設定し、ローカル開発での起動互換性を維持すること。
- **SEC-M7 の既存テストへの影響**: 既存の `TimeEntry` テストで `TIME_LOG` 権限を持たないユーザーが自分の工数を更新・削除するケースがないか全テストで確認すること。
- **PERF-H2 の小数丸め・空集合互換性**: SQL `SUM` は該当 0 件時に `NULL`（`COALESCE` で `0`）を返すため、`BigDecimal` のスケール（`scale(2, HALF_UP)`）や 0 件時のレスポンス形式が既存 `TimeReportIntegrationTest` と完全一致することを検証すること。
- **PERF-M1 の `getMasters` キャッシュとテスト分離**: `BackendApiClient` はインスタンスフィールドとしてキャッシュを保持するため、テスト間で異なる `BackendApiClient` インスタンスを生成していれば干渉しない。本番ではマスタ（トラッカー・ステータス・優先度・ロール）は起動時初期データ中心で変更頻度が極めて低いため、TTL 60 秒の短期キャッシュで安全に効果を得られる。

## Open Questions

- 現時点で仕様上のブロッカーとなる未確定事項なし（13 項目すべて原因・修正方針・互換性配慮が明確であり、`/speckit-bug-fix slug=review-sec-perf-hardening` へ進行可能）。
