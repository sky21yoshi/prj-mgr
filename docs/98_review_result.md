# コードレビュー結果（観点別まとめ）

- **対象システム**: `prj-mgr`（`backend/`・`frontend/`・`DDL/`）
- **レビュー実施日**: 2026-12-25
- **対象範囲**: 最新コードベース全体（`030` コメント編集・削除、`031` プロジェクト Wiki、`032` 工数集計・予実レポート、`033` ニュース＋マイページ連携、`034` 6 種別横断検索を含む）
- **レビュー観点**:
  1. セキュリティ
  2. バグ・エッジケース・データ整合性
  3. パフォーマンス
  4. 設計・保守性

---

## 全体総評

`backend` / `frontend` とも、Spring Boot + JPA + Thymeleaf の責務分離、AES-256-GCM 暗号化・定数時間署名検証、CommonMark + Jsoup による許可リストサニタイズ、HTML エスケープ先行の検索ハイライト、CSV 数式インジェクション対策、Checkstyle / Spotless / `-Werror` / SpotBugs 整備、および Backend 108 件・Frontend 118 件の自動テストなど、開発基盤の品質は高い水準にある。

一方で、**実機操作で確実に不具合となる Frontend バグ**（HTTP `PATCH` 非対応によるカンバン移動失敗、6 コントローラでの `currentUser` 欠落によるヘッダー未ログイン表示、`news/form.html` の Markdown プレビュー JSON キー不一致、`time-entries/report.html` の `includeClosed` チェックボックス常時 `false` 化）、**セキュリティ上の重大リスク**（既定 `DEBUG` ログでのパスワード・GitHub PAT 平文出力、工数 API の IDOR／非公開チケット題名漏洩、セッション固定化対策欠如、`UriComponentsBuilder.toUriString()` によるクエリ注入＆500 クラッシュ）、および **大規模データ時の顕著な N+1・全件ロード**（チケット一括編集の最大 500 回直列 API 呼び出し、予実比較レポート・横断検索・ニュース一覧の大量 N+1）など、優先的に解消すべき **High 指摘が計 18 件** 検出された。

### 観点別・重要度別サマリー

| 観点 | High | Medium | Low | 合計 |
| :--- | :---: | :---: | :---: | :---: |
| **1. セキュリティ** | 6 | 5 | 3 | 14 |
| **2. バグ・エッジケース・データ整合性** | 7 | 9 | 3 | 19 |
| **3. パフォーマンス** | 5 | 3 | 0 | 8 |
| **4. 設計・保守性** | 0 | 5 | 1 | 6 |
| **合計** | **18** | **22** | **7** | **47** |

---

## 1. セキュリティ

