# コードレビュー結果（観点別まとめ）

- **対象システム**: `prj-mgr`（`backend/`・`frontend/`・`DDL/`・`DML/`・`compose.yaml`）
- **レビュー実施日**: 2026-12-28（前回 2026-12-25 版からの全面再監査）
- **対象範囲**: 最新コードベース全体（Backend 本体 212 ファイル／テスト 44 ファイル・118 件、Frontend 本体 83 ファイル／テスト 37 ファイル・125 件、テンプレート 36 画面、DDL 12 本、レビュー指摘対応 Step 1〜4 適用後）
- **レビュー観点**:
  1. セキュリティ
  2. バグ・エッジケース・データ整合性
  3. パフォーマンス
  4. 設計・保守性

---

## 全体総評

前回レビュー（2026-12-25・計 47 件［High 18 / Medium 22 / Low 7］）に対する **Step 1〜4 の改善施策**により、実機操作で即不具合となっていた重要バグ（カンバン HTTP `PATCH` 失敗、12 画面のヘッダー未ログイン表示、ニュース Markdown プレビュー空表示、工数予実 `includeClosed` 固定化、削除済みユーザー JWT の 500 化、401 セッション切れ誤捕捉、通信断 Whitelabel 500、検索コメントアンカー欠落）および主要セキュリティ・性能課題（セッション ID ローテーション＆`invalidate()`、`webhookPath` 非管理者マスク、工数 `issueId` 所属整合、閲覧可能プロジェクト解決の一元化、一括編集 API 1 回化、主要 N+1・バルク DELETE、`-Xlint`/`-Werror`・Checkstyle・Spotless・SpotBugs 整備）が着実に解消され、**High 指摘は 18 件から 5 件へ大幅に減少**した。

一方で、Step 1〜4 後のコードベース全体を再監査した結果、**優先的に解消すべき High 指摘 5 件**（`BackendApiClient` 残り 7 メソッドでの `{...}` 入力による 500 クラッシュ、`Pageable` 未検証 `sort` による任意 JPA 関連列走査、`WikiService#restoreRevision` の版競合未検証＆同一内容復元 409＋`Issue.lockVersion` の API/UI 未連携、`DDL/12` の 11 インデックスが `DDL/01`・`compose.yaml` 未反映で Docker 新規環境へ適用されない乖離、`TimeReportService`/`TimeEntryService` の全 `TimeEntry` メモリロード集計）および **Step 1〜4 修正の副作用・見落とし・未実装 UI を含む Medium 28 件・Low 19 件** が検出された。

### 観点別・重要度別サマリー（2026-12-28 時点）

| 観点 | High | Medium | Low | 合計 | 前回 High（12/25） |
| :--- | :---: | :---: | :---: | :---: | :---: |
| **1. セキュリティ** | 2 | 9 | 6 | 17 | 6 |
| **2. バグ・エッジケース・データ整合性** | 1 | 8 | 8 | 17 | 7 |
| **3. パフォーマンス** | 2 | 6 | 2 | 10 | 5 |
| **4. 設計・保守性** | 0 | 5 | 3 | 8 | 0 |
| **合計** | **5** | **28** | **19** | **52** | **18** |

### 前回（2026-12-25）High 18 件の解消状況サマリー

| 区分 | 件数 | 該当旧 ID |
| :--- | :---: | :--- |
| **完全解消** | 9 | `BUG-H1`, `BUG-H2`, `BUG-H3`, `BUG-H4`, `BUG-H5`, `SEC-H3`, `SEC-H5`, `PERF-H1`, `PERF-H3` |
| **概ね解消（残課題・副作用を Medium へ再分類）** | 6 | `SEC-H1`, `SEC-H2`, `SEC-H6`, `BUG-H7`, `PERF-H4`, `PERF-H5` |
| **High のまま残存（部分解消）** | 3 | 旧 `SEC-H4`（→現 `SEC-H1`）、旧 `BUG-H6`（→現 `BUG-H1`）、旧 `PERF-H2`（→現 `PERF-H2`） |

> ※上記 18 件（完全解消 9＋Medium 再分類 6＋High 残存 3 = 18 件）に加え、今回の再監査で **新規 High 2 件**（`SEC-H2`: `Pageable` 任意プロパティ `sort`、`PERF-H1`: `DDL/01`・`compose.yaml` への `DDL/12` インデックス未反映）を特定し、現時点の High は計 5 件。

---

## 1. セキュリティ

### 1.1 High（優先度高）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **SEC-H1** | FE | 部分解消<br>（旧 SEC-H4） | `frontend/.../client/BackendApiClient.java:1144,1151,2038,2077,2082,2146,2154,2217,2219,2497,2506,2509,2511,2579,2585,2587,2790,2795,2802` | `toUriString()` は全廃されたが、`"{keyword}"`＋`build(Map.of(...))` で `{}` を保護しているのは `searchIssues`（`935-938`）と `getGantt`（`1056-1059`）の 2 メソッドのみ。**残り 7 メソッド**（`globalSearch`［全画面ヘッダー検索バー含む］、`listNews`、`listWikiPages`、`getCalendar`、`getKanban`、`getTimeReportSummary`、`getActivities`）は自由入力文字列を直接 `builder.queryParam(...)` へ渡して `builder.build(...)` を呼んでいるため、**検索欄に `{test}` を入力すると `IllegalArgumentException`（未捕捉）で 500 クラッシュ**する。 | 自由入力クエリを受け取る全メソッドをテンプレート変数バインド（`queryParam("q", "{q}")`＋`build(Map.of(...))`）または安全なエンコード共通ヘルパーへ統一し、全 7 メソッドに `{test}&size=9999` テストを追加する。 |
| **SEC-H2** | BE | 新規 | `backend/.../controller/IssueController.java:86,116-123`<br>`backend/.../controller/TimeEntryController.java:56-62` | `GET /api/issues?sort=...` および `GET /api/time-entries?sort=...` が `pageable.getSort()` をホワイトリスト検証せず `JpaSpecificationExecutor#findAll(spec, pageable)` へそのまま渡している。Spring Data JPA はドット区切り関連パスを自動解決するため、認証済みユーザーが **`sort=author.passwordHash,asc` や `sort=user.passwordHash,asc`、`sort=author.email,asc`** を指定すると DB 側で機密列による `ORDER BY` が実行される（順序オラクル＆未インデックス JOIN＋巨大列ソートによる DoS リスク）。 | 両コントローラに許可ソートキーのホワイトリスト（例：`id`, `createdAt`, `updatedAt`, `dueDate`, `startDate`, `priority.displayOrder`, `status.displayOrder`, `spentOn`, `hours` 等）を導入し、許可外キーは 400 Bad Request で拒否する。 |

