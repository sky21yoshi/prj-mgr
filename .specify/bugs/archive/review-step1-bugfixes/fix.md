# Bug Fix: レビュー指摘対応 Step1 即効性の高い実機バグ修正（7 件）

- **Slug**: review-step1-bugfixes
- **Fixed**: 2026-12-25
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

`.specify/bugs/review-step1-bugfixes/assessment.md` の推奨修正方針に基づき、Step 1 の実機バグ 7 件（`BUG-H1`, `BUG-M2`, `BUG-H2`, `BUG-H3`, `BUG-H4`, `BUG-M3`, `BUG-H5`）をすべて修正し、再発防止用の単体・結合・MockMvc テストおよび関連画面設計書を更新しました。

## Changes

| File | Change | Notes |
| :--- | :--- | :--- |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` | modified | `SimpleClientHttpRequestFactory` を `JdkClientHttpRequestFactory`（接続 5 秒・読取 30 秒）へ移行し HTTP `PATCH` に対応（`BUG-H1`）。`execute()` / `executeVoid()` で `ResourceAccessException` を `BackendApiException(503)` へ変換（`BUG-M2`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java` | modified | `@ModelAttribute("currentUser")`（`request.getSession(false)` 経由）を追加し全画面へ自動注入（`BUG-H2`）。防御的な `@ExceptionHandler(ResourceAccessException.class)` を追加（`BUG-M2`）。 |
| `frontend/src/main/resources/templates/news/form.html` | modified | 独自インライン `switchMdTab()` を削除し、`wiki/form.html` と共通の `data-markdown-editor` および `/js/markdown-preview.js` へ置換（`BUG-H3`）。 |
| `frontend/src/main/resources/templates/time-entries/report.html` | modified | `includeClosed` の `hidden` + `checkbox` を `kanban/index.html` と統一した `<select id="b-include-closed" name="includeClosed">`（含む／含まない）へ置換（`BUG-H4`）。 |
| `frontend/src/main/resources/templates/issues/detail.html` | modified | 各履歴／コメントのコンテナ `<div>` へ `th:id="'journal-' + ${j.id}"` を付与し横断検索のアンカーと一致させた（`BUG-M3`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtAuthenticationFilter.java` | modified | `loadUserByUsername()` を `try-catch (UsernameNotFoundException)` で囲み、削除／改名済みユーザー JWT で 500 にせず未認証として後続フィルタへ委譲（`BUG-H5`）。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java` | added test | `HttpServer` を用いた HTTP `PATCH` 送信および未待ち受けポートへの `ResourceAccessException` → 503 変換（`execute` / `executeVoid`）テストを追加。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/NewsControllerTest.java` | modified | `currentUser` ヘッダー表示、`data-markdown-editor`・`/js/markdown-preview.js` 読み込み、旧 `switchMdTab` 不在を検証。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/TimeReportControllerTest.java` | modified | `currentUser` ヘッダー表示、`includeClosed` の `<select>` 描画・旧 `hidden` 不在、`true` / `false` の API 伝播を検証。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/GlobalSearchControllerTest.java` | modified | `currentUser` ヘッダー表示（`山田 太郎 (@taro)` / `ログアウト`）を検証。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/ActivityControllerTest.java` | modified | `currentUser` ヘッダー表示（`山田 太郎 (@taro)` / `ログアウト`）を検証。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/RoadmapControllerTest.java` | modified | `currentUser` ヘッダー表示（`山田 太郎 (@taro)` / `ログアウト`）を検証。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/WikiControllerTest.java` | modified | `currentUser` ヘッダー表示（`Alice (@alice)` / `ログアウト`）を検証。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueJournalDetailViewTest.java` | modified | `id="journal-101"` / `id="journal-102"` の描画を検証。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java` | modified | 削除済みユーザーの署名有効 JWT で保護 API が 401、`/api/health` が 200 を返すことを検証。 |
| `docs/screens/README.md` | modified | 共通仕様表に `FrontendExceptionHandler#currentUser` および通信断・タイムアウト時のハンドリングを追記。 |
| `docs/screens/SCR-27_time_report.md` | modified | 予実比較タブの絞り込み記述を「クローズ済み（含む／含まない）」へ更新。 |

## Diff Highlights (optional)

`BackendApiClient` での `JdkClientHttpRequestFactory` 移行とタイムアウト設定：

```java
HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
requestFactory.setReadTimeout(Duration.ofSeconds(30));
this.restClient =
    RestClient.builder()
        .baseUrl(backendBaseUrl)
        .requestFactory(new BufferingClientHttpRequestFactory(requestFactory))
        .requestInterceptor(new RestClientLoggingInterceptor())
        .build();
```

`FrontendExceptionHandler` での不要なセッション生成を防ぐ `currentUser` 自動注入：

```java
@ModelAttribute("currentUser")
public UserDto currentUser(HttpServletRequest request) {
  HttpSession session = request != null ? request.getSession(false) : null;
  return session != null ? sessionAuthHelper.getCurrentUser(session) : null;
}
```