### 1.1 High（優先度高）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **SEC-H1** | BE / FE | `backend/.../config/HttpLoggingFilter.java:38-40,95-106`<br>`backend/src/main/resources/application.yml:45-46`<br>`frontend/.../client/RestClientLoggingInterceptor.java:62-64`<br>`frontend/src/main/resources/application.yml:41-42` | 両モジュールとも既定ログレベルが `DEBUG` かつマスク対象が `/api/auth/` と `/reset-password` のみに限定されている。そのため `PUT /api/users/me/password`（平文パスワード）や `PUT /api/projects/{id}/repository`（GitHub PAT・Webhook シークレット）のボディが `./logs/backend.log`・`./logs/frontend.log` へ平文出力される。 | 既定ログレベルを `INFO` に変更し、`DEBUG` は開発プロファイル限定とする。さらに URL パス判定に加え、JSON キー名（`password`, `currentPassword`, `newPassword`, `confirmPassword`, `accessToken`, `webhookSecret`, `token`, `secret` 等）ベースの汎用マスキングを導入する。 |
| **SEC-H2** | BE | `backend/.../service/TimeEntryService.java:108-193`<br>`backend/.../dto/TimeEntryResponse.java:25-39` | ① `applyFields` で `issueId` が指定 `projectId` に属するか・閲覧権限があるかを未検証のため、任意プロジェクトの `TIME_LOG` 権限者が非公開チケット ID を指定すると登録が通り、`TimeEntryResponse.issueSubject` 経由で**非公開チケットの題名を窃取できる**。<br>② `updateTimeEntry` で本人更新時に変更先 `request.projectId()` の `TIME_LOG` 権限チェックが欠落しており、任意非公開プロジェクトへの工数移動・プロジェクト名取得が可能。 | ① `applyFields` で `issue.getProject().getId().equals(project.getId())` を必須検証し、不一致時は 400（または存在秘匿のため 404）を送出する。<br>② `updateTimeEntry` で変更先プロジェクトの `TIME_LOG` 権限（他者記録更新時は元・先双方の `PROJECT_MANAGE` 権限）を必ず検証する。 |
| **SEC-H3** | FE | `frontend/.../config/FrontendSecurityConfig.java:22-27`<br>`frontend/.../controller/AuthController.java:63-77,115-133,155-165`<br>`frontend/.../web/SessionAuthHelper.java:24-38` | `FrontendSecurityConfig` が `.formLogin(disable)` + `.anyRequest().permitAll()` のため Spring Security のセッション固定化保護が働かず、`AuthController.login` / `register` でもセッション ID を再生成していない。また `logout`・401 発生時も属性削除のみで `session.invalidate()` を呼んでいない。 | ログイン／新規登録成功時に `HttpServletRequest#changeSessionId()`（または旧セッション `invalidate()` 後の再生成）を実行する。ログアウト・401 時は `session.invalidate()` でセッション自体を破棄する。 |
| **SEC-H4** | FE | `frontend/.../client/BackendApiClient.java:911-925,1026-1036,1105-1120` ほか計 9 箇所（`262-271,1074-1079,1207-1212,1248-1253,1609-1614,1635-1640`） | `UriComponentsBuilder.fromPath(...).queryParam(...).toUriString()` を `restClient.get().uri(String)` に渡している。`toUriString()` は `&` や `{` `}` をエンコードしないため、検索欄に `foo&size=9999` を入力すると**クエリパラメータ注入（HTTP Parameter Pollution）**が発生し、`{test}` を入力すると URI テンプレート展開失敗で **500 クラッシュ**する。 | `getCalendar` や `globalSearch` と同様に、すべて `.uri(uriBuilder -> ... .build())` 形式（または `URI` オブジェクト渡し）へ統一する。 |
| **SEC-H5** | BE | `backend/.../service/ProjectRepositoryService.java:78-87`<br>`backend/.../dto/ProjectRepositoryResponse.java:46` | `getRepository` が閲覧権限（`requireProjectView`）のみで応答しており、公開プロジェクトであれば非メンバーや閲覧専用ユーザーへも管理用の `webhookPath`（`webhookToken`）が露出する。 | `PROJECT_MANAGE` 権限を持たないユーザー向けには `webhookPath`（および必要に応じ `lastWebhookMessage`）を `null` マスクするか、参照 API 自体を `PROJECT_MANAGE` 限定とする。 |
| **SEC-H6** | BE | `backend/src/main/resources/application.yml:30-35`<br>`backend/.../security/JwtTokenProvider.java:38-45`<br>`backend/.../service/SecretCryptoService.java:41-47,147-154` | `app.jwt.secret` にソース上の既定値があり、`app.crypto.secret` 未設定時は JWT 鍵へフォールバックする。本番環境での環境変数設定漏れ時に既知鍵で起動でき、JWT 鍵と暗号化鍵（GitHub PAT / Webhook シークレット用）の共有によりローテーション耐性も損なわれる。 | 非 `dev`/`test` プロファイルでは未設定・既定値・32 バイト未満の鍵を起動時 fail-fast で拒否する。JWT 鍵と暗号化鍵は独立必須とし、導出には用途ラベル付き HKDF 等を用いる。 |

### 1.2 Medium（優先度中）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **SEC-M1** | BE | `backend/.../service/IssueBulkCsvService.java:606-613,626-636,788-796` | CSV インポート（`UPSERT`）で権限のない非公開プロジェクトのチケット ID を指定した際、エラーメッセージに**非公開プロジェクトの識別子**が含まれて漏洩する。また存在エラーと権限エラーが区別されており、非公開リソースの存在列挙が可能。 | 閲覧権限のないプロジェクト・チケットについては識別子をメッセージに含めず、「対象が存在しないか操作権限がありません」等の統一メッセージとする。 |
| **SEC-M2** | BE | `backend/.../service/ProjectService.java:107-118,141-155,356-360` | プロジェクト作成・更新時の `request.parentId()` 設定に親プロジェクトの閲覧／管理権限チェックがなく、一般ユーザーが非公開プロジェクトを親に指定したり存在を判定できる（IDOR）。 | `parentId != null` の場合、親プロジェクトに対する `requireProjectView`（または `PROJECT_MANAGE`）検証を追加する。 |
| **SEC-M3** | BE | `backend/.../service/IssueService.java:810-816` | `findRelations` が起点チケットの閲覧権限のみチェックし、関連先チケットが非公開プロジェクトに属しているかをフィルタせず全件返却している。 | `isSystemAdmin` / `findMemberProjectIds` を解決し、相手側チケットのプロジェクトを閲覧可能な関連のみ返却する。 |
| **SEC-M4** | BE | `backend/.../service/IssueService.java:363-372`<br>`backend/.../service/NewsService.java:144-150` | `GlobalSearchService` では実装済みの LIKE ワイルドカード（`\`, `%`, `_`）エスケープが、`IssueService` と `NewsService` のキーワード検索では未実装のまま `cb.like(...)` へ渡されている。 | 共通の LIKE エスケープユーティリティを作成し、`IssueService`・`NewsService`・`GlobalSearchService` で統一適用する。 |
| **SEC-M5** | FE | `frontend/src/main/resources/application.yml:4-7` | セッション Cookie の `secure` 属性および `server.servlet.session.timeout` が未設定（HTTPS 本番環境での Cookie 保護およびアイドルタイムアウト制御が不十分）。 | `secure: ${SESSION_COOKIE_SECURE:false}`（本番は `true`）および JWT 期限と整合した `server.servlet.session.timeout` を設定する。 |

### 1.3 Low（優先度低）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **SEC-L1** | BE | `backend/.../service/UserService.java:295-305,363-377`<br>`backend/.../security/JwtTokenProvider.java:53-119` | パスワード変更・管理者初期化後も既存 JWT が最長 24 時間有効のまま残存する。 | `users` に `token_version`（または `password_changed_at`）を追加し、パスワード変更時にインクリメントして JWT 検証時に照合する。 |
| **SEC-L2** | BE | `backend/.../service/IssueAttachmentService.java:108-159,274-284` | 添付ファイル検証が拡張子ベースのみで、実バイナリのマジックバイト未検証。 | 特に `inline` プレビュー対象（PNG/JPEG/GIF/WebP/PDF）について先頭マジックバイト検証を追加する。 |
| **SEC-L3** | FE | `frontend/.../templates/issues/detail.html:206`<br>`frontend/.../templates/projects/repository.html:132`<br>`frontend/.../controller/CalendarController.java:567`<br>`frontend/.../controller/GanttController.java:267` | コミット外部リンク `c.htmlUrl` のフロント側スキーム検証（`http://` / `https://` 限定）が未実装。また `toSafeJson` の `</` 置換だけでは `<!--` による script-escaped state 遷移を防げない。 | `c.htmlUrl` は安全スキーム判定ヘルパー経由で出力し、`toSafeJson` は `<` → `\u003c`、`>` → `\u003e` へ置換する。 |