### 1.2 Medium（優先度中）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **SEC-M1** | BE | 残存 | `backend/.../service/IssueBulkCsvService.java:597-624,628-641,791-807` | CSV インポート（`UPSERT`）で権限のない非公開プロジェクトのチケット ID 指定時に、エラーメッセージへ**非公開プロジェクトの識別子（`targetProject.getIdentifier()`）が漏洩**し、未存在と権限不足が区別される（親チケット ID・プロジェクト識別子も同様）。 | 閲覧権限のないプロジェクト・チケットでは識別子をメッセージに含めず、「対象が存在しないか操作権限がありません」等の統一メッセージへ変更する。 |
| **SEC-M2** | BE | 残存 | `backend/.../service/ProjectService.java:107-118,141-156,360-366` | プロジェクト作成・更新時の `request.parentId()` 設定に親プロジェクトの閲覧／管理権限チェックがなく、一般ユーザーが非公開プロジェクトを親に指定・存在判定できる（IDOR）。 | `parentId != null` の場合、親プロジェクトに対する `requireProjectView`（または `PROJECT_MANAGE`）検証を追加する。 |
| **SEC-M3** | BE | 残存 | `backend/.../service/IssueService.java:808-814` | `findRelations` が起点チケットの閲覧権限のみ確認し、相手側チケットが非公開プロジェクトに属していても関連レコードをそのまま全件返却している。 | `AuthorizationService#findAccessibleProjectIds` を用いて、相手側チケットのプロジェクトを閲覧可能な関連のみ返却する。 |
| **SEC-M4** | BE | 残存 | `backend/.../service/IssueService.java:364-372`<br>`backend/.../service/NewsService.java:142-149` | `GlobalSearchService` では実装済みの LIKE ワイルドカード（`\`, `%`, `_`）エスケープが、`IssueService` と `NewsService` のキーワード検索では依然未実装。 | 共通の LIKE エスケープユーティリティを作成し、`IssueService`・`NewsService`・`GlobalSearchService` で統一適用する。 |
| **SEC-M5** | FE | 残存 | `frontend/src/main/resources/application.yml:4-7` | セッション Cookie の `secure` 属性および `server.servlet.session.timeout`（アイドルタイムアウト）が未設定。 | `secure: ${SESSION_COOKIE_SECURE:false}`（本番は `true`）および JWT 有効期限と整合した `server.servlet.session.timeout` を設定する。 |
| **SEC-M6** | BE / FE / Infra | 部分解消<br>（旧 SEC-H1） | `compose.yaml:47,64`<br>`backend/.../config/HttpLoggingFilter.java:31-34`<br>`frontend/.../client/RestClientLoggingInterceptor.java:20-22` | ① `application.yml` は `INFO` 既定化されたが、`compose.yaml` が依然 `APP_LOG_LEVEL: ${APP_LOG_LEVEL:-DEBUG}` で上書きしており Docker 起動時は既定 `DEBUG` のまま。<br>② 両ログフィルタの機密キー正規表現が `password|secret|token` のみで、`ProjectRepositoryResponse` の `webhookPath`（`/webhooks/github/<webhookToken>`）が `DEBUG` 時に平文出力される。 | ① `compose.yaml` の既定値も `INFO` へ変更する。<br>② 両フィルタのマスク対象に `webhookPath`（または `/webhooks/github/[A-Za-z0-9_-]+` パターン）を追加する。 |
| **SEC-M7** | BE | 部分解消<br>（旧 SEC-H2） | `backend/.../service/TimeEntryService.java:141-145,167-179` | 本人による工数更新（`updateTimeEntry`）は変更先 `targetProjectId` の `TIME_LOG` しか検証せず、本人削除（`deleteTimeEntry`）はプロジェクト権限を未検証。非公開プロジェクトからメンバー除名／`TIME_LOG` 剥奪後も、自身の過去工数を削除したり権限を持つ別プロジェクトへ移動できる。 | 本人更新・削除時でも移動元 `originalProjectId` に対する `TIME_LOG`（または少なくとも閲覧・所属）権限を検証する。 |
| **SEC-M8** | BE / Infra | 部分解消<br>（旧 SEC-H6） | `backend/src/main/resources/application.yml:29-36`<br>`backend/.../security/JwtTokenProvider.java:50-76`<br>`backend/.../service/SecretCryptoService.java:49-98`<br>`compose.yaml:44-52` | シークレット厳格検証（`strictMode`）が `prod` プロファイルまたは `APP_SECURITY_STRICT_SECRETS=true` のオプトイン方式であり、プロファイル未指定（デフォルト・`compose.yaml`）では依然既定開発鍵＋JWT 鍵フォールバックで起動できてしまう（フェイルオープン）。 | `dev`・`test` プロファイル明示時のみ緩和し、プロファイル未指定を含むそれ以外では fail-fast となるフェイルクローズ設計へ反転させる。 |
| **SEC-M9** | FE | 新規 | `frontend/.../config/FrontendSecurityConfig.java:21-29` | Spring Security 既定ヘッダーは有効だが `Content-Security-Policy`（CSP）ヘッダーが未設定。インライン `<script>`（7 画面）や `on*=`（15 箇所）が残存しており XSS 発生時の多層防御が機能しない。 | 残存するインラインスクリプト・イベントハンドラを `static/js/` へ外出ししたうえで、`http.headers(h -> h.contentSecurityPolicy(...))` で `default-src 'self'; script-src 'self'; object-src 'none'; base-uri 'self'` 等を導入する。 |

### 1.3 Low（優先度低）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **SEC-L1** | BE | 残存 | `backend/.../service/UserService.java:285-305,368-383`<br>`backend/.../security/JwtTokenProvider.java:101-171` | パスワード変更・管理者初期化後も既存 JWT が最長 24 時間有効のまま残存する。 | `users` に `token_version`（または `password_changed_at`）を追加し、パスワード変更時にインクリメントして JWT 検証時に照合する。 |
| **SEC-L2** | BE | 残存 | `backend/.../service/IssueAttachmentService.java:108-160,274-284` | 添付ファイル検証が拡張子ベースのみで、実バイナリのマジックバイト未検証。 | `inline` プレビュー対象（PNG/JPEG/GIF/WebP）および PDF について先頭マジックバイト検証を追加する。 |
| **SEC-L3** | FE | 残存 | `frontend/.../templates/issues/detail.html:206`<br>`frontend/.../templates/projects/repository.html:131`<br>`frontend/.../controller/CalendarController.java:583`<br>`frontend/.../controller/GanttController.java:269` | コミット外部リンク `c.htmlUrl` のフロント側スキーム検証（`http://`/`https://` 限定）が未実装。また `toSafeJson` の `</` 置換だけでは `<!--` による script-escaped state 遷移を防げない。 | `c.htmlUrl` は安全 URL 判定ヘルパー経由で出力し、`toSafeJson` は `<`→`\u003c`、`>`→`\u003e`、`&`→`\u0026` 置換の共通ヘルパーへ集約する。 |
| **SEC-L4** | BE | 新規 | `backend/.../controller/UserController.java:102-116`<br>`backend/.../service/UserService.java:83-99`<br>`backend/.../dto/UserResponse.java:7-28` | `GET /api/users`・`GET /api/users/{id}` がロール制限なしで全ユーザー（無効化アカウント含む）の `email`・`admin`・`active` を返却している。 | 非管理者向けには `email` や管理属性を除外したサマリ DTO（または管理系エンドポイントとの分離）を検討する。 |
| **SEC-L5** | FE | 新規 | `frontend/src/main/resources/templates/issues/bulk-form.html:134` | `const BULK_USERS = /*[[${users}]]*/ [];` で `List<UserDto>` をそのまま JS リテラルへシリアライズしており、プルダウン表示に不要な全ユーザーの `email`・`admin`・`active`・`createdAt` が HTML ソースへ露出している。 | 選択肢専用の最小 DTO（`id`, `displayName`, `username` のみ）をモデルへ渡してシリアライズする。 |
| **SEC-L6** | FE | 新規 | `frontend/.../controller/AuthController.java:71-72,123-124,162-169` | ログイン済み状態のままログアウトせず別ユーザーで `/login`・`/register` を実行すると、`rotateOrCreateSession` が `changeSessionId()` のみ行い、前ユーザーの `SearchFilterSessionStore`（検索条件）や `BULK_CREATE_SUBMISSION_TOKENS` をクリアせず引き継ぐ。 | `rotateOrCreateSession` 内で既存セッションを `invalidate()` して新規生成するか、認証・検索・一括トークン属性を明示クリアする。 |

