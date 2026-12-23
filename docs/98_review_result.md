# コードレビュー結果（Backend / Frontend）

- **対象システム**: `prj-mgr`（`backend/`・`frontend/`）
- **レビュー実施日**: 2026-12-23
- **レビュー観点**: セキュリティ、バグ・エッジケース・データ整合性、パフォーマンス、設計・保守性

---

## 全体総評

両モジュールとも、Spring Boot + JPA + Thymeleaf の責務分離、AES-256-GCM 暗号化・定数時間署名検証、CommonMark + Jsoup による許可リストサニタイズ、CSV インジェクション対策、充実した単体／統合テストなど、基礎品質は高い水準にある。  
一方で、**実機動作で確実に失敗するバグ（Frontend の HTTP `PATCH` 非対応）**、**パスワード変更・GitHub PAT の平文ログ漏洩**、**工数 API の権限・プロジェクト整合チェック漏れ**、**セッション固定化対策欠如** など、本番運用前に優先的に解消すべき **High 指摘が計 10 件（Backend 5 件・Frontend 5 件）** 検出された。

### 指摘件数サマリー

| モジュール | High | Medium | Low | 合計 |
| :--- | :---: | :---: | :---: | :---: |
| **Backend (`backend/`)** | 5 | 8 | 6 | 19 |
| **Frontend (`frontend/`)** | 5 | 6 | 3 | 14 |
| **合計** | **10** | **14** | **9** | **33** |

---

## 1. バックエンド (`backend/`) レビュー結果

### 1.1 良い点

1. **認可・暗号化・添付ファイル処理の堅実な基礎実装**:
   - `AuthorizationService` にシステム管理者・プロジェクト閲覧・ロール権限チェックを集約。
   - `SecretCryptoService` で AES-256-GCM（12 バイトランダム IV + 128bit タグ）および `MessageDigest.isEqual` による定数時間 HMAC-SHA256 署名検証を実装。
   - `IssueAttachmentService` / `IssueAttachmentController` で拡張子ホワイトリスト（HTML/SVG 除外）、パストラバーサル除去、`X-Content-Type-Options: nosniff`、`Content-Disposition` 制御を徹底。
2. **一部クエリでの N+1 回避とプライバシー配慮**:
   - `ActivityService`（`JOIN FETCH`）、`RoadmapService`（`sumHoursByIssueIdIn`）、`KanbanService`（`findParentIdsWithChildren`）、`IssueJournalFormatterService`（ID 事前収集の一括解決＋非公開親チケット題名マスク）など、データ取得効率と情報漏洩防止への配慮がある。
3. **`open-in-view: false` とトランザクション境界の意識**:
   - `application.yml` で `spring.jpa.open-in-view: false` を設定し、参照系メソッドへ一貫して `@Transactional(readOnly = true)` を付与。
4. **テストの充実度と決定論的設計**:
   - 単体／統合テストが充実しており、主要サービスにテスト用 `Clock` 注入コンストラクタを備えている。
5. **静的解析・品質基盤**:
   - Java 21 `record` DTO を活用し、`pom.xml` に Spotless・Checkstyle・JaCoCo を組み込んでいる。

### 1.2 改善指摘一覧（Backend）

#### High（優先度高）

