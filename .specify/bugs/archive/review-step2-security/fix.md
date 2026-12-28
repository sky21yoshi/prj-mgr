# Bug Fix: レビュー指摘対応 Step2 セキュリティ緊急対応（6 項目）

- **Slug**: review-step2-security
- **Fixed**: 2026-12-25
- **Assessment**: ./assessment.md
- **Status**: applied

## Summary

`.specify/bugs/review-step2-security/assessment.md` の推奨修正方針に基づき、Step 2 のセキュリティ緊急対応 6 項目（`SEC-H1`＋`PERF-H5` バイナリログ除外、`SEC-H2`、`SEC-H3`、`SEC-H4`、`SEC-H5`、`SEC-H6`）をすべて修正し、再発防止テストおよび関連画面設計書を更新しました。

## Changes

| File | Change | Notes |
| :--- | :--- | :--- |
| `backend/src/main/resources/application.yml` | modified | 既定ログレベルを `INFO` へ変更（`SEC-H1`）、`app.security.strict-secrets` を追加（`SEC-H6`）。 |
| `frontend/src/main/resources/application.yml` | modified | 既定ログレベルを `INFO` へ変更（`SEC-H1`）。 |
| `backend/src/test/resources/application.yml` | modified | テスト専用の独立した `app.jwt.secret` / `app.crypto.secret`（各 32 バイト以上）を明示設定（`SEC-H6`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java` | modified | バイナリパス（`/download`, `/export`）・非テキスト `Content-Type` のフィルタ除外／省略（`PERF-H5`）および汎用機密 JSON キー（`password`, `secret`, `token` 系）の `"***"` マスキングを追加（`SEC-H1`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java` | modified | バイナリパス・非テキスト `Content-Type` のボディ読み取りスキップ（`PERF-H5`）および汎用機密 JSON キーの `"***"` マスキングを追加（`SEC-H1`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeEntryService.java` | modified | `applyFields` で `issueId` の所属プロジェクト一致を必須検証（不一致時は存在秘匿のため 404）。`updateTimeEntry` で本人更新時の変更先 `TIME_LOG` 権限・他者更新時の移動先 `PROJECT_MANAGE` 権限を必須検証（`SEC-H2`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AuthController.java` | modified | ログイン／新規登録成功時に `request.changeSessionId()` でセッション ID をローテーションし、ログアウト時に `session.invalidate()` でセッション破棄（`SEC-H3`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java` | modified | 未認証および 401 ハンドリング時に属性クリアに加えて `session.invalidate()` を実行（`SEC-H3`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` | modified | 全 9 箇所の `UriComponentsBuilder#toUriString()` を `.uri(uriBuilder -> ... .build())` へ統一し、`searchIssues` / `getGantt` の自由入力 `keyword` はテンプレート変数バインド（`"{keyword}"` + `Map.of("keyword", keyword)`）で `{}`・`&` を安全にエンコード（`SEC-H4`）。未使用 `UriComponentsBuilder` import を削除。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/dto/ProjectRepositoryResponse.java` | modified | `from(entity, includeManagementDetails)` を追加し、非管理者向けに `webhookPath` と `lastWebhookMessage` を `null` マスク（`SEC-H5`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectRepositoryService.java` | modified | `getRepository` で `PROJECT_MANAGE` 権限を判定して `ProjectRepositoryResponse.from(repo, canManage)` を返却（`SEC-H5`）。 |
| `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/ProjectRepositoryController.java` | modified | `repository.webhookPath() != null` ガードを追加し、`null` 時の `"http://...null"` 連結を防止（`SEC-H5`）。 |
| `frontend/src/main/resources/templates/projects/repository.html` | modified | `webhookFullUrl != null` および `repository.lastWebhookMessage != null` ガードを追加（`SEC-H5`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtTokenProvider.java` | modified | `prod` プロファイルまたは `app.security.strict-secrets=true` 時に未設定・既定開発値・32 バイト未満を `IllegalStateException` で fail-fast 拒否（`SEC-H6`）。 |
| `backend/src/main/java/org/parfait/prjmgr/backend/service/SecretCryptoService.java` | modified | `prod` / strict モード時に未設定・既定開発値・32 バイト未満・JWT 鍵との同一値を fail-fast 拒否。用途ラベル付き HMAC-SHA256 鍵導出へ移行（旧 SHA-256 復号フォールバックで後方互換性維持）（`SEC-H6`）。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/config/HttpLoggingFilterTest.java` | added test | 汎用機密 JSON キーマスクとバイナリパス／非テキスト `Content-Type` 除外の単体テストを追加。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java` | modified | 他プロジェクト（非公開）チケット紐付け 404 拒否・題名非漏洩、および無権限プロジェクトへの工数移動 403 拒否テストを追加。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/GitHubRepoIntegrationTest.java` | modified | 公開プロジェクトで非メンバー／非管理者へ `webhookPath`・`lastWebhookMessage` が `null` マスクされ、管理者には返却されるテストを追加。 |
| `backend/src/test/java/org/parfait/prjmgr/backend/SecretCryptoAndCommitParserTest.java` | modified | `JwtTokenProvider`・`SecretCryptoService` の strict モード fail-fast（未設定・既定値・短鍵・同一鍵）および独立強鍵での正常動作テストを追加。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/security/FrontendSecurityTest.java` | modified | ログイン時のセッション ID ローテーション・ログアウト時および 401 時の `session.isInvalid()` 検証を追加／更新。 |
| `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java` | modified | `searchIssues` の `"{test}&size=9999"` 安全エンコード検証、および `RestClientLoggingInterceptor` の機密キーマスク・バイナリ除外テストを追加。 |
| `docs/screens/README.md` | modified | セッション固定化対策（`changeSessionId()`）およびログアウト・401 時の `session.invalidate()` 仕様を追記。 |

## Diff Highlights (optional)

`BackendApiClient` の自由入力 `keyword` のテンプレート変数バインド（`{test}&size=9999` のテンプレート誤展開・クエリ注入防止）：

```java
if (keyword != null && !keyword.isBlank()) {
  builder.queryParam("keyword", "{keyword}");
  return builder.build(Map.of("keyword", keyword));
}
return builder.build();
```

`TimeEntryService` の `issueId` 所属整合検証と変更先プロジェクト権限チェック：

```java
if (entry.getUser().getId().equals(operatorUserId)) {
  authorizationService.requireProjectPermission(targetProjectId, operatorUserId, "TIME_LOG");
} else {
  authorizationService.requireProjectPermission(originalProjectId, operatorUserId, "PROJECT_MANAGE");
  if (!originalProjectId.equals(targetProjectId)) {
    authorizationService.requireProjectPermission(targetProjectId, operatorUserId, "PROJECT_MANAGE");
  }
}
```

## Tests Added or Updated

- `HttpLoggingFilterTest::masksSensitiveJsonFieldsWhileKeepingNonSensitiveFields` / `omitsBinaryPathsAndNonTextContentTypes` — `password` / `secret` / `token` 系キーマスクおよびバイナリ除外を検証。
- `SecurityTest::timeEntryRejectsCrossProjectIssueAndUnauthorizedProjectMove` — 非公開チケット ID 指定の 404 拒否（題名非漏洩）と無権限プロジェクト移動の 403 拒否を検証。
- `GitHubRepoIntegrationTest::repositorySettingsAuthzMaskingAndConnectionTestWork` — 公開プロジェクトでの非管理者向け `webhookPath` / `lastWebhookMessage` マスクを検証。
- `SecretCryptoAndCommitParserTest::strictModeRejectsMissingDefaultShortOrSharedSecrets` — 本番／strict モードでの JWT 鍵・暗号化鍵 fail-fast と独立強鍵での暗号化復号を検証。
- `FrontendSecurityTest::loginRotatesSessionIdAndLogoutInvalidatesSession` / `backendUnauthorizedClearsSessionAndRedirectsToLogin` — セッション ID 再生成およびログアウト・401 時のセッション無効化を検証。
- `BackendApiClientTest::searchIssuesEncodesTemplateBracesAndAmpersandWithoutParameterInjection` / `loggingInterceptorMasksSensitiveJsonFieldsAndOmitsBinary` — `{}`・`&` を含むクエリ値の安全なエンコードとログマスク／バイナリ除外を検証。

## Local Verification

- Commands run:
  - `Set-Location backend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → **BUILD SUCCESS**
    - Spotless: 250 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 113, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 5`（Medium `CT_CONSTRUCTOR_THROW`: `JwtTokenProvider` 2 箇所、`SecretCryptoService` 3 箇所 — 起動時 fail-fast のための意図的なコンストラクタ例外送出）
  - `Set-Location frontend; mvn spotless:apply; if ($LASTEXITCODE -eq 0) { mvn spotless:check checkstyle:check test spotbugs:check }` → 初回実行時に `BackendApiClient#searchIssues` で `uriBuilder.queryParam("keyword", "{test}&size=9999").build()` が `{test}` をテンプレート変数解釈する挙動をテストで捕捉し、`queryParam("keyword", "{keyword}")` + `build(Map.of("keyword", keyword))` へ修正（併せて `AuthResponse` テスト引数修正）後、再実行で **BUILD SUCCESS**
    - Spotless: 73 files clean
    - Checkstyle: `0 violations`
    - Tests: `Tests run: 123, Failures: 0, Errors: 0, Skipped: 0`
    - SpotBugs: `Total bugs: 2`（既存の Medium `HomeController.java:49-50`、`SearchFilterSessionStore.java:217-225` のみ）