> **補足（XSS / CSRF / オープンリダイレクト監査結果）**: 全テンプレートの `th:utext` 13 箇所（Markdown 描画 6 箇所・検索ハイライト 7 箇所）はいずれも `MarkdownRenderer`（Jsoup 許可リスト）または `SearchHighlightHelper`（HTML エスケープ先行）を通過しており安全。全 `redirect:` にオープンリダイレクトはなく、CSRF 保護もフォーム・Ajax 双方で有効であることを確認済み。

---

## 2. バグ・エッジケース・データ整合性

### 2.1 High（優先度高）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **BUG-H1** | FE | `frontend/.../client/BackendApiClient.java:109-111,2112-2122`<br>`frontend/.../controller/KanbanController.java:234-235` | `SimpleClientHttpRequestFactory`（`HttpURLConnection` ベース）は HTTP `PATCH` 非対応のため、**カンバン移動（`restClient.patch()`）が実機実行時に `ProtocolException: Invalid HTTP method: PATCH` で必ず 500 失敗する**。さらに接続／読取タイムアウトも未設定でスレッド枯渇リスクがある。 | Java 21 標準の `JdkClientHttpRequestFactory` へ切り替え、`connectTimeout`（例: 5 秒）および `readTimeout`（例: 30 秒）を設定する。 |
| **BUG-H2** | FE | `frontend/.../templates/fragments/layout.html:15-42`<br>`WikiController.java` / `NewsController.java` / `TimeReportController.java` / `GlobalSearchController.java` / `ActivityController.java` / `RoadmapController.java` | 共通ヘッダーは `${currentUser != null}` でログイン状態・ナビゲーション・横断検索バー・ログアウトボタンを制御しているが、上記 6 コントローラでは `model.addAttribute("currentUser", ...)` を一切設定していない（グローバル注入の `@ControllerAdvice` も未実装）。結果、**ログイン中でもこれら全 12 画面でヘッダーが未ログイン表示（「ログイン」ボタンのみ）になる**。 | `@ControllerAdvice`（`FrontendExceptionHandler` または専用クラス）に `@ModelAttribute("currentUser")` を追加し、全画面へ `sessionAuthHelper.getCurrentUser(session)` を自動注入する。 |
| **BUG-H3** | FE | `frontend/src/main/resources/templates/news/form.html:112-116`<br>`frontend/.../dto/MarkdownPreviewDtos.java:12`<br>`frontend/.../controller/MarkdownPreviewController.java:49` | ニュース作成／編集フォームのインライン JS が `JSON.stringify({ markdown: textarea.value })` を送信しているが、`MarkdownPreviewRequest` のフィールド名は `text` である。そのため `request.text()` が常に `null` となり、**ニュースの Markdown プレビューが常に空（「プレビューする内容がありません。」）になる**。 | `news/form.html` の独自インライン `<script>` を削除し、チケット・Wiki と同じ共通 `static/js/markdown-preview.js`（`data-markdown-editor` 属性）を利用する。 |
| **BUG-H4** | FE | `frontend/src/main/resources/templates/time-entries/report.html:202-203`<br>`frontend/.../controller/TimeReportController.java:81,116` | 「クローズ済みを含む」チェックボックスの直前に `<input type="hidden" name="includeClosed" value="false">` があるため、チェック ON で GET 送信すると `includeClosed=false&includeClosed=true` となり、Spring MVC の `@RequestParam Boolean includeClosed` が先頭の `false` にバインドされ、**チェック ON にできない**。 | `<select name="includeClosed">` 方式（`kanban/index.html` と同様）へ変更するか、`List<Boolean>` 受取または送信フラグによる判定へ修正する。 |
| **BUG-H5** | BE | `backend/.../security/JwtAuthenticationFilter.java:52-63` | DB から削除済み／ユーザー名変更済みユーザーの有効 JWT が届くと `userDetailsService.loadUserByUsername` が `UsernameNotFoundException` を送出し、未捕捉のまま **401 ではなく 500 エラー** になる。 | `try-catch (UsernameNotFoundException)` で捕捉し、認証コンテキストを設定せず後続フィルタチェーンへ委ねる。 |
| **BUG-H6** | BE | `backend/.../entity/WikiPage.java:43-44`<br>`backend/.../service/WikiService.java:186-225,325-351`<br>`backend/.../entity/Issue.java:19-97` | `WikiPage.version` に `@Version` がなく事前 `if` 比較のみのため、同時更新時に双方通過して `wiki_page_revisions` 一意制約違反（500 エラー）が発生する。また `WikiService.restoreRevision` は版番号競合を未検証。`Issue` にも `@Version` がなく同時編集でロストアップデートが起こる。 | `WikiPage.version`（および `Issue`）に JPA `@Version` を導入し、`restoreRevision` にも版番号検証を追加、`GlobalExceptionHandler` で `ObjectOptimisticLockingFailureException` を 409 Conflict へ変換する。 |
| **BUG-H7** | BE | `backend/.../exception/GlobalExceptionHandler.java:18-127`<br>`backend/src/main/resources/application.yml:10-11` | `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `DataIntegrityViolationException`, `ObjectOptimisticLockingFailureException`, `PropertyReferenceException`（不正 `sort` 指定）および汎用 `Exception` のハンドラが欠落しており、400/409 であるべきケースが 500 や非統一形式になる。また `handleMaxUploadSize`（10MB）と `application.yml`（12MB）の上限表記が不一致。 | 不足している例外ハンドラを一式追加して共通 `ErrorResponse` で適切な 400 / 409 / 500 を返却し、アップロード上限表記も統一する。 |

### 2.2 Medium（優先度中）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **BUG-M1** | FE | `FrontendExceptionHandler.java:73-83` および `IssueController` / `NewsController` / `WikiController` / `KanbanController` / `GanttController` / `CalendarController` / `GlobalSearchController` 等 16 コントローラ | 各コントローラ内の `catch (BackendApiException ex)` が `401`（セッション切れ）まで捕捉してしまい、`FrontendExceptionHandler` の自動ログアウト＆`/login` リダイレクトが動作しない。Ajax エンドポイント（`getIssueSummary`, `moveIssueStatus`）も 401 時にセッションを破棄していない。 | `BackendApiClient` で 401 を専用例外（`UnauthorizedSessionException` 等）へ変換して業務エラーの `catch` で誤捕捉されない設計にする（Ajax は 401 JSON 返却前にセッション破棄）。 |
| **BUG-M2** | FE | `frontend/.../client/BackendApiClient.java:2728-2745`<br>`frontend/.../web/FrontendExceptionHandler.java:71-83` | バックエンド停止・接続拒否・タイムアウト時の `ResourceAccessException` が未捕捉で 500 Whitelabel Error Page が露出する。 | `BackendApiClient.execute` / `executeVoid` で `ResourceAccessException` を `BackendApiException(503, ...)` へ変換する（または `FrontendExceptionHandler` で捕捉）。 |
| **BUG-M3** | FE | `frontend/.../templates/search/index.html:133`<br>`frontend/.../templates/issues/detail.html:222,248` | 横断検索のチケットコメント遷移先が `/issues/{id}#journal-{journalId}` であるのに対し、`issues/detail.html` には `id="journal-body-{id}"` しかなくアンカースクロールが機能しない。 | `issues/detail.html:222` のコメントコンテナに `th:id="'journal-' + ${j.id}"` を付与する。 |
| **BUG-M4** | FE | `frontend/.../controller/WikiController.java:117-130,191-208` | Wiki ページ作成・編集エラー時（特に 409 編集競合やタイトル重複時）に `redirect:` しているため、入力中の長文本文・タイトル・変更コメントが全消失する。 | `NewsController` と同様にリダイレクトせず入力値を `Model` に保持したまま `wiki/form` を再描画する。 |
| **BUG-M5** | FE | `frontend/.../controller/TimeReportController.java:141-154`<br>`frontend/.../templates/time-entries/report.html:23-29,50-101,178-206` | 工数レポートの `summary` タブと `budget` タブが同一キー `SCREEN_TIME_REPORT` を共有しているため、片方のタブで「適用」すると他方タブの保存済み条件がすべて消去される。 | タブごとにセッション保存キーを分離するか、未送信タブ側の保存値をマージして保存する。 |
| **BUG-M6** | BE | `backend/.../service/IssueService.java:511-513`<br>`backend/.../service/IssueBulkCsvService.java:785-787`<br>`backend/.../service/ProjectService.java:149-151` | 親子関係の検証が自己参照（`parentId.equals(id)`）のみであり、2 段以上の循環参照（A→B→A）を登録できてしまう。 | `WikiService.validateNoCycle` と同様に祖先チェーンを辿る循環検知ロジックを 3 サービスへ追加する。 |
| **BUG-M7** | BE | `backend/.../service/UserService.java:328-340` | 唯一のシステム管理者が自己降格（`admin=false`）でき、システム管理者が 0 名になる永久ロックアウトが発生し得る。 | 有効なシステム管理者数（`countByAdminTrueAndActiveTrue()`）が 1 以下の場合は自己降格を拒否する。 |
| **BUG-M8** | BE | `backend/.../service/RoadmapService.java:241-243` | ロードマップの予定工数集計が子を持つ親チケットの `estimatedHours` を除外していないため、`IssueRollupService` による合算値と子チケット値が二重計上され、`overBudget` 判定も誤る（`TimeReportService` では除外済み）。 | `issueRepository.findParentIdsWithChildren(...)` を用いて、予定工数合算はリーフチケットのみを対象とする。 |
| **BUG-M9** | BE | `IssueRequest.java:29` / `TimeEntryRequest.java:16` / `IssueTemplateService.java:244-248` / `HolidayService.java:41-44` | `estimatedHours` / `hours` の負値・`NUMERIC(8,2)` 桁あふれ、テンプレート変数展開後 255 文字超過、`HolidayService` の極端な年指定に対する事前バリデーションが不足し 500 DB/日時例外になる。 | `@DecimalMin("0.0")` / `@Digits(integer = 6, fraction = 2)`、`resolvedSubject.length() > 255` チェック、`HolidayService` の年範囲検証（例: `1900〜2100`）を追加する。 |

