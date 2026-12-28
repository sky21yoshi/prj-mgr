# Bug Fix: レビュー指摘残存 High＋設定乖離・副作用の即時解消（6 項目）

- **Slug**: review-phase-a-quickfixes
- **Fixed**: 2026-12-28
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

`.specify/bugs/review-phase-a-quickfixes/assessment.md` の推奨修正方針に基づき、Phase A の 6 項目（`SEC-H1`, `SEC-H2`, `PERF-H1`, `SEC-M6`, `BUG-M1`, `ARCH-M5`）をすべて修正し、再発防止用の単体・統合テストおよび静的検証を完了しました。

## Changes

| File | Change | Notes |
| :--- | :--- | :--- |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` | modified | 共通ヘルパー `addEncodedQueryParam` を新設し、残り 7 メソッド（`getActivities`, `getCalendar`, `getKanban`, `listWikiPages`, `getTimeReportSummary`, `listNews`, `globalSearch`）および既存 2 メソッド（`searchIssues`, `getGantt`）の文字列クエリパラメータをテンプレート変数バインド（`builder.build(uriVars)`）へ統一（`SEC-H1`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/controller/PageableUtils.java` | added | ページ番号・サイズ上限（500）適用および許可ソートプロパティのホワイトリスト検証を行うパッケージプライベート共通ユーティリティを新設（`SEC-H2`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/controller/IssueController.java` | modified | `ALLOWED_SORT_PROPERTIES`（20 項目）を定義し、`PageableUtils.clampAndValidateSort` へ置換。旧 `clampPageable` および未使用 `PageRequest` import を削除（`SEC-H2`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/controller/TimeEntryController.java` | modified | `ALLOWED_SORT_PROPERTIES`（8 項目）を定義し、`PageableUtils.clampAndValidateSort` へ置換。未使用 `PageRequest` import を削除（`SEC-H2`）。 |
| `DDL/01_create_tables.sql` | modified | `DDL/12_add_issue_version_and_indexes.sql` で追加した 11 本の性能インデックス定義を各テーブル直下へ統合反映（`PERF-H1`）。 |
| `compose.yaml` | modified | `backend` / `frontend` 両サービスの既定ログレベルを `APP_LOG_LEVEL: ${APP_LOG_LEVEL:-INFO}` へ変更（`SEC-M6`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java` | modified | 機密 JSON キー正規表現に `webhookPath` を追加し、テキスト内の `/webhooks/github/[A-Za-z0-9_-]+` も `/webhooks/github/***` へ置換（`SEC-M6`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java` | modified | `HttpLoggingFilter` と同様に `webhookPath` および `/webhooks/github/[A-Za-z0-9_-]+` のマスクを追加（`SEC-M6`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/exception/GlobalExceptionHandler.java` | modified | Spring MVC 標準 4xx 例外 6 種（`HttpRequestMethodNotSupportedException` 405, `HttpMediaTypeNotSupportedException` 415, `HttpMediaTypeNotAcceptableException` 406, `NoResourceFoundException` 404, `MissingServletRequestPartException` 400, `ServletRequestBindingException` 400）のハンドラを追加（`BUG-M1`）。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/GlobalSearchIntegrationTest.java` | modified | `seedSixTypes` 冒頭で呼び出す `ensureMastersExist()` を追加し、単独実行での `IndexOutOfBoundsException` を解消（`ARCH-M5`）。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java` | added test | 7 メソッドへの `{test}&size=9999` 安全エンコード検証 `remainingSevenMethodsEncodeTemplateBracesAndAmpersandSafely` および `webhookPath` / Webhook パス文字列マスク検証を追加（`SEC-H1`, `SEC-M6`）。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/config/HttpLoggingFilterTest.java` | modified | `"webhookPath"` およびテキスト内 `/webhooks/github/...` のマスク検証を追加（`SEC-M6`）。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/PhaseAQuickfixesTest.java` | added test | `SEC-H2`（機密列ソート 400 拒否・許可列 200）および `BUG-M1`（405 / 415 / 404 統一 `ErrorResponse`）の統合テストを追加。 |

## Diff Highlights (optional)

`BackendApiClient` の共通クエリ変数バインドヘルパー：

```java
/** 自由入力を含むクエリパラメータをテンプレート変数として安全にバインドします。 */
private static void addEncodedQueryParam(
    UriBuilder builder, Map<String, Object> uriVars, String name, String value) {
  String varKey = "qp" + uriVars.size();
  builder.queryParam(name, "{" + varKey + "}");
  uriVars.put(varKey, value);
}
```

`PageableUtils` による上限適用＋許可ソート列検証：

```java
static Pageable clampAndValidateSort(
    Pageable pageable, int defaultSize, int maxSize, Set<String> allowedSortProperties) {
  if (pageable == null || pageable.isUnpaged()) {
    return PageRequest.of(0, defaultSize);
  }
  for (Sort.Order order : pageable.getSort()) {
    if (!allowedSortProperties.contains(order.getProperty())) {
      throw new IllegalArgumentException("ソート指定が不正です: " + order.getProperty());
    }
  }
  int safePage = Math.max(0, pageable.getPageNumber());
  int safeSize = Math.min(Math.max(1, pageable.getPageSize()), maxSize);
  return PageRequest.of(safePage, safeSize, pageable.getSort());
}
```

`HttpLoggingFilter` / `RestClientLoggingInterceptor` の Webhook パス二重マスク：

```java
private static final Pattern SENSITIVE_JSON_FIELD_PATTERN =
    Pattern.compile(
        "(?i)(\"(?:[^\"]*(?:password|secret|token|webhookPath)[^\"]*)\"\\s*:\\s*\")(?:\\\\.|[^\"\\\\])*(\")");