> **XSS / CSRF / オープンリダイレクト監査補足**:
> - 全 `th:utext` **15 箇所**（JSON 埋め込み 2・Markdown 描画 6・検索ハイライト 7）はいずれも `MarkdownRenderer`（Jsoup `Safelist.none()` ベース許可リスト）または `SearchHighlightHelper`（HTML エスケープ先行）を通過しており安全。
> - JS の `innerHTML` 代入は空クリア・固定文言・サーバー側サニタイズ済み HTML のみで、`eval` / `document.write` / `outerHTML` / `insertAdjacentHTML` は 0 件。全 POST フォーム・Ajax POST で CSRF 保護有効、オープンリダイレクトなし。

---

## 2. バグ・エッジケース・データ整合性

### 2.1 High（優先度高）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **BUG-H1** | BE / FE | 部分解消<br>（旧 BUG-H6） | `backend/.../service/WikiService.java:325-355`<br>`backend/.../controller/WikiController.java:204-213`<br>`backend/.../entity/WikiPage.java:43-45`<br>`backend/.../entity/Issue.java:89-91`<br>`backend/.../dto/IssueRequest.java` / `IssueResponse.java` | ① **`WikiService#restoreRevision` の版競合未検証＆同一内容復元 409 バグ**: `restoreRevision` に `expectedVersion` 照合が依然未実装。さらに復元先リビジョンと現在の `title`・`content`・`updatedBy` が完全一致すると Hibernate が `UPDATE wiki_pages` をスキップして `@Version` が増えず、直後の `saveRevision`（`345行`）が **`UNIQUE (wiki_page_id, version)` 違反で 409 失敗**する。<br>② **`Issue.lockVersion` のエンドツーエンド未連携**: `Issue` に `@jakarta.persistence.Version private int lockVersion` を追加したが getter/setter すら未定義で、`IssueResponse` / `IssueRequest` / `IssueService` / Frontend フォームのどこでも送受信・照合しておらず、ユーザー間の画面編集ロストアップデートは依然防げない。 | ① `restoreRevision` へ `expectedVersion` 検証を追加し、同一内容時は `unchanged=true` で無変更返却するか `OPTIMISTIC_FORCE_INCREMENT` で版を進める。<br>② `Issue.lockVersion` に getter を追加して `IssueResponse`・`IssueRequest`（任意項目 `lockVersion`）および `issues/form.html` の hidden input で送受信・競合照合する。 |