### 2.3 Low（優先度低）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **BUG-L1** | FE | `frontend/.../service/WikiLinkPreprocessor.java:45-64,89-97,129-131`<br>`frontend/.../service/MarkdownRenderer.java:114` | `WikiLinkPreprocessor` のフェンス長・インラインコード境界判定およびタイトル記号（`*`, `_`, `\`）エスケープが簡易的。また `MarkdownRenderer` が相対パスの Wiki 内部リンクにも `target="_blank"` を付与している。 | CommonMark 準拠の境界判定・エスケープへ強化し、`target="_blank"` は外部 URL（`http://` / `https://`）のみ付与する。 |
| **BUG-L2** | FE | `frontend/.../templates/issues/detail.html:310-324`<br>`frontend/.../web/FrontendExceptionHandler.java:53-62` | チケットコメント編集キャンセル時にプレビュータブ状態が編集タブへ戻らない。また `handleMaxUploadSize` が添付以外の超過を一律「5MB」「`/issues/import`」へハードコードリダイレクトしている。 | キャンセル時に `[data-md-tab="write"]` へ戻し、`handleMaxUploadSize` はパス別分岐＋未知 URI は `/` フォールバックとする。 |
| **BUG-L3** | BE | `AuthService.java:58-77` / `IssueService.java:366,701,1050` / `IssueBulkCsvService.java:511,1245` / `ActivityService.java:536` / `HolidayService.java:120` | 初回管理者登録の `synchronized` は単一 JVM 内のみ有効。また `trim()`・小数フォーマット・`Locale.ROOT` 指定がサービス間で不統一。 | 入力トリム・小数表記・`Locale.ROOT` を統一し、複数インスタンス運用時は PostgreSQL アドバイザリロック等を検討する。 |