- Manual checks: 未実施（`/speckit-bug-test slug=review-step2-security` で検証予定）

## Deviations from Assessment

- **SEC-H4 のテンプレート変数バインド強化**: `UriBuilder#queryParam("keyword", keyword).build()` だけでは Spring が `{test}` をテンプレート変数として展開しようとするため、`searchIssues` と `getGantt` では `queryParam("keyword", "{keyword}")` + `build(Map.of("keyword", keyword))` を採用し、波括弧・アンパサンド双方を完全に保護した。
- **SEC-H2 の不一致時ステータス**: 非公開チケット ID の存在推測（オラクル）まで遮断するため、アセスメントの代替案で示した `404`（`ResourceNotFoundException`）を採用した。
- **SEC-H5 のフロントエンド `null` ガード追加**: `ProjectRepositoryController#view` および `templates/projects/repository.html` が `webhookPath != null` を前提としていたため、`null` 時に `"http://...null"` が出力されないようガードを追加した。
- **SEC-H6 の既存データ後方互換性**: `SecretCryptoService#decrypt` は用途ラベル付き新鍵で復号を試行し、失敗時のみ旧 SHA-256 導出鍵へフォールバックすることで既存暗号化データの互換性を維持した。

## Follow-ups

- `/speckit-bug-test slug=review-step2-security` を実行し、全 6 項目の検証レポートを作成する。
- 本番デプロイ手順書（`docs/10_setup_manual.md`）へ `SPRING_PROFILES_ACTIVE=prod`（または `APP_SECURITY_STRICT_SECRETS=true`）時の `JWT_SECRET`・`APP_CRYPTO_SECRET`（各 32 バイト以上・独立必須）設定要件の追記を検討する。