| ID | 分類 | 対象箇所 | 問題点 | 改善案 |
| :---: | :--- | :--- | :--- | :--- |
| **BE-H1** | セキュリティ | `backend/src/main/java/org/parfait/prjmgr/backend/config/HttpLoggingFilter.java` (L97-105)<br>`backend/src/main/resources/application.yml` (L44-45) | 既定ログレベルが `DEBUG` のうえ、マスク対象が `/api/auth/` と `/reset-password` のみに限定されており、`PUT /api/users/me/password` の平文パスワードや `PUT /api/projects/{id}/repository` の GitHub PAT・Webhook シークレットが `./logs/backend.log` へ平文出力される。 | 既定ログレベルを `INFO` に変更し、JSON キー名（`password`, `currentPassword`, `newPassword`, `confirmPassword`, `accessToken`, `webhookSecret`, `token`, `temporaryPassword` 等）ベースの汎用マスキングを導入する。 |
| **BE-H2** | セキュリティ | `backend/src/main/java/org/parfait/prjmgr/backend/service/TimeEntryService.java` (L105-115, L144-160, L186-205) | ① `updateTimeEntry` で本人更新時に変更先 `request.projectId()` の `TIME_LOG` 権限を未検証（他プロジェクトへ付け替え可能）。<br>② `applyFields` で指定 `issueId` が `request.projectId()` に属しているか・閲覧権限があるかを未検証（非公開プロジェクトのチケット ID 紐付け・不整合が可能）。 | ① 移動先プロジェクトの `TIME_LOG` 権限検証（または更新時のプロジェクト変更禁止）を追加する。<br>② `applyFields` で `issue.getProject().getId().equals(project.getId())` を検証し、不一致時は `400 Bad Request` とする。 |
| **BE-H3** | セキュリティ | `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtTokenProvider.java` (L39-44)<br>`backend/src/main/java/org/parfait/prjmgr/backend/service/SecretCryptoService.java` (L43-48)<br>`backend/src/main/resources/application.yml` (L30-35) | `app.jwt.secret` にソース上の既定値があり、`app.crypto.secret` も未設定時は JWT 鍵へフォールバックする。本番環境での設定漏れ時に既知鍵で起動してしまい、また JWT 鍵ローテーション時に暗号化済み PAT が復号不能になる。 | 本番プロファイルでは既定値を廃止し未設定・32 バイト未満は起動時 fail-fast とする。JWT 鍵と暗号化鍵は独立必須とし、開発用既定値は `dev`/`test` プロファイルのみに限定する。 |
| **BE-H4** | セキュリティ | `backend/src/main/java/org/parfait/prjmgr/backend/service/ProjectRepositoryService.java` (L78-87)<br>`backend/src/main/java/org/parfait/prjmgr/backend/dto/ProjectRepositoryResponse.java` (L46) | `getRepository` が閲覧権限のみで応答しており、公開プロジェクトであれば非メンバーの一般ユーザーへも管理用の `webhookPath`（`webhookToken`）が返却される。 | `PROJECT_MANAGE` 権限を持たない閲覧ユーザー向けには `webhookPath` を `null`（またはマスク）にして返却する。 |
| **BE-H5** | バグ / セキュリティ | `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtAuthenticationFilter.java` (L53-55) | 削除済みユーザーの有効 JWT で `userDetailsService.loadUserByUsername` が `UsernameNotFoundException` を送出した際に未捕捉となり、`401` ではなく `500 Internal Server Error` を返す。 | `try-catch (UsernameNotFoundException)` で捕捉し、認証コンテキストを設定せず後続フィルタ（`401` 応答）へ委ねる。 |

#### Medium（優先度中）

