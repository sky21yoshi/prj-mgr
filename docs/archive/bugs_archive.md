# 統合バグ対応・レビュー指摘対応アーカイブ（.specify/bugs）

- **作成日**: 2026-12-28
- **対象範囲**: `.specify/bugs/` 配下の全 7 件（2026-12-07 〜 2026-12-25）
- **アーカイブ元**: `.specify/bugs/<slug>/`
- **アーカイブ先**: `.specify/bugs/archive/<slug>/`
- **収録情報**: 各バグ対応の `assessment.md`（症状・原因・方針）・`fix.md`（変更ファイル・修正内容）・`test.md`（検証結果・残存リスク）の要点

> [!NOTE]
> 本ドキュメントは `.specify/bugs/` 配下に蓄積された 7 件のバグ修正およびコードレビュー指摘対応（Step 1〜4）を横断参照しやすいよう 1 ファイルに統合要約したアーカイブです。各案件の原文（詳細な再現手順・差分ハイライト・テスト出力抜粋を含む）は `.specify/bugs/archive/<slug>/` に保持されています。

---

## 対応一覧（時系列順）

| No. | 作成日 | Slug | タイトル | 重大度 | 検証結果 | DB変更 | アーカイブ先 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 01 | 2026-12-07 | `markdown-preview-shows-raw` | プレビュー切替時にマークダウン入力欄が非表示にならずプレビューと同時表示される | medium | `partial`（自動テスト全パス・実ブラウザ目視未実施） | なし | `.specify/bugs/archive/markdown-preview-shows-raw/` |
| 02 | 2026-12-15 | `bulk-template-duplicate-issues` | チケットテンプレート一括登録時のチケット二重登録 | high | `verified` | なし | `.specify/bugs/archive/bulk-template-duplicate-issues/` |
| 03 | 2026-12-24 | `reduce-java-warnings` | Java コンパイラ警告およびテスト実行時 JVM/Mockito 警告の削減 | low | `verified` | なし | `.specify/bugs/archive/reduce-java-warnings/` |
| 04 | 2026-12-25 | `review-step1-bugfixes` | レビュー指摘対応 Step1 即効性の高い実機バグ修正（7 件） | high | `verified` | なし | `.specify/bugs/archive/review-step1-bugfixes/` |
| 05 | 2026-12-25 | `review-step2-security` | レビュー指摘対応 Step2 セキュリティ緊急対応（6 項目） | high | `verified` | なし | `.specify/bugs/archive/review-step2-security/` |
| 06 | 2026-12-25 | `review-step3-reliability-perf` | レビュー指摘対応 Step3 堅牢性・データ整合性・性能の底上げ（15 項目） | high | `verified` | あり（`DDL/01`, `DDL/12`） | `.specify/bugs/archive/review-step3-reliability-perf/` |
| 07 | 2026-12-25 | `review-step4-refactoring` | レビュー指摘対応 Step4 中長期リファクタリング（6 項目） | medium | `verified` | なし | `.specify/bugs/archive/review-step4-refactoring/` |

---

## 各案件の詳細サマリー

### 01: プレビュー切替時にマークダウン入力欄が非表示にならずプレビューと同時表示される（`markdown-preview-shows-raw`）

- **基本情報**: 作成日 `2026-12-07` / 重大度 `medium` / 判定 `valid` / 検証結果 `partial`
- **症状・根本原因（assessment.md）**:
  - チケット作成・編集画面の説明欄および詳細画面のコメント投稿欄で「プレビュー」タブへ切り替えた際、`<textarea>` が非表示にならずプレビュー領域と同時表示される。
  - `frontend/src/main/resources/static/css/style.css` の `.md-editor textarea.form-control { display: block; }` がブラウザ既定の `[hidden] { display: none; }` を上書きしていたため、`markdown-preview.js` の `input.hidden = true` が効いていなかった。
- **修正内容（fix.md）**:
  - `frontend/src/main/resources/static/css/style.css` に `.md-editor [hidden] { display: none !important; }` を追加（`disabled` にしないためフォーム送信時の原文保持も維持）。
  - `IssueMarkdownViewTest#styleCssHidesHiddenMarkdownEditorElements` 回帰テストを追加。
- **検証結果・残存リスク（test.md）**:
  - Frontend 全 35 テスト・Checkstyle（0 違反）・Spotless すべてパス。
  - 実ブラウザでの目視確認（強制再読み込み含む）およびコメント欄 `required` 要素の未入力プレビュー時送信挙動は未実施のため `partial`。
