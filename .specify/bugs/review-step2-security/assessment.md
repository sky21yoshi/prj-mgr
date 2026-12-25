# Bug Assessment: レビュー指摘対応 Step2 セキュリティ緊急対応（6 項目）

- **Slug**: review-step2-security
- **Created**: 2026-12-25
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> レビュー指摘対応Step2セキュリティ緊急対応:
>
> - SEC-H1（両モジュールの既定ログレベル INFO 化＋汎用機密キーマスク＋ PERF-H5 バイナリ除外）
> - SEC-H2（TimeEntryService の issueId 所属整合＆移動先プロジェクト権限チェック）
> - SEC-H3（AuthController の changeSessionId()＋session.invalidate()）
> - SEC-H4（BackendApiClient 全 9 箇所の .uri(uriBuilder -> ...) 統一）
> - SEC-H5 / SEC-H6（webhookPath 権限マスク、本番シークレット fail-fast＆鍵分離）

出典：`docs/98_review_result.md` の Step 2 改善ロードマップ該当 6 項目（`SEC-H1`〜`SEC-H6` および `PERF-H5` のバイナリログ除外）。

## Symptom

認証・認可・秘密鍵管理・セッション管理・ログ保護・HTTP クライアント URI 構築の各領域において、以下の高重大度セキュリティ欠陥（および関連する大容量バイナリログ負荷）が存在している。

1. **SEC-H1 + PERF-H5 バイナリ除外（既定 `DEBUG` ログでの機密平文出力＋バイナリ全量キャッシュ）**: Backend／Frontend ともに既定ログレベルが `DEBUG` であり、マスク対象パスが `/api/auth/` と `/reset-password` のみに限定されているため、`PUT /api/users/me/password`（平文パスワード）や `PUT /api/projects/{id}/repository`（GitHub PAT・Webhook シークレット）のボディがログファイルへ平文出力される。また `DEBUG` 有効時に添付ダウンロード・CSV エクスポート等のバイナリ応答まで全量キャッシュ・UTF-8 文字列化している。期待動作は既定ログレベルを `INFO` とし、`DEBUG` 有効時でも機密 JSON キーを汎用マスクし、バイナリ系パス・非テキスト `Content-Type` のボディキャッシュ／文字列化をスキップすること。
2. **SEC-H2（工数 API の IDOR・非公開チケット題名窃取＆無権限プロジェクト移動）**:
   - `TimeEntryService#applyFields` が `request.issueId()` の所属プロジェクトと `request.projectId()` の一致を未検証のため、任意プロジェクトの `TIME_LOG` 権限者が非公開プロジェクトのチケット ID を指定して登録でき、レスポンスの `issueSubject` から非公開チケット題名を窃取できる。
   - `TimeEntryService#updateTimeEntry` で本人更新時に変更先 `request.projectId()` の `TIME_LOG` 権限（他者更新時は変更先 `PROJECT_MANAGE` 権限）を検証しておらず、権限のない非公開プロジェクトへ工数を移動できる。