| ID | 分類 | 対象箇所 | 問題点 | 改善案 |
| :---: | :--- | :--- | :--- | :--- |
| **BE-M1** | 性能 | `Issue.java` (L26-73), `KanbanService.java` (L186), `GanttService.java` (L209), `CalendarService.java` (L187), `MyPageService.java` (L143, L153), `TimeEntryService.java` (L90), `ProjectService.java` (L75-78), `IssueBulkCsvService.java` (L239, L286, L406-408 他) | `Issue` の LAZY 関連（最大 8 関連）にバッチフェッチ未設定のため N+1 が発生。各種一覧サービスで DB 上限なしの全件 `findAll()` を実行しており、`TimeEntryService.summarizeTimeEntries` も全件ロード集計、`IssueBulkCsvService` もループ内で個別に `hasChildren` / `findById` を発行している。 | `hibernate.default_batch_fetch_size: 50` 設定、主要検索への `@EntityGraph` 適用、`SUM`/`COUNT` 集計クエリ化、`findParentIdsWithChildren` / `findAllById` 再利用、閲覧可能プロジェクトの専用クエリ化を実施する。 |
| **BE-M2** | データ整合性 | `IssueService.java` (L532-535)<br>`ProjectService.java` (L148-150)<br>`IssueBulkCsvService.java` (L770-776) | 親子関係の検証が自己参照（`parentId.equals(id)`）のみであり、2 段以上の循環参照（A→B→A 等）を登録できてしまう。 | 新しい親からルートまで祖先を辿り、対象自身の ID が含まれていれば `IllegalArgumentException` を送出する共通検証を導入する。 |
| **BE-M3** | バグ / 保守性 | `GlobalExceptionHandler.java` (L66-70, L79-83)<br>`GitHubWebhookService.java` (L106, L111) | ① `handleBadCredentials` が一律 `"ユーザー名またはパスワードが違います。"` を返すため、Webhook 署名検証失敗時のメッセージまで上書きされる。<br>② 不正 JSON・型不一致・`DataIntegrityViolationException`・フォールバック `Exception`（500 マスキング）のハンドラが不足。 | Webhook 署名検証失敗用に専用例外を分離し、Spring MVC 400 系・409・500 フォールバックの例外ハンドラを追加する。 |
| **BE-M4** | バグ | `UserService.java` (L349-351) | 唯一のシステム管理者が自己降格でき、システム管理者が 0 人になるロックアウトが発生し得る。 | 有効なシステム管理者数（`countByAdminTrueAndActiveTrue()`）が 1 以下の場合は自己降格を拒否する。 |
| **BE-M5** | セキュリティ | `IssueBulkCsvService.java` (L606-613, L637-640, L771-784) | CSV インポートで編集権限のない非公開プロジェクトのチケット ID を指定した際、エラーメッセージに非公開プロジェクトの識別子が含まれて漏洩する。また権限エラー応答（400 vs 403）が不統一。 | 権限外チケットのメッセージから非公開プロジェクト識別子を除去し、権限エラー応答を一貫させる。 |
| **BE-M6** | データ整合性 | `Issue.java`, `IssueRollupService.java` (L89-111), `IssueAttachmentService.java` (L134-137), `AuthService.java` (L58-62) | `@Version` 楽観ロック未導入のため同時編集・親ロールアップで後勝ち上書きが起こり得る。添付 20 件上限チェックの競合や、複数コンテナ時の初期管理者登録ロック（JVM 内 `synchronized`）にも制約がある。 | `Issue` へ `@Version` を導入し、必要箇所は DB レベルのロック（`FOR UPDATE` / アドバイザリロック等）を検討する。 |
| **BE-M7** | セキュリティ | `IssueService.java` (L740-750) | `findRelations` が関連先チケットのプロジェクト閲覧権限をフィルタしておらず、非公開プロジェクトのチケット ID との関連性が露出し得る。 | 関連先チケットの閲覧権限を検証し、閲覧不可の関連は除外する。 |
| **BE-M8** | 設計 / 保守性 | `IssueBulkCsvService.java` (1,266 行)<br>`IssueService.java` (1,006 行)<br>`IssueRollupService.java` (L217-220)<br>`GitHubWebhookService.java` (L258-267) | 履歴差分記録ロジック（`recordDiff`, `formatDecimal` 等）が 4 クラスに重複し小数表記が乖離している。また `IssueBulkCsvService` に一括編集・CSV エクスポート・インポートが混在し肥大化している。 | 履歴差分記録を共通コンポーネント（例: `IssueDiffRecorder`）へ統合し、`IssueBulkCsvService` を責務ごとに分割する。 |

#### Low（優先度低）