### 2.2 Medium（優先度中）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **BUG-M1** | BE | 新規<br>（旧 BUG-H7 副作用） | `backend/.../exception/GlobalExceptionHandler.java:162-169` | `ResponseEntityExceptionHandler` を継承せず `@ExceptionHandler(Exception.class)` を追加したため、`HttpRequestMethodNotSupportedException`（405）・`HttpMediaTypeNotSupportedException`（415）・`NoResourceFoundException`（404）・`MissingServletRequestPartException`（400）等の Spring MVC 標準 4xx 例外がすべて **500 Internal Server Error（＋ERROR ログ）** に化ける。 | これら Spring MVC 標準 4xx 例外の `@ExceptionHandler` を追加し、適切な 400 / 404 / 405 / 415 の `ErrorResponse` を返却する。 |
| **BUG-M2** | BE | 部分解消<br>（旧 BUG-M9） | `backend/.../dto/BulkIssueItemOverride.java:24`<br>`backend/.../service/IssueTemplateService.java:270-296`<br>`DDL/01_create_tables.sql:160`<br>`backend/.../dto/IssueBulkEditRequest.java:32`<br>`backend/.../dto/IssueTemplateItemRequest.java:27`<br>`backend/.../service/IssueBulkCsvService.java:904-908` | ① `BulkIssueItemOverride.estimatedHours` に `@DecimalMin`/`@Digits` がなく、`IssueTemplateService` から `issueService.createIssue` への Java 直接呼出では `@Valid` が効かず、DB 制約 `CHECK (estimated_hours >= 0)` もないため**負の予定工数が DB へそのまま保存可能**。<br>② `IssueBulkEditRequest`・`IssueTemplateItemRequest`・`IssueBulkCsvService` で `NUMERIC(8,2)` の桁あふれ検証が漏れている。 | 全該当 DTO に `@DecimalMin("0.0")`＋`@Digits(integer=6,fraction=2)`、CSV インポートに `precision/scale` 検証、`issues.estimated_hours` に `CHECK (estimated_hours >= 0)` 制約を追加する。 |
| **BUG-M3** | BE | 部分解消<br>（旧 BUG-M6） | `backend/.../service/IssueBulkCsvService.java:791-796,1262-1276` | `hasIssueCycle` が DB 上の既存親子関係のみを辿るため、**同一 `UPSERT` CSV 内で 2 行以上が相互に親を書き換える場合**（例：`#1→#2` と `#2→#1`）は循環検知をすり抜けて DB に循環参照が作成される。 | 全行パース後の予定親マップ（`plannedParentById`）と DB 既存値を合成したグラフ上で循環検証を行う。 |
| **BUG-M4** | FE | 残存＋拡大 | `frontend/.../controller/WikiController.java:107-128,173-204`<br>`frontend/.../controller/IssueController.java:687-690,869-872`<br>`frontend/.../controller/ProjectController.java:115-122,197-205`<br>`frontend/.../controller/IssueTemplateController.java:214-217,272-276`<br>`frontend/.../controller/TimeEntryController.java:156-159` | Wiki（409 編集競合やタイトル重複時）・チケット・プロジェクト・テンプレート・工数の作成／編集エラー時に `redirect:` しているため、入力中の長文本文・タイトル・各種項目が全消失する（`NewsController` のみ入力値保持済みで不統一）。 | `NewsController` に倣い、作成・編集エラー時はリダイレクトせず送信値を `Model` に保持したままフォーム画面を再描画する。 |
| **BUG-M5** | FE | 残存 | `frontend/.../controller/TimeReportController.java:144-158,178-179`<br>`frontend/.../templates/time-entries/report.html:22-28,49-101,177-206` | ① `summary` タブと `budget` タブが単一キー `SCREEN_TIME_REPORT` を共有しているため、片方のタブで「適用」すると他方タブの保存済み条件が上書き消去される。<br>② `summary == null` 時（`budget` タブ表示時やエラー時）に `from` / `to` を無視して当月初日・末日へ強制リセットする（`178-179行`）。 | セッション保存キーをタブ別（`SCREEN_TIME_REPORT_SUMMARY` / `SCREEN_TIME_REPORT_BUDGET`）に分離し、`fromDate` / `toDate` のフォールバックで指定値を維持する。 |
| **BUG-M6** | BE | 新規 | `backend/.../service/TimeReportService.java:187-193,211-235`<br>`backend/.../service/RoadmapService.java:156-161,249-251` | `parentIdsWithChildren` を `versionId`・`includeClosed`・`trackerId` フィルタ前の全チケットから算出しているため、親が集計対象・子がフィルタ除外となる条件では、親が「子持ち」として除外され子も集計外となり**予定工数が 0 に過小計上**される。 | 同一集計スコープ（フィルタ後の対象チケット集合）内に子が存在する親のみ二重計上除外対象とするよう見直す。 |
| **BUG-M7** | FE | 新規 | `frontend/src/main/resources/templates/time-entries/list.html:45-81,113`<br>`frontend/.../controller/TimeEntryController.java:104,111` | ① `TimeEntryController` は 20 件単位でページ取得しているが `time-entries/list.html` に**ページング UI が一切なく、21 件目以降の工数記録を画面から閲覧できない**。<br>② バックエンドに `PUT /api/time-entries/{id}` があるが画面側に工数編集 UI がない。<br>③ 作業時間入力が `min="0"` で 0 時間が送信可能（バックエンド 400）。 | `issues/list.html` 同様のページング UI（前へ／次へ・ページ番号）を追加し、`min="0.01"` へ修正、必要に応じて工数編集 UI を追加する。 |
| **BUG-M8** | FE | 新規 | `frontend/src/main/resources/templates/projects/detail.html:40-78`<br>`frontend/.../controller/ProjectController.java`<br>`frontend/.../client/BackendApiClient.java` | バックエンドは `PUT /api/projects/{projectId}/versions/{versionId}` を実装済みでロードマップ等も完了済みバージョン（`CLOSED`）に対応しているにもかかわらず、フロントエンドにはバージョン作成フォームしかなく**マイルストーンの編集・期日変更・完了（`CLOSED`）／ロック（`LOCKED`）操作 UI およびクライアントメソッドが欠落**している。 | `BackendApiClient#updateVersion`、`ProjectController#updateVersion`、および `projects/detail.html` のバージョン一覧への編集・ステータス切替 UI を追加する。 |