---

## 3. パフォーマンス

### 3.1 High（優先度高）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **PERF-H1** | FE | `frontend/.../controller/IssueController.java:81,1611-1620` | チケット一括編集画面（`populateBulkEditModel`）が選択チケット ID ごとに `apiClient.getIssue(token, id)` を直列ループで実行している。一覧最大 500 件選択時に **最大 500 回の直列 HTTP リクエスト**（エラー再表示時にも再実行）が発生する。 | バックエンドに複数 ID 一括取得 API（`POST /api/issues/batch-get` または `GET /api/issues?ids=...`）を追加し、1 回の呼び出しで取得する。 |
| **PERF-H2** | BE | `backend/.../service/TimeReportService.java:119-135,196-267`<br>`backend/.../service/TimeEntryService.java:92-99` | `TimeReportService.getBudgetReport` が **`issueRepository.findAll()` で DB 内の全チケットを無条件ロード**したうえで LAZY 関連（`project`, `tracker`, `status`, `version`）をループ参照して大量 N+1 を発生させている。さらに `getBudgetReport` / `getSummary` / `TimeEntryService.summarizeTimeEntries` のいずれも全 `TimeEntry` をメモリロードして集計している。 | `WHERE i.project.id IN :projectIds` + `JOIN FETCH` 付きクエリへ置換し、工数合計・件数は SQL の `GROUP BY` / `SUM` / `COUNT` で直接集計する。 |
| **PERF-H3** | BE | `backend/.../service/GlobalSearchService.java:180-273,421-511` | 横断検索で 6 種別最大各 200 件（計最大 1,200 件）を `Specification` で取得後、LAZY 関連（`project`, `author`, `updatedBy`, `user`, `issue`, `repository`, `news`）を DTO 変換で参照するため**数百〜数千回の N+1 クエリ**が発生する。また 6 テーブルの `TEXT` に対する `LIKE '%...%'` 全表走査が走る。 | 各 `Specification` 内で `query.getResultType() != Long.class` ガード付き `root.fetch(...)`（または `@EntityGraph`）を適用する。中長期では PostgreSQL `pg_trgm` GIN インデックスまたは `tsvector` を検討する。 |
| **PERF-H4** | BE | `backend/.../service/NewsService.java:154-164,185-195,491-513`<br>`backend/.../service/WikiService.java:95-115,408-431`<br>`backend/.../dto/WikiPageListItemResponse.java:20-30` | ① `NewsService.listNews` が 1 行ごとに `canEditNews` / `canDeleteNews` 経由で `hasProjectPermission` を最大 3 回呼ぶため、非管理者では 100 件取得時に**最大 600 クエリ**＋ `project`/`author` の N+1 が発生する（`getPermissions` も同様）。<br>② `WikiService.listPages` が一覧画面のためだけに全ページの巨大 `content` 列をロードし、`updatedBy` で N+1 を起こしている。 | ① `NewsService` は `KanbanService.findEditableProjectIds` と同様に所属メンバー情報を 1 クエリで取得し O(1) 判定化する。<br>② `WikiPageRepository` に `content` 除外・`updatedBy` `JOIN` 済みの一覧 DTO プロジェクションを追加し、検索も DB 側へ委譲する。 |
| **PERF-H5** | BE / FE | `backend/.../config/HttpLoggingFilter.java:53-77,90-106`<br>`frontend/.../client/RestClientLoggingInterceptor.java:38-41,66-70`<br>`backend/.../repository/IssueAttachmentRepository.java:36`<br>`backend/.../service/IssueService.java:662-663` | ① 既定 DEBUG ログで最大 10MB の添付バイナリ応答まで全量キャッシュ・UTF-8 文字列化・正規表現置換している。<br>② `IssueAttachmentRepository.deleteByIssueId` が派生削除メソッドのため、チケット削除時に添付ファイル全件（最大 20 件 × 10MB = 200MB）の `byte[]` をヒープへ SELECT ロードしてから 1 件ずつ削除している（`WikiPageRevisionRepository`, `NewsCommentRepository`, `IssueJournalRepository` の派生削除も同様）。 | ① バイナリ系パス（`/download`, `/export`）およびテキスト/JSON 以外の `Content-Type` はキャッシュ・文字列化をスキップする。<br>② 一括削除を `@Modifying @Query("DELETE FROM ...")` の単一バルク DELETE へ変更する。 |