| ID | 分類 | 対象箇所 | 問題点 | 改善案 |
| :---: | :--- | :--- | :--- | :--- |
| **BE-L1** | エッジケース | `IssueService.java` (L367-374) | キーワード検索の LIKE ワイルドカード（`%`, `_`, `\`）が未エスケープ。 | エスケープ処理と `cb.like(..., pattern, '\\')` を適用する。 |
| **BE-L2** | エッジケース | `IssueTemplateService.java` (L256-259) | 変数展開後の `resolvedSubject` が 255 文字を超過した際に 400 ではなく DB 例外（500）になる。 | `resolvedSubject.length() > 255` の検証を追加する。 |
| **BE-L3** | エッジケース | `HolidayService.java` (L46-52) | `from` / `to` の片側のみ指定した場合に無視され全件返却になる。 | 片側指定での絞り込みに対応するか 400 バリデーションエラーとする。 |
| **BE-L4** | セキュリティ / 性能 | `IssueAttachmentService.java` (L140-156, L185-197)<br>`HttpLoggingFilter.java` (L55-76) | 添付画像のマジックバイト未検証、および DEBUG ログ時に `ContentCachingResponseWrapper` が最大 10MB のバイナリ応答も全量キャッシュ・文字列化する。 | 画像マジックナンバー検証を追加し、`HttpLoggingFilter` でバイナリ Content-Type をキャッシュ対象外にする。 |
| **BE-L5** | 設計 / セキュリティ | `GitHubWebhookService.java` (L141, L177, L203)<br>`JwtTokenProvider.java` (L88-115) | 複数コミット push 時に親ロールアップ操作者が最後のコミット作成者で上書きされ得る。JWT ヘッダの `alg` 明示検証とパスワード変更後失効機構（`tokenVersion`）が未実装。 | 親チケット単位で操作者を保持し、`alg == "HS256"` 検証および将来的な JWT 失効管理を検討する。 |
| **BE-L6** | テスト | `backend/pom.xml` (L65-69) | 統合テストが H2 のみで実行されており、PostgreSQL 固有の FK 連鎖・`BYTEA`/`JSONB` 挙動の検証が手薄。 | Testcontainers（PostgreSQL 18）を用いた統合テストプロファイルを追加する。 |

---

## 2. フロントエンド (`frontend/`) レビュー結果

### 2.1 良い点

1. **Markdown サニタイズの一貫性と安全性（`MarkdownRenderer.java`）**:
   - CommonMark + Jsoup の `Safelist.none()` ベース許可リストを採用し、詳細画面描画とプレビュー API で同一サービスを共有。外部ドメイン画像・危険スキーム（`javascript:` / `data:` / `//`）の遮断と `rel="noopener noreferrer"` 自動付与が徹底されている。
2. **DOM 操作における XSS 対策の徹底**:
   - `gantt-chart.js`、`calendar/index.html`、`issues/bulk-form.html` 等で `createElement` + `textContent` を基本とし、`</` の `<\/` エスケープも実施。
3. **CSRF 保護の標準適用**:
   - セッションベース CSRF 保護と Thymeleaf `th:action` 自動埋め込み、Ajax 向け `<meta name="_csrf">` ヘッダ付与が整合している。
4. **CSV インジェクション対策と添付中継の `nosniff` 付与**:
   - `IssueCsvCodec` で RFC 4180 準拠・厳格 UTF-8 デコード・数式インジェクション無害化を実装。
5. **UX・レースコンディション配慮**:
   - `markdown-preview.js` のリクエスト連番破棄、`AdminUserController` の一時パスワード Flash 属性、`SearchFilterSessionStore` による検索条件保持とエラー時自動クリア。

### 2.2 改善指摘一覧（Frontend）

#### High（優先度高）