- **アーカイブ先**: `.specify/bugs/archive/markdown-preview-shows-raw/`

---

### 02: チケットテンプレート一括登録時のチケット二重登録（`bulk-template-duplicate-issues`）

- **基本情報**: 作成日 `2026-12-15` / 重大度 `high` / 判定 `valid` / 検証結果 `verified`
- **症状・根本原因（assessment.md）**:
  - チケットテンプレート一括起票画面（`/issues/bulk-new`）でボタン連打・ダブルクリック・ブラウザバック再送等により 0ms 差の並列 POST が発生し、テンプレート明細分が丸ごと二重登録される（実運用ログでも 8 件重複を確認）。
  - フォーム側の送信中ボタン無効化ガードと、フロントエンドサーバー側のワンタイム送信トークン（Synchronizer Token）がともに欠落していた。
- **修正内容（fix.md）**:
  - `IssueController`：`GET /issues/bulk-new` で上限 10 件の `LinkedHashSet` にワンタイムトークンを発行・保持し、`POST /issues/bulk-new` で `WebUtils.getSessionMutex(session)` 排他ロック下に原子的に消費。消費失敗時はバックエンドを呼ばずエラーメッセージ付きでリダイレクト。
  - `templates/issues/bulk-form.html`：hidden input `submissionToken`、`submit` イベントでの二重送信抑止・ボタン無効化（「登録中...」表示）、bfcache 復元時（`pageshow`）のリロードを追加。
  - `IssueTemplateUxControllerTest` に二重送信・トークン欠損／不正・複数タブ併用テストを追加し、`FrontendControllersTest`・`IssueUnifiedAssigneeControllerTest` をトークン対応へ追従。
- **検証結果・残存リスク（test.md）**:
  - 再現相当テスト（同一トークン 2 回目送信遮断・無効／欠損トークン拒否・複数タブ併用）および Frontend 全 61 テスト・Checkstyle・Spotless 全パス。
  - バックエンド REST API（`POST /api/issue-templates/{id}/bulk-create`）直叩き時の冪等性は対象外。
- **アーカイブ先**: `.specify/bugs/archive/bulk-template-duplicate-issues/`

---

### 03: Java コンパイラ警告およびテスト実行時 JVM/Mockito 警告の削減（`reduce-java-warnings`）

- **基本情報**: 作成日 `2026-12-24` / 重大度 `low` / 判定 `valid` / 検証結果 `verified`
- **症状・根本原因（assessment.md）**:
  - `backend` / `frontend` の `mvn test` 実行時に、Java 21 の動的エージェントロード制限・CDS に起因する Mockito 自己アタッチ警告・JVM 動的エージェント警告・OpenJDK CDS 警告が毎回出力されていた。
  - 両モジュールの `pom.xml` に `maven-compiler-plugin` の `-Xlint` 設定が未定義だった。
- **修正内容（fix.md）**:
  - `backend/pom.xml` および `frontend/pom.xml` に以下を追加：
    - `maven-compiler-plugin`：`<showWarnings>true</showWarnings>`, `<showDeprecation>true</showDeprecation>`, `-Xlint:all`, `-Xlint:-processing`, `-Xlint:-serial`, `-Xlint:-this-escape`, `-Werror`（既存ソース警告 0 件を確認し `-Werror` まで有効化）。
    - `maven-dependency-plugin`（`properties` ゴール）＋ `maven-surefire-plugin`：`<argLine>@{argLine} -javaagent:${net.bytebuddy:byte-buddy-agent:jar} -Xshare:off</argLine>`（JaCoCo の `@{argLine}` を維持）。
- **検証結果・残存リスク（test.md）**:
  - Backend 104 件・Frontend 109 件のクリーンテスト、JaCoCo、Checkstyle、Spotless 全パス。対象警告ヒット 0 件。
  - `-Xlint:-serial` / `-Xlint:-this-escape` は Spring/JPA ノイズ回避のため除外。
- **アーカイブ先**: `.specify/bugs/archive/reduce-java-warnings/`

---

### 04: レビュー指摘対応 Step1 即効性の高い実機バグ修正（`review-step1-bugfixes`）