### 2.3 Low（優先度低）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **BUG-L1** | FE | 残存 | `frontend/.../service/WikiLinkPreprocessor.java:45-64,89-97,129-131`<br>`frontend/.../service/MarkdownRenderer.java:114-119` | `WikiLinkPreprocessor` のフェンス長・インラインコード境界判定および記号（`*`, `_`, `\`）エスケープが簡易的。`MarkdownRenderer` が相対パスの Wiki 内部リンクにも無条件で `target="_blank"` を付与し毎回新規タブが開く。 | CommonMark 準拠の境界判定・エスケープへ強化し、`target="_blank"` は外部 URL（`http://`/`https://`）のみ付与する。 |
| **BUG-L2** | FE | 残存 | `frontend/.../templates/issues/detail.html:310-324`<br>`frontend/.../web/FrontendExceptionHandler.java:70-82` | コメント編集をプレビュータブ表示中にキャンセルするとタブ状態が編集タブへ戻らない。また `handleMaxUploadSize` が添付以外の超過を一律「5MB」「`redirect:/issues/import`」へハードコードリダイレクトしている。 | キャンセル時に `[data-md-tab="write"]` へ復帰させ、`handleMaxUploadSize` は `/issues/import` のみ 5MB、未知 URI は汎用メッセージ＋`/` フォールバックとする。 |
| **BUG-L3** | BE | 残存 | `AuthService.java:58-62,76-82` / `IssueService.java:366,631,708` / `IssueBulkCsvService.java:513` / `ActivityService.java:525` / `HolidayService.java:122` / `IssueAttachmentResponse.java:87` | 初回管理者登録の `synchronized` は単一 JVM 内のみ有効。`toLowerCase()`/`toUpperCase()` の `Locale.ROOT` 欠落や入力値 `trim()` の不統一が残存。 | `Locale.ROOT`・入力トリムを統一し、複数インスタンス構成時は PostgreSQL アドバイザリロック等を検討する。 |
| **BUG-L4** | BE | 新規 | `ProjectRequest.java:15` / `ProjectService.java:369-371` / `VersionRequest.java:12` / `ProjectService.java:274-322` / `HolidayService.java:48-55` | `Project.status`・`Version.status` に許可値以外の任意文字列が設定可能。また `HolidayService#listHolidays` は `from` または `to` の片方だけ指定された場合にフィルタを無視して全件返却する。 | ステータス許可値（`ACTIVE`/`ARCHIVED`/`CLOSED`、`OPEN`/`LOCKED`/`CLOSED`）を検証し、`HolidayService` は片側日付指定にも対応（または 400）する。 |
| **BUG-L5** | FE | 新規 | `frontend/src/main/resources/templates/kanban/index.html:212-254` | カード移動成功時の返却 `data.doneRatio`・`data.overdue` がカードフッター DOM へ反映されずリロードまで古い表示が残る。またカード単位の送信中ロックがなく連続操作時に非同期競合・ロールバック崩れが起こり得る。 | 成功時にフッターの進捗率・期限超過ラベルも同期更新し、カードに `data-moving="true"` ロックを付与する。 |
| **BUG-L6** | FE | 新規 | `frontend/src/main/resources/templates/issues/form.html:428-430`<br>`frontend/src/main/resources/templates/issues/bulk-form.html:141-152` | 親チケット要約取得 Ajax（`/issues/{id}/summary`）が `401`（セッション切れ）時にも「該当するチケットが見つかりません」と誤表示する。さらに `bulk-form.html` には正の整数事前チェックと応答受信時の現在入力値一致ガードが欠落。 | `401` 時は再ログイン案内を表示し、両画面の親チケット要約取得を共通外部 JS 化して整数チェック・レース防止を統一する。 |
| **BUG-L7** | FE | 新規 | `frontend/src/main/resources/templates/news/detail.html:125-133`<br>`ProjectController.java:216,295` / `IssueController.java:884,1012,1054` / `TimeEntryController.java:175` | ① `news/detail.html` のコメント編集キャンセル時に `editEl.reset()` を呼ばず破棄した入力が再オープン時に残る。<br>② 削除系 6 エンドポイントが `BackendApiException` を捕捉しておらず、403/404/409 時に元画面ではなくトップページ `/` へ飛ばされる。 | ① キャンセル時に `editEl.reset()` を実行する。<br>② 削除系 6 エンドポイントでも `BackendApiException` を捕捉して操作元画面へリダイレクトする。 |
| **BUG-L8** | FE | 新規 | 通常 POST フォーム群（`issues/form.html` 等）<br>`frontend/src/main/resources/templates/gantt/index.html:6` | ① 二重送信防止が `issues/bulk-form.html` のみに限定されており、通常チケット起票・工数記録等でダブルクリック重複登録が起き得る。<br>② `gantt/index.html:6` の `<link rel="stylesheet" th:href="@{/css/gantt.css}">` が `<head>` 外の `<body>` 内に記述されている。 | ① 共通 JS による送信ボタン一時無効化（必要に応じワンタイムトークン共通化）を展開する。<br>② `layout.html` の `head` フラグメントにページ固有 CSS スロットを設け `<head>` 内へ移す。 |

---

## 3. パフォーマンス

### 3.1 High（優先度高）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **PERF-H1** | BE / DDL / Infra | 部分解消・乖離<br>（旧 PERF-M2） | `DDL/01_create_tables.sql`<br>`DDL/12_add_issue_version_and_indexes.sql`<br>`compose.yaml:31-33` | `DDL/12_add_issue_version_and_indexes.sql` で追加した **11 本の性能インデックスが `DDL/01_create_tables.sql` に一切反映されておらず**、かつ `compose.yaml` は `DDL/01_create_tables.sql` のみ `/docker-entrypoint-initdb.d/` へマウントしているため、**新規構築・Docker 環境では 11 本のインデックスが 1 つも作成されない**。 | 11 本の性能インデックス定義を `DDL/01_create_tables.sql` へ統合する（または `compose.yaml` で `DDL/12` も初期化マウント対象へ追加し、新規・既存環境双方で確実に適用される状態にする）。 |
| **PERF-H2** | BE | 部分解消<br>（旧 PERF-H2） | `backend/.../service/TimeReportService.java:103-131,195-204`<br>`backend/.../service/TimeEntryService.java:89-99`<br>`backend/.../repository/TimeEntryRepository.java:53-84` | `TimeReportService#getBudgetReport` の `issueRepository.findAll()` は解消されたが、① `getBudgetReport` が**全期間・全 `TimeEntry`** をメモリ全件ロードして Java 集計、② `getSummary` も期間内全 `TimeEntry` をロードし `targetUserId`/`activityName` フィルタまで Java ループで実施、③ `TimeEntryService#summarizeTimeEntries` も `findAll(spec)` 全件ロードのままで、SQL `GROUP BY` / `SUM` / `COUNT` が未使用。 | `TimeEntryRepository` に `GROUP BY` / `SUM` / `COUNT` の DB 集計クエリ（および `targetUserId` / `activityName` の WHERE 条件）を追加し、JVM への全件エンティティロードを廃止する。 |