| ID | 分類 | 対象箇所 | 問題点 | 改善案 |
| :---: | :--- | :--- | :--- | :--- |
| **FE-H1** | **重大バグ** | `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` (L99, L2073) | `SimpleClientHttpRequestFactory`（内部 `HttpURLConnection`）は HTTP `PATCH` メソッド非対応のため、カンバン移動（`moveKanbanIssueStatus` の `.patch()`）が実機実行時に `ProtocolException: Invalid HTTP method: PATCH` で必ず失敗する。 | Java 21 標準の `JdkClientHttpRequestFactory`（`java.net.http.HttpClient` ベース・`PATCH` 対応）へ切り替える。 |
| **FE-H2** | セキュリティ | `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/AuthController.java` (L65-77, L120-132, L155-165)<br>`frontend/src/main/java/org/parfait/prjmgr/frontend/web/SessionAuthHelper.java` (L24-38) | ログイン・新規登録成功時にセッション ID が再生成されない（セッション固定化攻撃リスク）。またログアウト・401 発生時も `removeAttribute` のみで `session.invalidate()` しておらず、セッション ID や CSRF トークンが残存する。 | ログイン／登録成功時に `HttpServletRequest#changeSessionId()` を実行し、ログアウトおよび 401 時は `session.invalidate()` でセッション自体を破棄する。 |
| **FE-H3** | セキュリティ | `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientLoggingInterceptor.java` (L65-67)<br>`frontend/src/main/resources/application.yml` (L41) | 既定ログレベルが `DEBUG` かつマスク対象が `/api/auth/` と `/reset-password` のみのため、パスワード変更・GitHub PAT・Webhook シークレットが `./logs/frontend.log` へ平文出力される。 | 既定ログレベルを `INFO` に変更し、JSON キー名ベースの汎用マスキングを導入する。 |
| **FE-H4** | バグ / 耐障害性 | `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` (L92-102, L2080-2096)<br>`frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java` (L13-84) | 接続・読取タイムアウトが未設定（無制限）のためバックエンド遅延時にスレッドが枯渇する。また接続拒否・タイムアウト時の `ResourceAccessException` が未捕捉で 500 Whitelabel Error Page が露出する。 | `JdkClientHttpRequestFactory` にタイムアウト（接続 5 秒・読取 30 秒等）を設定し、`execute()` / `executeVoid()` で `ResourceAccessException` を `BackendApiException(503, ...)` へ変換する。 |
| **FE-H5** | バグ / UX | `IssueController.java` (L304 他), `KanbanController.java` (L180, L232), `GanttController.java` (L213), `CalendarController.java` (L247), `ProfileController.java`, `ProjectRepositoryController.java` 他各コントローラ | 各コントローラ内の `catch (BackendApiException)` が `401`（セッション切れ）まで捕捉しており、`FrontendExceptionHandler` によるセッションクリア＆`/login` リダイレクトが動作しない箇所や、401 時に誤って検索条件をクリアする箇所がある。 | `BackendApiClient#toBackendApiException` で `401` を `UnauthorizedSessionException` 等として送出する（または各 `catch` 先頭で `401` を再送出、Ajax は `clear` 後に 401 JSON 返却）よう統一する。 |

#### Medium（優先度中）

| ID | 分類 | 対象箇所 | 問題点 | 改善案 |
| :---: | :--- | :--- | :--- | :--- |
| **FE-M1** | セキュリティ | `frontend/src/main/resources/application.yml` (L4-7, L11-12)<br>`FrontendSecurityConfig.java` (L21-29)<br>`IssueController.java` (L787-832) | Cookie `secure`・Thymeleaf キャッシュの環境変数制御がなく、CSP ヘッダも未設定。添付プレビュー中継が上流 `Content-Type` をそのまま返却している。 | `SESSION_COOKIE_SECURE` / `THYMELEAF_CACHE` を環境変数化し、プレビュー応答へ `Content-Security-Policy: default-src 'none'; sandbox` または安全画像 MIME チェックを追加する。 |
| **FE-M2** | セキュリティ | `GanttController.java` (L268)<br>`CalendarController.java` (L563)<br>`templates/issues/bulk-form.html` (L133-135) | `toSafeJson` の `</` 置換だけでは `<!--` を防げない。また `bulk-form.html` の `BULK_USERS` に `UserDto` 全フィールド（`email`, `admin` 等）が出力されている。 | 共通 `toSafeJson` で `<` → `\u003c`・`>` → `\u003e` へ置換し、`BULK_USERS` は選択肢用の最小フィールドのみ渡す。 |
| **FE-M3** | 性能 | `BackendApiClient.java` (L99, L1184-1198)<br>`RestClientLoggingInterceptor.java` (L43-45) | 添付ダウンロード（最大 10MB）を含む全通信で `BufferingClientHttpRequestFactory` がボディをメモリ複製し、DEBUG 時に UTF-8 文字列化まで行う。 | `/attachments/` やバイナリ Content-Type のボディ読み取り・バッファリングを回避する。 |
| **FE-M4** | バグ / UX | `templates/kanban/index.html` (L196-260)<br>`KanbanController.java` (L216-240) | カンバン D&D にカード単位の送信中ロックがなく連続操作でロールバック不整合が起き得る。401 時の再ログイン誘導がなく、`KanbanController` が `sessionAuthHelper.getTokenOrNull` を再利用していない。 | カード単位の `inFlight` ロック・401 時リログイン誘導を追加し、`getTokenOrNull` に統一する。 |
| **FE-M5** | バグ / UX | `FrontendExceptionHandler.java` (L50-63)<br>`application.yml` (L15-16)<br>`BackendApiClient.java` (L1158) | `application.yml`（12MB）とエラーメッセージ（10MB / 5MB）の上限表現が不整合。`MediaType.parseMediaType` で不正 Content-Type 時に `InvalidMediaTypeException`（500）になり得る。 | 上限値表現を一元化し、`MediaType.parseMediaType` 失敗時は `APPLICATION_OCTET_STREAM` へフォールバックする。 |
| **FE-M6** | 設計 / 保守性 | `BackendApiClient.java` (2,132 行)<br>`IssueController.java` (1,590 行)<br>フィルタ解析重複（`Issue` / `Gantt` / `Calendar` / `Kanban` 各 Controller） | `BackendApiClient` と `IssueController` が過度に肥大化し、ステータス／統合担当者フィルタ解析ロジックが 4 コントローラに重複している。 | ドメイン別 API クライアント・サブコントローラへの分割、および `IssueFilterParser` 共通クラス抽出を実施する。 |