private static final Pattern WEBHOOK_PATH_PATTERN =
    Pattern.compile("/webhooks/github/[A-Za-z0-9_-]+");
```

## Tests Added or Updated

- `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java::remainingSevenMethodsEncodeTemplateBracesAndAmpersandSafely` — 7 メソッドすべてで `{test}&size=9999` がテンプレート展開クラッシュせず `%7Btest%7D%26size%3D9999` として送信され `&size=9999` 注入が起きないことを検証。
- `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java::loggingInterceptorMasksSensitiveJsonFieldsAndOmitsBinary` — `"webhookPath"` キーおよびテキスト内 `/webhooks/github/...` のマスクを検証。
- `backend/src/test/java/org/parfait/prjmgr/backend/config/HttpLoggingFilterTest.java::masksSensitiveJsonFieldsWhileKeepingNonSensitiveFields` — `"webhookPath"` キーおよびテキスト内 `/webhooks/github/...` のマスクを検証。
- `backend/src/test/java/org/parfait/prjmgr/backend/PhaseAQuickfixesTest.java::rejectsDisallowedSortPropertiesAndAllowsWhitelistedProperties` — `author.passwordHash` / `user.passwordHash` の 400 拒否および `createdAt` / `spentOn` の 200 許可を検証。
- `backend/src/test/java/org/parfait/prjmgr/backend/PhaseAQuickfixesTest.java::mapsStandardSpringMvc4xxExceptionsToUnifiedErrorResponse` — 405 / 415 / 404 が統一 `ErrorResponse` で返ることを検証。
- `backend/src/test/java/org/parfait/prjmgr/backend/GlobalSearchIntegrationTest.java` — `ensureMastersExist()` により単独実行で 2/2 合格することを検証。

## Local Verification

- Static checks（PowerShell）:
  - `DDL/01_create_tables.sql` 内の 11 インデックス確認 → `MissingIndexes=0`
  - `compose.yaml` のログレベル確認 → `ComposeDebug=0, ComposeInfo=2`
- Backend 単独テスト（`ARCH-M5`）:
  - `Set-Location backend; mvn test -Dtest=GlobalSearchIntegrationTest` → **BUILD SUCCESS**（`Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`）
- Backend 全体検証:
  - `Set-Location backend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 256 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 120, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 5`（既存 Step 2 の `CT_CONSTRUCTOR_THROW` のみ、新規警告 0 件）
- Frontend 全体検証:
  - 初回実行時、`BackendApiClientTest#remainingSevenMethodsEncodeTemplateBracesAndAmpersandSafely` の `globalSearch` 引数順序誤り（`boolean, null` → `null, false`）を修正。
  - `Set-Location frontend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 77 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 126, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 2`（既存 `HomeController` / `SearchFilterSessionStore` のみ、新規警告 0 件）

## Deviations from Assessment

なし（アセスメントの推奨修正方針どおりに適用。`BackendApiClient` では対象 7 メソッドに加えて既存の `searchIssues` / `getGantt` も共通ヘルパー `addEncodedQueryParam` へ統一した）。

## Follow-ups

- `/speckit-bug-test slug=review-phase-a-quickfixes` を実行して最終検証レポート（`test.md`）を作成する。
- 次フェーズとして `docs/98_review_result.md` の Phase B / Phase C（マイルストーン編集・完了 UI、工数一覧ページング＆編集 UI、Wiki/Issue 楽観ロック連携など）の検討を推奨。