### 3.2 Medium（優先度中）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **PERF-M1** | FE | `HomeController.java:47-69` (6回) / `IssueController.java:700-729` (7回) / `TimeReportController.java:123-139` / `AdminHolidayController.java:83-84` / `WikiController.java:136-138,304-305` | 1 画面表示で 5〜7 回の直列 Backend API 呼び出しが発生。特に `TimeReportController` は**非アクティブなタブの重い集計 API も毎回両方実行**しており、`AdminHolidayController` は祝日一覧を二重取得、`WikiController.export` はタイトル取得のためだけに本文付き `getWikiPage` を追加呼び出ししている。 | `TimeReportController` はアクティブタブのみ取得、`AdminHolidayController` は 1 回取得でメモリ絞り込み、`WikiController.export` は `Content-Disposition` 中継で 1 回化。`getMasters` は短期キャッシュ、独立 API は Virtual Threads 並列化または集約 API 化を検討する。 |
| **PERF-M2** | BE | `DDL/01_create_tables.sql:78-84,144-175,198-211,217-232` | 頻出クエリに対する複合・単一インデックスが不足：`project_members (user_id)`、`time_entries (project_id, spent_on)` / `(created_at DESC)`、`issues (project_id, created_at DESC)` / `(updated_at DESC)` / `(version_id)` / `(start_date)` / `(due_date)`、`issue_journals (created_at DESC)`、`issue_watchers (user_id)`、`user_group_members (user_id)`。 | これらを追加する冪等マイグレーション SQL（`DDL/12_add_performance_indexes.sql` 等）を作成する。 |
| **PERF-M3** | BE | `IssueService.java:256,261` / `IssueController.java:81` / `TimeEntryController.java:53` / `IssueBulkCsvService.java:599,788,944,1026` / `MyPageService.java:154-164` | `IssueService.searchIssues` での LAZY 関連 N+1、`IssueController`/`TimeEntryController` の `Pageable` サイズ上限未制御（最大 2000 件要求可）、`IssueBulkCsvService` の最大 500 行ループ内個別クエリ、`MyPageService` の全件ロード後上位 10 件切り出し。 | `hibernate.default_batch_fetch_size: 50` 設定および `@EntityGraph` 適用、`Pageable` 上限（例: 100）と許可ソート列の制約、一括処理での `findAllById` / `findParentIdsWithChildren` バッチ化を実施する。 |