### 3.2 Medium（優先度中）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **PERF-M1** | FE | 部分解消 | `HomeController.java:48-70` (6回) / `IssueController.java:706-733` (7回), `180-316` (5〜6回) / `Calendar`/`Gantt`/`Kanban` (各5〜6回) / `ProjectController.java:133-141` (5回) / `TimeReportController.java:121` | アクティブタブ限定取得・祝日 1 回化・Wiki エクスポート 1 回化は完了したが、主要画面で依然 1 リクエストあたり 5〜7 回の直列 Backend HTTP 通信が発生し、`getMasters` も毎回取得している。また `TimeReportController:121` は作業者フィルタを使わない `budget` タブでも `listUsers` を毎回呼び出している。 | `TimeReportController` の `listUsers` を `summary` タブ時のみに限定し、`getMasters` へ短期キャッシュを導入する。中期的には独立 API 呼び出しの Virtual Threads 並列実行または BFF 集約 API 化を検討する。 |
| **PERF-M2** | BE | 新規<br>（旧 PERF-H3 派生） | `backend/.../service/GlobalSearchService.java:195-278,410-415,440-446` | 6 種別それぞれで `count(spec)` を呼んだ直後に `Page` を返す `findAll(spec, req)` を呼ぶため、Spring Data JPA がページング用の **2 回目の `COUNT(*)` 全表 `LIKE` スキャン**を自動実行している。また `buildNewsSpec` / `buildNewsCommentSpec` で `fetch` と `join` を併用し SQL 上で二重 `LEFT JOIN` が発生している。 | 選択中種別は `findAll(spec, req)` の `page.getTotalElements()` をファセット件数に流用して事前 `count(spec)` を廃止し（未選択種別のみ `count` 実行）、`Fetch` を `Join` へ再利用して二重 `LEFT JOIN` を解消する。 |
| **PERF-M3** | BE | 部分解消<br>（旧 PERF-H4） | `backend/.../service/WikiService.java:106-119`<br>`backend/.../service/NewsService.java:107-177,202` | ① `WikiService#listPages` は検索なし時のみプロジェクション化され、**キーワード検索あり時**は依然 `findByProjectIdOrderByTitleAsc` で全ページの巨大 `content` を全件メモリロード＋`updatedBy` N+1 が発生。<br>② `NewsService#listNews` の `Specification` に `project`/`author` の `fetch` がなく、`getPermissions`（`202行`）で管理者時に `projectRepository.findAll()` を実行している。 | ① キーワード検索あり時も DB 側 `WHERE`＋`content` 除外プロジェクション（`updatedBy` `JOIN` 済み）へ統一する。<br>② `NewsService` の `Specification` に `isDataQuery` ガード付き `root.fetch` を追加し、`getPermissions` は軽量 ID 取得へ見直す。 |
| **PERF-M4** | BE | 部分解消<br>（旧 PERF-H5） | `backend/.../repository/IssueCommitRepository.java:27`<br>`backend/.../repository/RepositoryCommitRepository.java:28`<br>`backend/.../repository/UserGroupMemberRepository.java:19` | 添付・履歴・Wiki 版・ニュースコメントの 4 リポジトリはバルク DELETE 化されたが、上記 3 リポジトリ（コミット紐付け・リポジトリコミット・グループメンバー）が依然派生削除メソッド（全件 SELECT 後 1 件ずつ DELETE）のまま残存している。 | 3 メソッドを `@Modifying(flushAutomatically = true) @Query("DELETE FROM ...")` の単一バルク DELETE へ統一する。 |
| **PERF-M5** | BE | 部分解消<br>（旧 PERF-M3） | `backend/.../service/IssueBulkCsvService.java:242,281,403-405,597,791,864,949,1029-1031`<br>`backend/.../service/MyPageService.java:139-151`<br>`backend/.../service/IssueService.java:261` | `default_batch_fetch_size: 50` と `Pageable` 上限 500 は導入されたが、`IssueBulkCsvService` の最大 500 行ループ内での個別 `findById`/`hasChildren` クエリ、および `MyPageService`・`IssueService(hierarchical=true)` の全件ロード後スライスが残存している。 | 一括編集・CSV インポートで `findAllById`・`findParentIdsWithChildren` による事前バッチロードを適用し、`MyPageService` の件数集計は `COUNT` クエリ＋上位 10 件 `PageRequest` へ分離する。 |
| **PERF-M6** | BE | 新規 | `backend/.../service/GanttService.java:206,231`<br>`backend/.../service/KanbanService.java:177`<br>`backend/.../service/CalendarService.java:182` | 3 サービスとも `issueRepository.findAll(spec)` で該当全チケットをメモリロードしてから Java 側でソート・件数制限している。また `GanttService:231` は表示期間算出前に全年の祝日を無条件取得している。 | `GanttService` の祝日は `computeInitialDateRange` 後に期間絞り込みで取得し、チケット取得も `JOIN FETCH` 付与や DB 側ソート＋上限付き取得（`PageRequest`）へ移行を検討する。 |

### 3.3 Low（優先度低）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **PERF-L1** | FE | 新規 | `frontend/.../client/BackendApiClient.java:118` | `RestClient` 構築時に `BufferingClientHttpRequestFactory` を無条件ラップしているため、既定 `INFO` ログ時および 10MB 添付ファイルダウンロード時にもレスポンスストリームが内部 `byte[]` へコピー保持されヒープ消費が倍増する。 | `DEBUG` 無効時やバイナリ系パスではバッファリングしない条件付きラッパーを導入するか、ダウンロード用非バッファリング `RestClient` を分離する。 |
| **PERF-L2** | BE | 新規 | `backend/.../service/AuthorizationService.java:132-141`<br>`backend/.../repository/ProjectMemberRepository.java:21`<br>`backend/.../service/NewsService.java:158-166`<br>`backend/.../service/IssueAttachmentService.java:212-227` | ① `findProjectIdsWithAnyPermission` が使う `ProjectMemberRepository#findByUserId` で `roles` が未 `JOIN FETCH` であり、かつ `NewsService#listNews` が 2 回連続呼び出ししている。<br>② `IssueAttachmentService#deleteAttachment` が削除対象ファイル名取得のためだけに最大 10MB の `byte[]` をロードしている。 | ① `findByUserIdWithRoles` を追加し、`NewsService` は 1 回の所属取得から編集可・削除可を同時算出する。<br>② 添付削除はメタデータプロジェクション取得＋バルク DELETE へ切り替える。 |

---

## 4. 設計・保守性