#### Low（優先度低）

| ID | 分類 | 対象箇所 | 問題点 | 改善案 |
| :---: | :--- | :--- | :--- | :--- |
| **FE-L1** | エッジケース | `CalendarController.java` (L115-121, L224-245) | 週表示でリセット（`?reset=1&view=week`）した直後のリダイレクト先で `view` が即座に再保存される。 | リセット時は `redirect:/calendar` とするか、`view` 単独指定時の保存ポリシーを見直す。 |
| **FE-L2** | バグ / 堅牢性 | `templates/issues/bulk-form.html` (L138-156)<br>`IssueController.java` (L852-855) | `bulk-form.html` の親チケット検索に数値チェック・レース対策がなく、`/issues/{id}/summary` の `Map.of` が null 値で NPE になり得る。 | 親検索 JS を共通化し、応答を専用 record DTO に変更する。 |
| **FE-L3** | 保守性 | `templates/issues/form.html` (L177-452)<br>`templates/issues/bulk-form.html` (L132-415) | テンプレート変数展開のインライン `<script>` が重複し、`'新規'`/`'却下'`/`'完了'` の日本語表示名がハードコードされている。 | 共通処理を `static/js/` へ外部ファイル化し、ステータス判定を `data-is-closed` 等の属性ベースへ変更する。 |

---

## 3. 推奨修正ロードマップ

1. **最優先（実機致命バグ＋耐障害性）**: **FE-H1 / FE-H4**（`JdkClientHttpRequestFactory` 移行＋タイムアウト設定＋`ResourceAccessException` 捕捉）
2. **セキュリティ緊急対応**: **BE-H1 / FE-H3**（ログレベル既定 `INFO`＋汎用機密マスク）、**BE-H2**（工数 API 権限・プロジェクト整合チェック）、**FE-H2**（セッション固定化対策＋`session.invalidate()`）、**BE-H4**（`webhookPath` 露出制限）、**BE-H5 / FE-H5**（削除済みユーザー・401 処理の正常化）
3. **品質・性能・堅牢性強化**: **BE-H3**（鍵分離・本番 fail-fast）、**BE-M1**（`default_batch_fetch_size` 等による N+1 軽減）、**BE-M2**（2 段以上循環参照防止）、**BE-M3**（`GlobalExceptionHandler` 拡充）、**BE-M4**（最後の管理者保護）
4. **中長期リファクタリング**: **BE-M8 / FE-M6**（巨大サービス・コントローラ・API クライアントの分割と共通ロジック抽出）