---

## 4. 設計・保守性

### 4.1 Medium（優先度中）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **ARCH-M1** | FE | `BackendApiClient.java` (2,778 行)<br>`IssueController.java` (1,647 行)<br>`ApiDtos.java` (1,318 行) | 全ドメインの API 呼び出し・チケット関連 10 超の責務・全 DTO レコードが 3 ファイルへ集中し、肥大化・変更競合・可読性低下を招いている。 | 共通 `RestClientExecutor` を抽出してドメイン別 API クライアントへ分割し、`IssueController`（添付／一括／CSV／コメント分離）および `ApiDtos`（パッケージ分割）も段階的に分割する。 |
| **ARCH-M2** | BE | `IssueService.java` (1,096 行)<br>`IssueBulkCsvService.java` (1,266 行)<br>`GitHubWebhookService.java:286-295`<br>`IssueRollupService.java:236-242` | `IssueService` と `IssueBulkCsvService` が肥大化し、履歴差分記録ロジックが 4 クラスに重複（小数表記も乖離）。`IssueBulkCsvService.hasProjectPermission` も既存 `AuthorizationService` を使わず独自再実装している。 | 履歴差分記録を共通コンポーネント（`IssueJournalRecorder`）へ集約し、既存 `AuthorizationService.hasProjectPermission` を再利用、両巨大サービスを責務単位へ分割する。 |
| **ARCH-M3** | BE | `ProjectService.java:68-76` / `ActivityService.java:380-402` / `GlobalSearchService.java:557-579` / `TimeReportService.java:324-345` / `CalendarService.java:295-303` | 閲覧可能プロジェクト ID 解決ロジックが 5 サービスに重複し、いずれも `projectRepository.findAll()` で全件メモリロードしている。 | `AuthorizationService` と `ProjectRepository` 専用クエリ（`WHERE p.publicProject = true OR p.id IN :memberIds`）へ一元化する。 |
| **ARCH-M4** | FE | `SearchFilterSessionStore` 利用 12 コントローラ<br>統合担当者／ステータス解析 4 コントローラ（`Issue`, `Calendar`, `Gantt`, `Kanban`） | セッション保存・復元・リセットのボイラープレートが 12 箇所に重複し、一部（`NewsController`, `GlobalSearchController`）は API エラー前保存になっている。統合担当者／ステータス解析も 4 箇所に重複。 | `FilterSessionResolver` 共通ヘルパー（API 成功時のみ保存・復元エラー時クリアに統一）および `IssueFilterParser` 共通クラスを抽出する。 |
| **ARCH-M5** | FE | 全 35 テンプレート（インライン `style` 計 415 箇所、インライン `onclick`/`onsubmit` 計 33 箇所、インライン `<script>` 8 画面） | 共通レイアウトや色コードが HTML に散在し保守性を低下させており、厳格な Content-Security-Policy（`script-src 'self'`）導入の障壁になっている。 | ユーティリティ CSS クラスを `style.css` へ集約し、確認ダイアログは `data-confirm` + 共通イベント委譲へ、インライン `<script>` は `static/js/` へ外出しする。 |

### 4.2 Low（優先度低）

| ID | 対象 | ファイルパス:行番号 | 問題点 | 推奨する修正 |
| :---: | :---: | :--- | :--- | :--- |
| **ARCH-L1** | BE | `IssueRollupService.java:30-33` / `IssueActualDateService.java:23-25` / `GitHubWebhookService.java:49` / `RoadmapService.java:284` / `NewsService.java:286-288,536` / `ActivityService.java:37,250` / `ActivityController.java:34` | `"新規"`/`"進行中"`/`"完了"`/`"却下"` の日本語ステータス名が 4 サービスにハードコードされている。またコメント投稿権限がチケット（`ISSUE_EDIT`）とニュース（閲覧権限のみ）で非対称。`ActivityService`/`ActivityController` の Javadoc に「既存 4 データソース」等の古い記述が残っている。 | `issue_statuses` へ不変のシステムコード列（`NEW`/`IN_PROGRESS`/`COMPLETED`/`REJECTED`）導入を検討し、ニュースコメント権限ポリシーを明文化、古い Javadoc を更新する。 |

---

## 5. 良い点（高く評価できる実装）