### 4.1 Medium（優先度中）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **ARCH-M1** | FE | 部分解消 | `frontend/.../client/BackendApiClient.java` (2,820 行、未使用 `exportWikiPage:2410-2419`)<br>`frontend/.../controller/IssueController.java` (1,555 行)<br>`frontend/.../dto/ApiDtos.java` (1,318 行) | `RestClientExecutor`（93 行）と `IssueAttachmentController`（136 行）の分離に留まり、3 大クラスの肥大化が解消していない（`BackendApiClient` は 2,778→2,820 行へ微増）。また `exportWikiPageWithHeaders` 移行後の旧 `exportWikiPage` が未使用デッドコード化している。 | `RestClient`＋`RestClientExecutor` を共有基盤としてドメイン別 API クライアントへ分割し、`IssueController`（一括編集／一括起票／CSV／コメント）と `ApiDtos`（ドメイン別分割）も段階分割する。未使用 `exportWikiPage` は削除する。 |
| **ARCH-M2** | BE | 部分解消 | `backend/.../service/IssueService.java` (1,152 行)<br>`backend/.../service/IssueBulkCsvService.java` (1,278 行)<br>`backend/.../service/IssueRollupService.java:187-250`<br>`backend/.../service/GitHubWebhookService.java:251-293`<br>`backend/.../service/IssueJournalRecorder.java:68-77` | `IssueService`・`IssueBulkCsvService` は未分割のまま増加。さらに `IssueRollupService` と `GitHubWebhookService` は新設した **`IssueJournalRecorder` を一切使用しておらず**（`IssueRollupService` は `BigDecimal` 生値・`null` 格納で形式乖離残存）、`IssueBulkCsvService:1221-1240` も `recordDiff`/`formatDate` が独自実装のまま。`IssueJournalRecorder#buildJournal` は全クラス未使用。 | 4 サービスすべての履歴差分記録を `IssueJournalRecorder` へ完全統一し、未使用メソッドを削除したうえで両巨大サービスを責務分割する。 |
| **ARCH-M3** | FE | 部分解消<br>（旧 ARCH-M4） | `frontend/.../web/IssueFilterParser.java:1-99`<br>`IssueController:1422-1452` / `CalendarController:162-186` / `GanttController:144-168` / `KanbanController:122-146`<br>`NewsController.java:156-176` ほか 12 コントローラ | ① 新設した **`IssueFilterParser` が本番コードから 1 箇所も参照されていないデッドコード** であり、定数値も `__UNASSIGNED__` と実画面の `unassigned` で不一致。4 コントローラの重複解析がそのまま残っている。<br>② `SearchFilterSessionStore` の保存・復元・リセットが 12 コントローラ 13 メソッドに重複し、**`NewsController#listByProject`（`156-176行`）は API 呼出前保存＆エラー時クリア欠落のまま見落とされている**。 | `IssueFilterParser` の定数を実画面仕様（`unassigned`・ステータス解析含む）へ合わせて 4 コントローラへ実適用する。また `SearchFilterSessionStore` に共通リゾルバを導入し、`NewsController#listByProject` も API 成功後保存へ統一する。 |
| **ARCH-M4** | FE | 部分解消<br>（旧 ARCH-M5） | `frontend/src/main/resources/templates/**/*.html`（全 36 テンプレート）<br>`frontend/src/main/resources/static/js/confirm-action.js:1-29` | `confirm-action.js` 導入で `onsubmit` は 0 件になったが、最新コードベースには依然としてインライン `style=` **409 件**＋`th:style=` **11 件**（計 **420 件**）、インライン `on*=` **15 件**（`onclick` 9 / `onchange` 5 / `oninput` 1）、実行可能インライン `<script>` **7 画面・7 件** が残存。また `data-confirm`（16 箇所）が `<form>`（4 箇所）と `<button>`（12 箇所）で混在（`<button>` 側だと Enter 送信時に未発火）。 | インライン `<script>` 7 件と `on*=` 15 件を `static/js/` へ外出しし、頻出 `style=` を `style.css` ユーティリティクラスへ集約する。フォーム確認の `data-confirm` は `<form>` 側へ統一する。 |
| **ARCH-M5** | BE | 新規 | `backend/src/test/java/org/parfait/prjmgr/backend/GlobalSearchIntegrationTest.java:247-249` | `seedSixTypes` がマスタ（`Tracker`/`IssueStatus`/`Priority`）を事前投入せず `findAll().get(0)` に依存しているため、全体テスト時は偶然パスするが単独実行（`mvn test -Dtest=GlobalSearchIntegrationTest`）すると **`IndexOutOfBoundsException` で失敗**する（全 `@SpringBootTest` 中この 1 クラスのみテスト順序依存）。 | `Step3ReliabilityAndPerfTest` と同様に `ensureMastersExist()` を追加し、単独実行で 100% 再現可能にする。 |

### 4.2 Low（優先度低）

| ID | 対象 | 状態 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :---: | :--- | :--- | :--- |
| **ARCH-L1** | BE | 部分解消 | `IssueActualDateService.java:22-24` / `RoadmapIssueItem.java:26` / `ActivityService.java:37,250` | `IssueStatusNames` 定数化後も `IssueActualDateService`・`RoadmapIssueItem` に `"新規"`/`"完了"`/`"却下"` の日本語リテラルが残存し、`ActivityService` の Javadoc にも「既存 4 データソース」「全 4 種別」の古い記述が残存。`issue_statuses` 不変コード列は未導入。 | 残存リテラルを `IssueStatusNames` へ統一し、`ActivityService` Javadoc を全 8 イベント種別へ更新する。中期的には `issue_statuses` へ不変システムコード列を導入する。 |
| **ARCH-L2** | BE | 新規 | `WikiService.java:374-417` / `KanbanService.java:313-323` / `TimeReportService.java:86` | `WikiService` に未使用の `buildHierarchyList`/`appendTree`、`KanbanService` に `AuthorizationService#findProjectIdsWithAnyPermission` と重複する `findEditableProjectIds` が残存。また `TimeReportService` のみ `Clock` 非注入で `YearMonth.now(JST_ZONE)` を直接呼出している。 | 未使用メソッドを削除し、`KanbanService` を共通サービスへ委譲、`TimeReportService` へ `Clock` 注入を統一する。 |
| **ARCH-L3** | FE | 新規 | `AdminGroupController.java:86` ほか 11 コントローラ計 24 箇所 | `FrontendExceptionHandler` に `@ModelAttribute("currentUser")` を導入した後も、11 コントローラに冗長な手動 `model.addAttribute("currentUser", ...)` が 24 箇所残存（`HomeController` の 401 `null` 上書き・`ProfileController` の最新同期以外は不要）。 | 不要な手動設定を削除し、`currentUser` 注入の責務を `FrontendExceptionHandler` へ一本化する。 |

---

## 5. 良い点（Step 1〜4 改善後の高く評価できる実装）

### Backend
1. **ドメイン分離鍵導出・定数時間検証・安全な無効化ユーザー処理（`SecretCryptoService`, `JwtTokenProvider`, `JwtAuthenticationFilter`）**: 用途ラベル付き HMAC-SHA256 鍵導出、AES-256-GCM 暗号化（旧 SHA-256 導出データの後方互換復号付き）、`MessageDigest.isEqual` 定数時間比較、削除・改名済みユーザー JWT の安全な 401 委譲まで一貫して堅牢。
2. **閲覧可能プロジェクト解決の DB 側絞り込み一元化（`AuthorizationService` + `ProjectRepository`）**: 5 サービスに重複していた `projectRepository.findAll()` 全件ロードを `AuthorizationService#findAccessibleProjects` / `findAccessibleProjectIds` と専用 JPQL へ集約し、認可一貫性と性能を同時改善。
3. **計画的な N+1 回避と重量カラム除外（`GlobalSearchService`, `IssueRepository`, `WikiPageRepository`, `IssueAttachmentRepository`, `IssueJournalFormatterService`）**: `isDataQuery` ガード付き `root.fetch`、`findAllByIdInWithDetails` バッチ取得、`content`/`BYTEA` を除外するコンストラクタ式 DTO プロジェクション、履歴整形の事前一括ロード＋非公開親チケット題名マスクが高水準。
4. **バイナリ除外＋汎用機密キーマスキングを備えた HTTP ログフィルタ（`HttpLoggingFilter`）**: `shouldNotFilter` により `DEBUG` 無効時・バイナリ送受信時のキャッシュ負荷をゼロに抑えつつ、`password`/`secret`/`token` キーの汎用マスキングを実装。
5. **堅牢な業務整合性・リソース枯渇防御（`IssueActualDateService`, `WikiDiffService`, `RestClientGitHubApiClient`, `TimeEntryService`, `UserService`）**: `Clock` 注入による JST 日付境界テスト、LCS DP セル数上限（400 万）による OOM 回避、GitHub API タイムアウト＆レート制限分類、工数のプロジェクト所属整合検証（存在秘匿 404）、最終有効システム管理者保護・多段循環参照検知まで丁寧に実装。