- **基本情報**: 作成日 `2026-12-25` / 重大度 `high` / 判定 `valid` / 検証結果 `verified` / 出典 `docs/98_review_result.md`
- **対象 7 件と修正内容（assessment.md / fix.md）**:
  - **BUG-H1 / BUG-M2**: `BackendApiClient` の `SimpleClientHttpRequestFactory` を Java 21 標準 `JdkClientHttpRequestFactory`（接続 5 秒・読取 30 秒）へ移行して HTTP `PATCH`（カンバン移動）に対応。`execute()` / `executeVoid()` で `ResourceAccessException` を `BackendApiException(503)` へ変換し、`FrontendExceptionHandler` にも防御的ハンドラを追加。
  - **BUG-H2**: `FrontendExceptionHandler` に `@ModelAttribute("currentUser")`（`request.getSession(false)` 経由で未ログイン時の不要なセッション生成を防止）を追加し、未設定だった 6 コントローラ・全 12 画面のログインヘッダーを復旧。
  - **BUG-H3**: `templates/news/form.html` の独自インライン `switchMdTab()`（JSON キー名 `markdown` 不一致）を廃止し、共通 `data-markdown-editor` と `/js/markdown-preview.js` へ置換。
  - **BUG-H4**: `templates/time-entries/report.html` の `includeClosed`（`hidden`＋`checkbox` の重複クエリで常に `false` になる問題）を `<select id="b-include-closed" name="includeClosed">` へ統一。
  - **BUG-M3**: `templates/issues/detail.html` の各履歴／コメントコンテナへ `th:id="'journal-' + ${j.id}"` を付与し、横断検索アンカー `#journal-{id}` と一致させた。
  - **BUG-H5**: `JwtAuthenticationFilter` の `loadUserByUsername()` を `try-catch (UsernameNotFoundException)` で保護し、削除・改名済みユーザー JWT で 500 にせず未認証として委譲（保護 API は 401、`/api/health` は 200）。
  - ドキュメント同期：`docs/screens/README.md`, `docs/screens/SCR-27_time_report.md` を更新。
- **検証結果・残存リスク（test.md）**:
  - 静的残存チェック（旧実装パターン 0 件）、新規 `BackendApiClientTest`・各コントローラテスト・`SecurityTest`、Backend 全 109 テスト・Frontend 全 120 テスト・Spotless・Checkstyle・SpotBugs 全パス。
  - 実ブラウザでの目視スモークおよび `SCR-27` スクリーンショット差し替えは次回アプリ起動時に確認推奨。
- **アーカイブ先**: `.specify/bugs/archive/review-step1-bugfixes/`

---

### 05: レビュー指摘対応 Step2 セキュリティ緊急対応（`review-step2-security`）

- **基本情報**: 作成日 `2026-12-25` / 重大度 `high` / 判定 `valid` / 検証結果 `verified` / 出典 `docs/98_review_result.md`
- **対象 6 項目と修正内容（assessment.md / fix.md）**:
  - **SEC-H1 + PERF-H5（バイナリログ除外）**: Backend／Frontend 両 `application.yml` の既定ログレベルを `INFO` 化。`HttpLoggingFilter`・`RestClientLoggingInterceptor` にバイナリパス（`/download`, `/export`）および非テキスト `Content-Type` の省略と、汎用機密 JSON キー（`password` / `secret` / `token` 系）の `"***"` マスキングを実装。
  - **SEC-H2**: `TimeEntryService#applyFields` で `issueId` の所属プロジェクト一致を必須検証（不一致時は存在秘匿のため 404）。`updateTimeEntry` で本人更新時の変更先 `TIME_LOG` 権限・他者更新時の移動先 `PROJECT_MANAGE` 権限を必須検証。
  - **SEC-H3**: `AuthController#login` / `register` で `request.changeSessionId()` によるセッション ID ローテーション、`logout` および `FrontendExceptionHandler` の 401／未認証ハンドリングで `session.invalidate()` を実装。
  - **SEC-H4**: `BackendApiClient` 全 9 箇所の `UriComponentsBuilder#toUriString()` を `.uri(uriBuilder -> ... .build())` へ統一し、自由入力 `keyword`（`searchIssues` / `getGantt`）はテンプレート変数バインド（`"{keyword}"` + `Map.of("keyword", keyword)`）で `{}`・`&` を完全保護。
  - **SEC-H5**: `ProjectRepositoryResponse.from(entity, includeManagementDetails)` を追加し、`PROJECT_MANAGE` 権限を持たないユーザー向けに `webhookPath` と `lastWebhookMessage` を `null` マスク。フロントエンド側にも `null` ガードを追加。
  - **SEC-H6**: `JwtTokenProvider`・`SecretCryptoService` に `prod` プロファイルまたは `app.security.strict-secrets=true` 時の起動時 fail-fast（未設定・既定開発値・32 バイト未満・JWT／暗号化鍵の同一値拒否）を実装。暗号化鍵は用途ラベル付き HMAC-SHA256 導出へ移行（復号時は旧 SHA-256 鍵フォールバックで後方互換性維持）。
  - ドキュメント同期：`docs/screens/README.md` を更新。