### Backend
1. **堅牢な暗号化・定数時間署名検証（`SecretCryptoService`, `JwtTokenProvider`）**: AES-256-GCM（12 バイト `SecureRandom` IV + 128bit タグ）および `MessageDigest.isEqual` による定数時間比較を徹底し、PAT や Webhook シークレットをレスポンスへ返却しない設計。
2. **履歴整形での N+1 回避と非公開親チケット秘匿（`IssueJournalFormatterService`）**: 参照 ID を事前一括収集し、非公開プロジェクトの親チケット題名を適切にマスク。
3. **`open-in-view: false` と局所最適化（`KanbanService`, `ActivityService`, `IssueAttachmentRepository`）**: `findParentIdsWithChildren`・`findEditableProjectIds` による O(1) 判定、`JOIN FETCH`、添付一覧のバイナリ列除外プロジェクションを実装。
4. **DoS・リソース枯渇・外部障害への防御（`WikiDiffService`, `RestClientGitHubApiClient`, `GlobalSearchService`）**: DP セル数上限（`4,000,000`）による OOM 回避、GitHub API タイムアウト＆レート制限分類、横断検索の LIKE エスケープ・語数／件数上限を完備。
5. **`Clock` 注入による高いテスタビリティ**: 日付依存サービス群が `Clock` 注入コンストラクタを備え、JST 日付境界の自動テストが安定動作。

### Frontend
1. **多段防御の Markdown サニタイズ（`MarkdownRenderer`）**: `Safelist.none()` ベースの許可リスト＋外部ドメイン画像遮断＋危険スキーム除去＋チェックボックス `disabled` 固定を詳細・プレビュー間で共有。
2. **XSS 安全な検索ハイライト（`SearchHighlightHelper`）**: 長い語優先マッチ＋全箇所 `HtmlUtils.htmlEscape` 後の `<mark>` 付与で XSS リスクゼロ。
3. **CSV 数式インジェクション対策（`IssueCsvCodec`, `TimeReportCsvExporter`）**: UTF-8 BOM・RFC 4180 準拠に加え、危険先頭記号への `'` エスケープを一貫実装。
4. **原子的二重送信防止（`IssueController` 一括起票）**: `WebUtils.getSessionMutex` + 上限 10 件 `LinkedHashSet` のワンタイムトークン消費で複数タブ併用と連打防止を両立。
5. **DOM API ベースの安全な JS（`calendar/index.html`, `gantt-chart.js`, `markdown-preview.js`）**: `createElement` + `textContent` の徹底とリクエスト連番による非同期レースコンディション防止。

---

## 6. 推奨修正ロードマップ

1. **Step 1 — 即効性の高い実機バグ修正（最優先・影響大・修正小）**:
   - **BUG-H1**（`JdkClientHttpRequestFactory` 移行＋タイムアウト設定）＋ **BUG-M2**（`ResourceAccessException` 捕捉）
   - **BUG-H2**（`@ControllerAdvice` で `currentUser` 自動注入 → 全 12 画面のヘッダー即復旧）
   - **BUG-H3**（`news/form.html` を共通 `markdown-preview.js` へ置換）
   - **BUG-H4**（`time-entries/report.html` の `includeClosed` 修正）
   - **BUG-M3**（`issues/detail.html` へ `id="journal-${j.id}"` 付与）
   - **BUG-H5**（`JwtAuthenticationFilter` の `UsernameNotFoundException` 捕捉）
2. **Step 2 — セキュリティ緊急対応**:
   - **SEC-H1**（両モジュールの既定ログレベル `INFO` 化＋汎用機密キーマスク＋ **PERF-H5** バイナリ除外）
   - **SEC-H2**（`TimeEntryService` の `issueId` 所属整合＆移動先プロジェクト権限チェック）
   - **SEC-H3**（`AuthController` の `changeSessionId()`＋`session.invalidate()`）
   - **SEC-H4**（`BackendApiClient` 全 9 箇所の `.uri(uriBuilder -> ...)` 統一）
   - **SEC-H5 / SEC-H6**（`webhookPath` 権限マスク、本番シークレット fail-fast＆鍵分離）
3. **Step 3 — 堅牢性・データ整合性・性能の底上げ**:
   - **BUG-H6 / BUG-H7 / BUG-M1 / BUG-M6 / BUG-M7 / BUG-M8 / BUG-M9**（`@Version` 楽観ロック、`GlobalExceptionHandler` 拡充、401 専用例外化、2 段以上循環参照防止、最後管理者保護、ロードマップ二重計上修正、境界値バリデーション）
   - **PERF-H1〜H5 / PERF-M1〜M3**（一括取得 API、予実レポート／横断検索／ニュース一覧／Wiki 一覧の N+1 解消、バルク DELETE、DB インデックス追加、アクティブタブ限定取得）
4. **Step 4 — 中長期リファクタリング**:
   - **ARCH-M1〜M5 / ARCH-L1**（巨大クラス分割、閲覧可能プロジェクト解決＆履歴差分記録＆フィルタ解析の共通化、テンプレート CSS/JS 外出しによる CSP 導入準備）