### Frontend
1. **堅牢な API 実行・401/503 例外基盤（`RestClientExecutor`, `BackendApiClient`, `FrontendExceptionHandler`）**: Java 21 標準 `JdkClientHttpRequestFactory`（接続 5 秒／読取 30 秒・HTTP `PATCH` 対応）に加え、`RestClientExecutor` で 401 を業務例外と分離した `UnauthorizedSessionException` へ、通信断を 503 へ一貫変換。通常画面・Ajax 双方でセッションを確実に `clear`＋`invalidate()` する設計が明確。
2. **多段防御の Markdown サニタイズと共通プレビュー基盤（`MarkdownRenderer`, `markdown-preview.js`）**: `Safelist.none()` ベース許可リスト・外部ドメイン画像遮断・チェックボックス `disabled` 固定をサーバー側へ一元化し、リクエスト連番で非同期レースを防ぐ `markdown-preview.js` をチケット・Wiki・ニュースフォームへ共通適用。
3. **XSS 安全な検索ハイライトと DOM API ベースの安全な JS（`SearchHighlightHelper`, `gantt-chart.js`, `calendar/index.html`, `confirm-action.js`）**: 長い語優先マッチ＋全箇所 `HtmlUtils.htmlEscape` 先行の `<mark>` 付与、フロント JS 全体での `createElement`＋`textContent` 徹底、`confirm-action.js` による `onsubmit` 全廃と二重ダイアログ防止ガードが堅実。
4. **CSV 数式インジェクション対策と厳格 UTF-8 処理（`IssueCsvCodec`, `TimeReportCsvExporter`）**: UTF-8 BOM・`CodingErrorAction.REPORT` 厳格デコード・RFC 4180 パース・数式先頭記号の無害化／往復復元を一貫実装。
5. **原子的二重送信防止と局所性能改善（`IssueController`, `TimeReportController`, `AdminHolidayController`, `WikiController`）**: `WebUtils.getSessionMutex`＋上限 10 件トークンによる一括起票重複防止、一括編集の `POST /api/issues/batch-get` 1 回化、アクティブタブ限定集計、祝日 1 回取得、Wiki エクスポート 1 回化など着実に品質が向上。

---

## 6. 推奨修正ロードマップ（次期改善計画）

1. **Phase A — 残存 High 5 件＋即効副作用の解消（最優先・影響大）**:
   - **SEC-H1**: `BackendApiClient` 残り 7 メソッドのクエリ変数バインド統一（`{test}` 入力 500 クラッシュ根絶）
   - **SEC-H2**: `IssueController` / `TimeEntryController` の `Pageable` ソート列ホワイトリスト検証
   - **BUG-H1**: `WikiService#restoreRevision` の `expectedVersion` 検証＆同一内容復元 409 解消、`Issue.lockVersion` の API/UI 連携
   - **PERF-H1**: `DDL/12` の 11 インデックスを `DDL/01_create_tables.sql`（および `compose.yaml`）へ反映
   - **PERF-H2**: `TimeReportService` / `TimeEntryService` の `TimeEntry` 全件メモリロード集計を SQL `GROUP BY`/`SUM`/`COUNT` へ移行
   - **BUG-M1 / SEC-M6 / ARCH-M5**: `GlobalExceptionHandler` の Spring MVC 標準 4xx 復旧、`compose.yaml` の既定 `INFO` 化＆`webhookPath` ログマスク、`GlobalSearchIntegrationTest` 単独実行修正
2. **Phase B — セキュリティ残存 Medium ＆ バリデーション・整合性仕上げ**:
   - **SEC-M1〜M5 / SEC-M7 / SEC-M8**: CSV 非公開識別子秘匿、親プロジェクト権限検証、関連チケット非公開フィルタ、LIKE エスケープ共通化、Cookie `secure`/タイムアウト、工数元プロジェクト権限、シークレット検証のフェイルクローズ化
   - **BUG-M2 / BUG-M3 / BUG-M6**: 一括起票負工数・桁数チェック＋DB `CHECK` 制約、CSV 同一バッチ相互循環検知、フィルタ分断時の親予定工数過小計上修正
3. **Phase C — 画面 UX 改善・不足 UI 補完・残存 N+1／性能最適化**:
   - **BUG-M4 / BUG-M5 / BUG-M7 / BUG-M8**: フォームエラー時入力保持統一、工数レポートタブ別セッション保存キー分離、工数一覧ページング UI＆編集 UI 追加、マイルストーン（バージョン）編集・完了 UI 追加
   - **PERF-M1〜M6**: `GlobalSearchService` 二重 `COUNT(*)`＆二重 `LEFT JOIN` 解消、`WikiService` 検索時プロジェクション化、`NewsService` fetch 追加、残り 3 リポジトリのバルク DELETE 化、`IssueBulkCsvService` バッチロード、`getMasters` 短期キャッシュ、`GanttService` 祝日期間絞り込み
4. **Phase D — 設計負債の完遂・CSP 本格導入**:
   - **ARCH-M1〜M4 / SEC-M9 / ARCH-L1〜L3**: `IssueFilterParser` の実適用＆`NewsController#listByProject` 修正、`IssueJournalRecorder` 全 4 サービス完全統一、`BackendApiClient` / `IssueController` / `IssueService` / `IssueBulkCsvService` のドメイン分割、インライン `<script>`（7 件）・`on*=`（15 件）・`style=`（420 件）の段階外出し＋`Content-Security-Policy` ヘッダー導入、デッドコード・冗長 `currentUser` 設定の整理