- **検証結果・残存リスク（test.md）**:
  - 静的残存チェック（`toUriString=0`, `debugDefault=0`）、新規 `HttpLoggingFilterTest`・`SecurityTest`・`GitHubRepoIntegrationTest`・`SecretCryptoAndCommitParserTest`・`FrontendSecurityTest`・`BackendApiClientTest`、Backend 全 113 テスト・Frontend 全 123 テスト・Spotless・Checkstyle・SpotBugs 全パス。
  - `docs/10_setup_manual.md` への本番シークレット要件追記および実コンテナ `prod` 起動確認はフォローアップ対象。
- **アーカイブ先**: `.specify/bugs/archive/review-step2-security/`

---

### 06: レビュー指摘対応 Step3 堅牢性・データ整合性・性能の底上げ（`review-step3-reliability-perf`）

- **基本情報**: 作成日 `2026-12-25` / 重大度 `high` / 判定 `valid` / 検証結果 `verified` / 出典 `docs/98_review_result.md`
- **対象 15 項目と修正内容（assessment.md / fix.md）**:
  - **堅牢性・データ整合性（7 項目）**:
    - `BUG-H6`: `WikiPage.version` に `@Version` 付与（手動加算廃止＋`saveAndFlush` 化）、`Issue` に `@jakarta.persistence.Version` 付き `lockVersion`（DB 列 `version`）追加（`DDL/01`, `DDL/12`）。
    - `BUG-H7`: `GlobalExceptionHandler` に 400 系（`HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `PropertyReferenceException`）、409 系（`ObjectOptimisticLockingFailureException`, `DataIntegrityViolationException`）、500 汎用ハンドラを追加し、ファイルサイズ上限メッセージを統一。
    - `BUG-M1`: `BackendApiClient` で認証済み API の 401 を `UnauthorizedSessionException`（`BackendApiException` 非継承）へ分離し、16 コントローラでの誤捕捉を防止（`login()` のみ 401 業務エラー維持、`HomeController`・Ajax 401 も整合）。
    - `BUG-M6`: `IssueService`・`IssueBulkCsvService`・`ProjectService` に 2 段以上の親子循環参照検知を導入。
    - `BUG-M7`: `UserRepository#countByAdminTrueAndActiveTrue()` を追加し、最後の有効システム管理者の自己降格を 400 で拒否。
    - `BUG-M8`: `RoadmapService` で子持ち親チケットの `estimatedHours` を合算から除外し二重計上を解消。
    - `BUG-M9`: `IssueRequest.estimatedHours` / `TimeEntryRequest.hours` の `@DecimalMin`・`@Digits(6,2)`、テンプレート展開後 255 文字超過チェック、`HolidayService` 年範囲（`1900〜2100`）チェックを追加。
  - **パフォーマンス（8 項目）**:
    - `PERF-H1`: Backend に一括取得 API `POST /api/issues/batch-get`（上限 500・権限フィルタ済み）を追加し、Frontend 一括編集画面の最大 500 回直列ループを 1 回化。
    - `PERF-H2`: `TimeReportService#getBudgetReport` の `issueRepository.findAll()` を `JOIN FETCH` 付きプロジェクト絞り込みクエリへ置換。
    - `PERF-H3`: `GlobalSearchService` 全 6 種別の `Specification` に `isDataQuery` ガード付き `root.fetch(...)` を適用し N+1 解消。
    - `PERF-H4`: `NewsService` で `AuthorizationService#findProjectIdsWithAnyPermission` による 1 クエリ O(1) 権限判定化、`WikiPageRepository` に本文除外の軽量一覧 DTO プロジェクション追加。
    - `PERF-H5`: `IssueAttachment`, `WikiPageRevision`, `NewsComment`, `IssueJournal` の派生削除 `deleteBy*` を `@Modifying(flushAutomatically = true) @Query("DELETE FROM ...")` の単一バルク DELETE 化。
    - `PERF-M1`: `TimeReportController` のアクティブタブ限定 API 呼び出し、`AdminHolidayController` の祝日一覧 1 回取得化、`WikiController#export` の `Content-Disposition` 中継による 1 回化。
    - `PERF-M2`: `DDL/12_add_issue_version_and_indexes.sql` へ 11 本の冪等インデックス（`CREATE INDEX IF NOT EXISTS`）を追加。
    - `PERF-M3`: `hibernate.default_batch_fetch_size: 50` を設定し、`IssueController` / `TimeEntryController` の `Pageable` サイズ上限を 500 へ制限。