3. **SEC-H3（セッション固定化対策欠如およびログアウト・401 時のセッション未破棄）**: `FrontendSecurityConfig` が `.formLogin(disable)` + `.anyRequest().permitAll()` 構成のため Spring Security のセッション固定化保護が効かず、`AuthController#login` / `register` でもセッション ID を再生成していない。また `AuthController#logout` や `FrontendExceptionHandler` の 401 処理で属性削除のみ行い `session.invalidate()` を呼んでいない。期待動作は認証成功時に `request.changeSessionId()` でセッション ID をローテーションし、ログアウト・401 時にセッション自体を破棄すること。
4. **SEC-H4（`UriComponentsBuilder#toUriString()` によるクエリパラメータ注入＆500 クラッシュ）**: `BackendApiClient` 内の 9 箇所で `builder.toUriString()` を `restClient.get().uri(String)` へ渡している。`toUriString()` は `&` や `{` `}` をエンコードしないため、ユーザー入力に `foo&size=9999` を含めるとクエリパラメータ注入（HTTP Parameter Pollution）が成立し、`{test}` を含めると URI テンプレート展開例外で 500 クラッシュする。期待動作は全箇所を `.uri(uriBuilder -> ... .build())` 形式へ統一し、クエリ値が安全にエンコード・テンプレート非解釈されること。
5. **SEC-H5（非管理者への `webhookPath` 露出）**: `ProjectRepositoryService#getRepository` が `requireProjectView` のみで `ProjectRepositoryResponse.from(repo)` を返却しており、公開プロジェクトでは非メンバーや閲覧専用ユーザーにも管理用の `webhookPath`（`/webhooks/github/{webhookToken}`）が露出する。期待動作は `PROJECT_MANAGE` 権限を持たないユーザー向けには `webhookPath`（および運用詳細 `lastWebhookMessage`）を `null` マスクすること。
6. **SEC-H6（本番シークレットの既定値フォールバック・鍵共有）**: `app.jwt.secret` にソース上の既定値が存在し、`app.crypto.secret` 未設定時は `SecretCryptoService` が `app.jwt.secret` へフォールバックする。本番環境での環境変数設定漏れ時に既知鍵で起動してしまい、さらに JWT 署名鍵と GitHub PAT／Webhook シークレット暗号化鍵が同一シークレットを共有してしまう。期待動作は本番プロファイル等で未設定・既定値・32 バイト未満・JWT／暗号化鍵の同一設定を起動時 fail-fast で拒否し、両鍵を独立かつ用途分離した導出方式とすること。

## Reproduction

1. **SEC-H1 + PERF-H5**: 既定設定（`APP_LOG_LEVEL` 未指定＝`DEBUG`）で起動し、`PUT /api/users/me/password` または `PUT /api/projects/{id}/repository` を実行する → `HttpLoggingFilter` / `RestClientLoggingInterceptor` がパス一致せず、リクエスト JSON 内の `currentPassword` / `newPassword` / `accessToken` / `webhookSecret` が平文でログ出力される。また添付ダウンロード `/api/issues/{id}/attachments/{attId}/download` 実行時にバイナリ全量がキャッシュ・文字列化される。
2. **SEC-H2**: 非公開プロジェクト B にチケット #99 を作成する。プロジェクト A のみ `TIME_LOG` 権限を持つユーザーが `POST /api/time-entries`（`projectId=A, issueId=99`）を送る → 201 で登録が通り、レスポンス `issueSubject` にチケット #99 の題名が返る。さらに登録済み工数を `PUT /api/time-entries/{id}`（`projectId=B`）で更新すると、プロジェクト B の権限なしで移動できてしまう。
3. **SEC-H3**: 未ログインで `/login` にアクセスして `JSESSIONID` を取得し、そのまま `POST /login` で認証成功する → 認証前後で `JSESSIONID` が変化しない。その後 `POST /logout` を実行しても `HttpSession` 自体は破棄（`invalidate`）されない。
4. **SEC-H4**: ログイン後、チケット一覧やユーザー検索などでキーワードに `{test}` または `foo&size=9999` を入力して検索する → `BackendApiClient` の `builder.toUriString()` 経由で `restClient.get().uri(uri)` に渡され、`{test}` で `IllegalArgumentException`（URI テンプレート変数未展開）、`&size=9999` でクエリパラメータ注入が発生する。
5. **SEC-H5**: 公開プロジェクトに GitHub リポジトリ連携を設定し、非メンバーまたは閲覧専用ユーザーで `GET /api/projects/{id}/repository` を呼び出す → `webhookPath: "/webhooks/github/<token>"` がそのまま返却される。
6. **SEC-H6**: 環境変数 `JWT_SECRET`・`APP_CRYPTO_SECRET` を未設定のまま本番想定（例：`SPRING_PROFILES_ACTIVE=prod`）でバックエンドを起動する → 既定開発鍵 `prj-mgr-default-dev-secret-key-please-change-in-prod` で起動成功し、`SecretCryptoService` も同一シークレットから暗号鍵を導出してしまう。

## Suspected Code Paths