`JwtAuthenticationFilter` での `UsernameNotFoundException` 捕捉：

```java
try {
  UserDetails userDetails = userDetailsService.loadUserByUsername(username);
  if (userDetails.isEnabled()) {
    ...
  }
} catch (UsernameNotFoundException ignored) {
  // トークン発行後に削除・改名されたユーザーの場合は認証情報を設定せず後続の認可フィルタへ委譲する
}
```

## Tests Added or Updated

- `BackendApiClientTest::moveKanbanIssueStatusSendsPatchRequestSuccessfully` — `JdkClientHttpRequestFactory` 経由で HTTP `PATCH` と `Bearer` ヘッダを送信し、レスポンスを正常にデシリアライズできることを検証。
- `BackendApiClientTest::wrapsResourceAccessExceptionAs503BackendApiException` — 接続拒否時に `execute()`（`listProjects`）および `executeVoid()`（`deleteNews`）の双方がステータス 503 の `BackendApiException` へ変換されることを検証。
- `NewsControllerTest::listAllPersistsAndRestoresSearchFiltersAndHidesCreateButtonForViewer` — ログイン済みヘッダー表示を検証。
- `NewsControllerTest::createUpdateDeleteAndCommentActionsRedirectProperly` — `news/form.html` が共通 `data-markdown-editor` と `/js/markdown-preview.js` を利用し旧 `switchMdTab` を持たないことを検証。
- `TimeReportControllerTest::rendersSummaryAndBudgetTabsPersistsFiltersAndExportsCsv` — ログイン済みヘッダー表示、`includeClosed` の `<select>` 描画、旧 `hidden` 不在、`false` / `true` がそれぞれバックエンド API 呼び出しに正しく伝播することを検証。
- `GlobalSearchControllerTest` / `ActivityControllerTest` / `RoadmapControllerTest` / `WikiControllerTest` — 各画面で `currentUser` ヘッダー（表示名＋`(@username)`・`ログアウト`）が表示されることを検証。
- `IssueJournalDetailViewTest::rendersJapaneseDisplayDetailsAndFallsBackWhenDisplayDetailsEmpty` — 各履歴／コメント要素に `id="journal-101"` / `id="journal-102"` が付与されることを検証。
- `SecurityTest::deletedUserTokenReturnsUnauthorizedAndDoesNotBreakPublicEndpoints` — 削除済みユーザーの有効 JWT で `/api/auth/me`・`/api/projects` が 401、`/api/health` が 200 を返すことを検証。

## Local Verification

- Commands run:
  - `Set-Location backend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 249 files clean（変更なし）
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 109, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 1`（既存の Medium `SecretCryptoService.java:46` `CT_CONSTRUCTOR_THROW` のみ、新規警告なし）
  - `Set-Location frontend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → 初回実行時 `TimeReportControllerTest` 1 件失敗（先行の `tab=summary` リクエストも `getTimeBudgetReport("jwt", null, null, false, true)` を呼んでいたため `verify` 回数が 2 回となった）→ `clearInvocations(apiClient)` を挿入して再実行し **BUILD SUCCESS**
    - Spotless: 73 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 120, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 2`（既存の Medium `HomeController.java:49-50` `RCN_REDUNDANT_NULLCHECK_OF_NONNULL_VALUE` および `SearchFilterSessionStore.java:217-225` `NP_BOOLEAN_RETURN_NULL` のみ、新規警告なし）
- Manual checks: 未実施（`/speckit-bug-test slug=review-step1-bugfixes` で検証予定）

## Deviations from Assessment

- **未ログイン時セッション生成の防止（`BUG-H2`）**: `assessment.md` の Risks & Considerations での推奨に従い、`FrontendExceptionHandler#currentUser` の引数は `HttpSession` ではなく `HttpServletRequest` とし、`request.getSession(false)` を経由して既存セッションのみ参照する実装とした。
- **ドキュメント同期の追加**: `AGENTS.md` のドキュメント同期ルールに従い、`docs/screens/README.md` および `docs/screens/SCR-27_time_report.md` を最小限更新した。
- **コードフォーマット自動適用**: `spotless:apply` により `BackendApiClient.java`・`BackendApiClientTest.java`・`TimeReportControllerTest.java` が Google Java Style へ整形された。

## Follow-ups

- `/speckit-bug-test slug=review-step1-bugfixes` を実行し、全 7 件の実機／テスト観点での検証結果を記録する。
- `time-entries/report.html` の `includeClosed` がチェックボックスからセレクトボックスへ変更されたため、アプリ起動環境が利用可能なタイミングで `docs/screens/images/SCR-27_*.png` 等のスクリーンショット差し替えを検討する。
- `BackendApiClientTest` の実行に約 63 秒要しているため、今後テスト高速化が必要であれば `JdkClientHttpRequestFactory` や接続拒否テストのモック化／タイムアウト短縮を検討する（ただし今回は本番コードの挙動・5 秒／30 秒設定の維持を優先）。