- **検証結果・残存リスク（test.md）**:
  - 静的検証（`indexes=11, batchFetch=1, oldFindAll=0`）、新規 `Step3ReliabilityAndPerfTest`・各コントローラテスト、Backend 全 116 テスト・Frontend 全 124 テスト・Spotless・Checkstyle・SpotBugs 全パス。
  - 既存 PostgreSQL 環境への `DDL/12_add_issue_version_and_indexes.sql` 適用および `docs/02_table_design.md`・`docs/03_interface.md` 同期はフォローアップ対象。
- **アーカイブ先**: `.specify/bugs/archive/review-step3-reliability-perf/`

---

### 07: レビュー指摘対応 Step4 中長期リファクタリング（`review-step4-refactoring`）

- **基本情報**: 作成日 `2026-12-25` / 重大度 `medium` / 判定 `valid` / 検証結果 `verified` / 出典 `docs/98_review_result.md`
- **対象 6 項目と修正内容（assessment.md / fix.md）**:
  - **ARCH-M1**: `BackendApiClient` から HTTP 実行・401/503 変換・エラー解析基盤を `RestClientExecutor` へ抽出（公開ファサード互換維持）。`IssueController` から添付ファイル関連 4 エンドポイントを `IssueAttachmentController` へ分離。
  - **ARCH-M2**: `IssueJournalRecorder` を新設し、変更履歴差分記録・日付／小数フォーマット・空文字正規化を共通化。`IssueBulkCsvService` の重複権限判定を `AuthorizationService#hasProjectPermission` へ統一。
  - **ARCH-M3**: `ProjectRepository` に DB フィルタ付きクエリを追加し、`AuthorizationService#findAccessibleProjects` / `findAccessibleProjectIds` へ閲覧可能プロジェクト解決を一元化。5 サービス（`Project`, `Activity`, `GlobalSearch`, `TimeReport`, `Calendar`）から `projectRepository.findAll()` を撤去。
  - **ARCH-M4**: `IssueFilterParser` を新設して担当者フィルタ・正の `Long` 解析を共通化。`NewsController` / `GlobalSearchController` で API 成功後にのみ `SearchFilterSessionStore` へ保存するよう修正。
  - **ARCH-M5**: `static/js/confirm-action.js` を新設して `layout.html` から `defer` 読み込みし、全 11 テンプレート・16 箇所のインライン `onclick`/`onsubmit="return confirm(...)"` を `data-confirm` 属性へ置換。
  - **ARCH-L1**: `IssueStatusNames` 定数クラスを新設しステータス名リテラルを集約。`ActivityService` / `ActivityController` の古い Javadoc（「4 データソース」等）を最新仕様へ更新。
- **検証結果・残存リスク（test.md）**:
  - 初回検証で検出した `GlobalSearchService#resolveAccessibleProjectIds` の旧実装残存を是正のうえ再検証し、静的チェック（`inlineConfirm=0`, `dataConfirm=16`, `layoutJs=1`, `findAllIn5Services=0`, `oldJavadoc=0`）、新規 `IssueJournalRecorderTest`・`IssueFilterParserTest`、Backend 全 118 テスト・Frontend 全 125 テスト・Spotless・Checkstyle・SpotBugs 全パス。
  - `BackendApiClient` のドメイン別分割および画面固有 `<style>`/`<script>` 外出し＋CSP ヘッダー有効化は後続フェーズ対象。
- **アーカイブ先**: `.specify/bugs/archive/review-step4-refactoring/`