- `backend/src/main/resources/application.yml:45-46` — `logging.level.org.parfait.prjmgr` / `org.springframework.web.servlet` の既定値が `DEBUG`（SEC-H1）。
- `frontend/src/main/resources/application.yml:41-42` — `logging.level.org.parfait.prjmgr` / `org.springframework.web.client` の既定値が `DEBUG`（SEC-H1）。
- `backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java:38-40, 52-77, 90-106` — バイナリパス／非テキスト `Content-Type` 除外が無く、`extractPayload()` が `/api/auth/` と `/reset-password` のみマスク（SEC-H1, PERF-H5）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java:30-78` — バイナリパス／非テキスト `Content-Type` 除外が無く、`formatPayload()` が `/api/auth/` と `/reset-password` のみマスク（SEC-H1, PERF-H5）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeEntryService.java:142-154, 179-197` — `updateTimeEntry` に変更先プロジェクト権限チェックが欠落し、`applyFields` に `issue.getProject().getId().equals(project.getId())` の検証が欠落（SEC-H2）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AuthController.java:63-83, 115-136, 155-165` — `login` / `register` で `request.changeSessionId()` 未実行、`logout` で `session.invalidate()` 未実行（SEC-H3）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java:34-40, 74-83` — 401 / 未認証時のセッション破棄で `sessionAuthHelper.clear(session)` のみ実行（SEC-H3）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java:271, 925, 1036, 1079, 1120, 1212, 1253, 1614, 1640` — 計 9 箇所で `builder.toUriString()` を `restClient.get().uri(String)` へ渡している（SEC-H4）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectRepositoryService.java:78-87` — `getRepository()` が権限に関係なく `ProjectRepositoryResponse.from(repo)`（`webhookPath` 含む）を返却（SEC-H5）。
- `backend/src/main/java/org/parfait/prjmgr/backend/dto/ProjectRepositoryResponse.java:36-53` — `from(entity)` が常に `webhookPath` を設定（SEC-H5）。
- `backend/src/main/resources/application.yml:29-34` — `app.jwt.secret` の既定値定義および `app.crypto.secret` の空文字既定（SEC-H6）。
- `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtTokenProvider.java:38-46` — シークレット強度・既定値禁止の起動時検証が存在しない（SEC-H6）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/SecretCryptoService.java:41-47, 147-154` — `cryptoSecret` 未設定時に `jwtSecret` へフォールバックし、単純 SHA-256 で鍵導出している（SEC-H6）。

## Root Cause Hypothesis

6 項目すべてがコード・設定ファイル上で直接確認できる明確なセキュリティ設計／実装上の欠陥である（**confidence: high**）。具体的には、開発利便性重視の既定設定（既定 `DEBUG` ログ・既定シークレット鍵・フォールバック鍵共有）、認可境界の検証漏れ（`TimeEntryService` の `issueId` 所属整合と移動先プロジェクト権限、`ProjectRepositoryService` の `webhookPath` 権限分離）、Spring Security を `.formLogin(disable)` で構成したことに伴うセッションライフサイクル管理の自前実装不足（`changeSessionId()` / `invalidate()`）、および `RestClient` への URI 構築方式の混在（`toUriString()` によるテンプレート再解釈と未エンコード結合）がそれぞれの直接原因である。

## Proposed Remediation

**Preferred**:

1. **SEC-H1 + PERF-H5 バイナリ除外（`application.yml` x2, `HttpLoggingFilter.java`, `RestClientLoggingInterceptor.java`）**:
   - Backend／Frontend 両方の `application.yml` で既定ログレベルを `${APP_LOG_LEVEL:INFO}` へ変更する（開発時にデバッグログが必要な場合は環境変数 `APP_LOG_LEVEL=DEBUG` で明示有効化）。
   - `HttpLoggingFilter` と `RestClientLoggingInterceptor` の双方で以下を実装する：
     - バイナリ除外（`PERF-H5`）：`/download`・`/export` を含むパスや、`Content-Type` がテキスト／JSON（`application/json`, `text/*`, `application/problem+json` 等）以外の `multipart/*`, `application/octet-stream`, `image/*`, `application/pdf` 等はボディのキャッシュ・UTF-8 文字列化をスキップし `<binary omitted>` と記録する（`HttpLoggingFilter` では `shouldNotFilter` または応答 `Content-Type` 判定で大容量バイナリの不要な文字列化を回避）。
     - 汎用機密キーマスキング：既存の `/api/auth/`・`/reset-password` 全体マスクに加え、JSON ボディ文字列内の機密キー（`password`, `currentPassword`, `newPassword`, `confirmPassword`, `temporaryPassword`, `accessToken`, `refreshToken`, `webhookSecret`, `token`, `secret` 等、大文字小文字無視）の値を正規表現で `"***"` にマスクする（既存の `SecurityTest#passwordIsHashedAndAuthPayloadsAreMaskedInLogs` や `adminCanResetActiveUserPassword...` のログ検証とも整合）。
2. **SEC-H2（`TimeEntryService.java`）**:
   - `applyFields(TimeEntry entry, TimeEntryRequest request)` で `issue != null` の場合、`!issue.getProject().getId().equals(project.getId())` であれば `IllegalArgumentException("指定されたチケットはこのプロジェクトに属していません")`（HTTP 400）を送出する。
   - `updateTimeEntry(Long id, TimeEntryRequest request, Long operatorUserId)` で以下を必須検証する：
     - 本人更新かつプロジェクト変更時（または常に）：変更先 `request.projectId()` に対する `TIME_LOG` 権限を `authorizationService.requireProjectPermission(request.projectId(), operatorUserId, "TIME_LOG")` で検証する（元のプロジェクトから移動していない場合でも変更先＝現在プロジェクトの `TIME_LOG` 権限チェック、またはプロジェクト変更時チェックを実施）。
     - 他者記録更新時：元プロジェクトの `PROJECT_MANAGE` 権限に加え、プロジェクト変更がある場合は変更先 `request.projectId()` の `PROJECT_MANAGE` 権限も検証する。
3. **SEC-H3（`AuthController.java`, `FrontendExceptionHandler.java`）**:
   - `AuthController#login` および `register` に `HttpServletRequest request` を追加し、認証成功後に `request.changeSessionId()`（既存セッションがある場合は ID 再生成、なければ新規セッション作成）を実行してから `sessionAuthHelper.saveAuth(session, auth)` を呼ぶ。
   - `AuthController#logout` では `sessionAuthHelper.clear(session)` の後に `session.invalidate()` を呼んでセッション自体を破棄する（フラッシュ属性は `RedirectAttributes` により新セッションまたはリダイレクトへ引き継がれる点を確認）。
   - `FrontendExceptionHandler` の 401 ハンドラ／未認証ハンドラでも安全に `session.invalidate()`（既存セッションがある場合）を行う。
4. **SEC-H4（`BackendApiClient.java` 全 9 箇所）**:
   - L271, L925, L1036, L1079, L1120, L1212, L1253, L1614, L1640 の全 9 箇所の `UriComponentsBuilder#toUriString()` → `restClient.get().uri(uri)` を、他のメソッド（`getCalendar`, `globalSearch` 等）と同一の `.uri(uriBuilder -> { ... return builder.build(); })`（パス変数ありは `.build(projectId)`）へ統一する。
5. **SEC-H5（`ProjectRepositoryService.java`, `ProjectRepositoryResponse.java`）**:
   - `ProjectRepositoryResponse` に `from(ProjectRepository entity, boolean includeManagementDetails)`（または `fromMasked(entity)`）を追加し、`includeManagementDetails == false` の場合は `webhookPath` と `lastWebhookMessage` を `null` とする。
   - `ProjectRepositoryService#getRepository` で `boolean canManage = authorizationService.hasProjectPermission(projectId, userId, "PROJECT_MANAGE")` を判定し、`ProjectRepositoryResponse.from(repo, canManage)` を返す（`upsertRepository` は既に `PROJECT_MANAGE` 必須のため `true`）。
6. **SEC-H6（`JwtTokenProvider.java`, `SecretCryptoService.java`, `backend/src/main/resources/application.yml`, `backend/src/test/resources/application.yml`）**:
   - `Environment`（アクティブプロファイル）と設定値を受け取り、`prod` プロファイル有効時（または `app.security.strict-secrets=true` 設定時）に以下を**起動時 fail-fast（`IllegalStateException`）**で拒否する：
     - `app.jwt.secret` が空、既定開発値のまま、または UTF-8 で 32 バイト未満。
     - `app.crypto.secret` が空、既定開発値のまま、32 バイト未満、または `app.jwt.secret` と同一値。
   - `SecretCryptoService` は `app.crypto.secret` を独立した必須シークレットとして扱い（開発／テストの非 strict 時のみフォールバックまたはテスト専用既定値を許容）、鍵導出には用途ラベル付きの HMAC-SHA256（例：`HMAC-SHA256("prj-mgr:secret-crypto:v1", cryptoSecret)`）を用いて JWT 署名鍵との暗号学的分離を明確にする。
   - `backend/src/test/resources/application.yml` にもテスト専用の独立した `app.jwt.secret`・`app.crypto.secret` を明示設定する。

**Alternatives** (optional):

- **SEC-H6 の fail-fast 発動条件**:
  - 案 A（推奨）：`prod` プロファイル有効時 **または** `app.security.strict-secrets: true` 時に fail-fast とし、ローカル開発（デフォルトプロファイル）の起動体験を壊さず、本番デプロイ（`SPRING_PROFILES_ACTIVE=prod` または `APP_SECURITY_STRICT_SECRETS=true`）で確実に遮断する（`docs/10_setup_manual.md` へ明記）。
  - 案 B：`dev` / `test` 以外のすべてのプロファイル（デフォルト含む）で fail-fast とする。より厳格だが、既存の `mvn spring-boot:run` や `docker-compose` が環境変数未設定だと起動できなくなるため、起動手順・Compose ファイルの変更も必須になる。
- **SEC-H2 の不一致時ステータス**: 所属不一致時に 400（`IllegalArgumentException`）ではなく 404（`ResourceNotFoundException`）を返すと、非公開チケット ID の存在有無の推測（オラクル）まで完全に遮断できる。

**Files likely to change**:

- `backend/src/main/resources/application.yml`
- `frontend/src/main/resources/application.yml`
- `backend/src/test/resources/application.yml`
- `backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java`
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeEntryService.java`
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AuthController.java`
- `frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java`
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectRepositoryService.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/dto/ProjectRepositoryResponse.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtTokenProvider.java`
- `backend/src/main/java/org/parfait/prjmgr/backend/service/SecretCryptoService.java`
- 関連テストファイル（新規／更新）：
  - `backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java`（更新：パスワード変更ログマスク、工数 IDOR／プロジェクト移動拒否）
  - `backend/src/test/java/org/parfait/prjmgr/backend/GitHubRepoIntegrationTest.java`（更新：非管理者への `webhookPath` マスク、リポジトリ設定ログの PAT／Webhook シークレットマスク）
  - `backend/src/test/java/org/parfait/prjmgr/backend/SecretCryptoAndCommitParserTest.java`（更新：本番／strict 時の鍵未設定・既定値・短鍵・同一鍵 fail-fast および鍵分離テスト）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/security/FrontendSecurityTest.java`（更新：ログイン／登録時の `changeSessionId()` およびログアウト時の `invalidate()` 検証）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java`（更新：`{test}` や `foo&size=9999` を含むクエリパラメータが安全にエンコードされ 500 にならない・注入されないテスト、および `RestClientLoggingInterceptor` の機密キーマスク／バイナリ除外テスト）
- ドキュメント同期（`docs/10_setup_manual.md`, `docs/03_interface.md`, `docs/screens/README.md` 等）

**Tests to add or update**:

- **SEC-H1 + PERF-H5**: `HttpLoggingFilter` と `RestClientLoggingInterceptor` の単体／結合テストで、`password` / `currentPassword` / `newPassword` / `accessToken` / `webhookSecret` が `"***"` にマスクされること、およびバイナリパス・`application/octet-stream` が `<binary omitted>` 扱いになることを検証。
- **SEC-H2**: 非公開プロジェクトのチケット ID を別プロジェクト工数へ指定した場合に拒否（400/404）されること、および権限のない別プロジェクトへの工数更新移動が 403 で拒否されることを検証。
- **SEC-H3**: MockMvc でログイン／新規登録前後でセッション ID が変更されること、およびログアウト後に旧セッションが無効化されることを検証。
- **SEC-H4**: `BackendApiClientTest` で `searchIssues` 等に `keyword="{test}&size=9999"` を渡した際、500 クラッシュせず単一のエンコード済み `keyword` クエリパラメータとしてバックエンドへ届くことを検証。
- **SEC-H5**: `GitHubRepoIntegrationTest` で閲覧専用ユーザー／非メンバーによる `GET /api/projects/{id}/repository` のレスポンスで `webhookPath` が `null` であり、管理者（`PROJECT_MANAGE`）には従来通り返却されることを検証。
- **SEC-H6**: `JwtTokenProvider`・`SecretCryptoService` の単体テストで、`prod` プロファイル（または strict モード）において未設定・既定値・32 バイト未満・JWT 鍵と同一の暗号鍵が `IllegalStateException` で fail-fast すること、および用途ラベル付き鍵導出で暗号化・復号が正常動作することを検証。

## Risks & Considerations

- **既存暗号化データの互換性（SEC-H6）**: `SecretCryptoService` の鍵導出方式を単純 SHA-256 から用途ラベル付き HMAC-SHA256 へ変更すると、既存 DB に旧方式で暗号化保存済みの `encrypted_access_token` / `encrypted_webhook_secret` が復号できなくなる。既存データがある環境では、復号時に新鍵失敗時のみ旧鍵フォールバック（または再設定手順の案内）を検討すること。
- **既存テストのログ出力検証（SEC-H1）**: `application.yml` の既定ログレベルを `INFO` に変更するため、`OutputCaptureExtension` を使用するテスト（`SecurityTest` 等）が引き続き正常動作することを確認する（パスワード非出力アサーションは `INFO` でもパスする）。また `HttpLoggingFilter` / `RestClientLoggingInterceptor` のマスキング動作テストは明示的に `DEBUG` レベルを有効化して検証する。
- **フロントエンド画面での `webhookPath == null` 表示（SEC-H5）**: `frontend/src/main/resources/templates/projects/repository.html` が `repository.webhookPath` を表示する際、`null` でもテンプレートエラーにならず非表示（または管理者のみ表示）になるか `/speckit-bug-fix` 時に確認すること。
- **`RedirectAttributes` と `session.invalidate()` の順序（SEC-H3）**: Spring MVC の `FlashMapManager` はリクエスト完了時に `HttpSession` へフラッシュ属性を書き込む。`logout()` 内で `session.invalidate()` を呼んだ直後に `redirectAttributes.addFlashAttribute(...)` を設定すると、レスポンス書き込み時に Spring が新しいセッションを作成してフラッシュメッセージを格納するため、ログアウト後の「ログアウトしました。」メッセージ表示が維持されるか MockMvc で確認すること。
- **`BackendApiClient` の既存モックテストへの影響（SEC-H4）**: `BackendApiClient` 内部の `.uri(...)` 書き換えはメソッドシグネチャを変更しないため、コントローラテストのモック互換性は維持される。

## Open Questions

- **SEC-H6 の厳格チェック発動条件**: ローカル開発（デフォルトプロファイル）の利便性を維持するため、`prod` プロファイルまたは `APP_SECURITY_STRICT_SECRETS=true` 時に fail-fast とする方針（案 A）で進めてよいか（あるいはデフォルトプロファイルでも必須化する案 B とするか）。
- **SEC-H2 の所属不一致時ステータス**: 存在秘匿を優先して `404` とするか、バリデーションエラーとして `400` とするか（指定がなければ存在秘匿の観点で `400` または `404` のいずれか既存規約と整合する方を選択）。
