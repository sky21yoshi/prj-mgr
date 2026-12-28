# Bug Assessment: レビュー指摘対応 Step1 即効性の高い実機バグ修正（7 件）

- **Slug**: review-step1-bugfixes
- **Created**: 2026-12-25
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> レビュー指摘対応Step1 即効性の高い実機バグ修正（最優先・影響大・修正小）:
>
> - BUG-H1（JdkClientHttpRequestFactory 移行＋タイムアウト設定）＋ BUG-M2（ResourceAccessException 捕捉）
> - BUG-H2（@ControllerAdvice で currentUser 自動注入 → 全 12 画面のヘッダー即復旧）
> - BUG-H3（news/form.html を共通 markdown-preview.js へ置換）
> - BUG-H4（time-entries/report.html の includeClosed 修正）
> - BUG-M3（issues/detail.html へ id="journal-${j.id}" 付与）
> - BUG-H5（JwtAuthenticationFilter の UsernameNotFoundException 捕捉）

出典：`docs/98_review_result.md` の Step 1 改善ロードマップ該当 7 件。

## Symptom

実機利用時に直ちに機能破綻・UX 崩壊・誤った 500 エラーを引き起こす以下 7 件の不具合が発生している。

1. **BUG-H1（カンバン PATCH 失敗＋タイムアウト未設定）**: カンバン画面でチケットを別ステータス列へ移動すると、`SimpleClientHttpRequestFactory`（`HttpURLConnection`）が HTTP `PATCH` メソッドを拒否して `ProtocolException: Invalid HTTP method: PATCH` で失敗する。また接続／読取タイムアウトが未設定のためバックエンド応答遅延時にスレッドが無限待機する。期待動作は HTTP `PATCH` が正常送信され、適切なタイムアウトが適用されること。
2. **BUG-M2（バックエンド通信断時の 500 Whitelabel 画面）**: バックエンド停止・接続拒否・タイムアウト時に発生する `ResourceAccessException` が捕捉されず、利用者に Spring の 500 Whitelabel Error Page がそのまま露出する。期待動作は `BackendApiException`（HTTP 503 相当）等へ変換し、アプリ共通のエラー通知で案内すること。
3. **BUG-H2（6 コントローラ・全 12 画面で未ログインヘッダー表示）**: Wiki・ニュース・工数レポート・横断検索・活動履歴・ロードマップの各画面において、ログイン済みにもかかわらず上部ナビゲーションバーが未ログイン表示（「ログイン」ボタンのみ）になり、他画面リンク・横断検索ボックス・ログアウトボタンが消失する。期待動作は全認証済み画面でログインユーザー情報とナビゲーションが表示されること。
4. **BUG-H3（ニュース作成／編集の Markdown プレビュー常時空表示）**: ニュース投稿／編集画面で「プレビュー」タブを押下しても本文が反映されず、常に空メッセージが表示される。期待動作は入力済み Markdown が `/markdown/preview` で HTML 変換されて表示されること。
5. **BUG-H4（工数予実レポートの「クローズ済みを含む」チェックが有効化不能）**: 工数レポートの予実タブで「クローズ済みを含む」にチェックを入れて「適用」を押下しても、常に `false`（含まない）として処理される。期待動作はチェック状態（含む／含まない）が正しくバックエンド API および検索条件保持に反映されること。
6. **BUG-M3（横断検索のコメントリンクからアンカージャンプ不可）**: 横断検索結果のコメントリンク（`/issues/{id}#journal-{journalId}`）をクリックしても、チケット詳細画面の該当コメント位置へスクロールしない。期待動作は該当コメント要素へ直接ジャンプすること。
7. **BUG-H5（削除／ユーザー名変更済み JWT で 500 エラー）**: 有効な署名・期限を持つ JWT であっても、発行後に該当ユーザーが削除またはユーザー名変更されていた場合、認証フィルタ内で `UsernameNotFoundException` が未捕捉のまま送出され HTTP 500 となる（`permitAll()` エンドポイントでも 500 になる）。期待動作は未認証として処理し、認証必須 API では HTTP 401 を返すこと。

## Reproduction

1. **BUG-H1**: ログイン後 `/kanban` を開き、カードを別ステータス列へドラッグ＆ドロップ（または移動操作）する → フロントエンドが `BackendApiClient#moveKanbanIssueStatus` で `PATCH /api/kanban/issues/{issueId}/status` を発行し、`SimpleClientHttpRequestFactory` 上で `ProtocolException` により失敗する。
2. **BUG-M2**: バックエンドプロセスを停止した状態でログイン済みフロントエンド画面（例：`/projects`、`/issues`）へアクセスする → `BackendApiClient#execute` が `ResourceAccessException` を捕捉せず 500 Whitelabel Error Page となる。
3. **BUG-H2**: ログイン後、`/news`、`/search`、`/activities`、`/time-entries/report`、`/projects/{id}/wiki`、`/projects/{id}/roadmap` のいずれかを開く → ヘッダーの `${currentUser != null}` が偽となり、ナビゲーションメニューとユーザー名・ログアウトボタンが表示されない。
4. **BUG-H3**: ログイン後 `/news/new` を開き、本文に `# 見出し` 等を入力して「プレビュー」ボタンをクリックする → リクエストボディが `{"markdown":"..."}` で送信され、`MarkdownPreviewRequest(String text)` の `text` が `null` となるため空結果が返る。
5. **BUG-H4**: ログイン後 `/time-entries/report?tab=budget` を開き、「クローズ済みを含む」にチェックを入れて「適用」をクリックする → GET クエリが `includeClosed=false&includeClosed=true` となり、Spring MVC の `@RequestParam Boolean includeClosed`（および `SearchFilterSessionStore`）が先頭値 `false` を採用する。
6. **BUG-M3**: 横断検索（`/search?q=...`）でコメント種別の結果リンク（`/issues/{parentId}#journal-{id}`）をクリックする → 遷移先 `issues/detail.html` に `id="journal-{id}"` の要素が存在しないためページ先頭に留まる。
7. **BUG-H5**: 発行済み JWT の対象ユーザーを DB から削除（または `username` 変更）し、その Bearer トークンを付けて `/api/projects` 等へリクエストを送る → `JwtAuthenticationFilter#doFilterInternal` で `CustomUserDetailsService#loadUserByUsername` が `UsernameNotFoundException` を送出し HTTP 500 となる。

## Suspected Code Paths

- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java:109-111` — `RestClient.builder().requestFactory(new BufferingClientHttpRequestFactory(new SimpleClientHttpRequestFactory()))` により HTTP `PATCH` 非対応かつタイムアウト未設定（BUG-H1）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java:2125-2135` — `moveKanbanIssueStatus()` が `restClient.patch()` を呼び出している（BUG-H1）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java:2728-2745` — `execute()` / `executeVoid()` が `RestClientResponseException` のみ捕捉し `ResourceAccessException` を未捕捉（BUG-M2）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java:13-84` — `@ControllerAdvice` に `@ModelAttribute("currentUser")` が無く、`ResourceAccessException` のハンドラも存在しない（BUG-H2, BUG-M2）。
- `frontend/src/main/resources/templates/fragments/layout.html:15-42` — ヘッダーのナビゲーション・横断検索フォーム・ユーザー情報表示がすべて `${currentUser != null}` に依存している（BUG-H2）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/{ActivityController,GlobalSearchController,NewsController,RoadmapController,TimeReportController,WikiController}.java` — 6 コントローラ全体で `model.addAttribute("currentUser", ...)` が欠落している（BUG-H2）。
- `frontend/src/main/resources/templates/news/form.html:60-71, 86-127` — 独自インラインスクリプト `switchMdTab()` が `{ markdown: textarea.value }` を送信している（BUG-H3）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/MarkdownPreviewDtos.java:12` — `MarkdownPreviewRequest` レコードのフィールド名は `text` であり `markdown` ではない（BUG-H3）。
- `frontend/src/main/resources/static/js/markdown-preview.js:1-109` — 共通 Markdown プレビュー部品は `{ text: ... }` を送信し、CSRF ヘッダーやタブ切替にも対応済み（BUG-H3）。
- `frontend/src/main/resources/templates/time-entries/report.html:202-203` — `<input type="hidden" name="includeClosed" value="false">` の直後に `<input type="checkbox" name="includeClosed" value="true">` を配置している（BUG-H4）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/TimeReportController.java:81, 107, 117` — `@RequestParam(required = false) Boolean includeClosed` および `SearchFilterSessionStore.getBoolean(saved, "includeClosed")` が重複パラメータの先頭値（`false`）を読み取る（BUG-H4）。
- `frontend/src/main/resources/templates/issues/detail.html:222, 248` — 各履歴／コメントのコンテナ `<div th:each="j : ${journals}">` に `id` が無く、本文 `<div>` に `id="journal-body-${j.id}"` のみが付与されている（BUG-M3）。
- `frontend/src/main/resources/templates/search/index.html:133` — コメント検索結果リンクが `@{/issues/{iid}(iid=${item.parentId})} + '#journal-' + ${item.id}` を指している（BUG-M3）。
- `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtAuthenticationFilter.java:52-63` — `userDetailsService.loadUserByUsername(username)` の呼び出しが `UsernameNotFoundException` に対する `try-catch` で保護されていない（BUG-H5）。

## Root Cause Hypothesis

いずれの 7 件もコード上で直接裏付けられる明確な実装バグである（**confidence: high**）。具体的には、(1) Java 標準 `HttpURLConnection` の制約による `PATCH` 拒否とタイムアウト／通信例外ハンドリング欠如（BUG-H1, BUG-M2）、(2) 共通レイアウトが要求する `currentUser` モデル属性を各コントローラ手動設定に依存していたことによる設定漏れ（BUG-H2）、(3) 既存の共通プレビュー JS を再利用せず独自スクリプトを書いた際の JSON キー名不一致（BUG-H3）、(4) HTML フォームの hidden＋checkbox 順序と Spring MVC の単一 `Boolean` バインディング仕様の衝突（BUG-H4）、(5) 検索結果のアンカー命名と詳細画面 DOM の `id` 付与漏れ（BUG-M3）、(6) JWT 検証フィルタでのユーザー不在例外の未捕捉（BUG-H5）がそれぞれの直接原因である。

## Proposed Remediation

**Preferred**:

1. **BUG-H1 + BUG-M2（`BackendApiClient.java` / `FrontendExceptionHandler.java`）**:
   - `BackendApiClient` の `RestClient` 初期化で、`SimpleClientHttpRequestFactory` を Java 21 標準 `java.net.http.HttpClient` ベースの `JdkClientHttpRequestFactory` へ置換する。`HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()` を渡し、`JdkClientHttpRequestFactory#setReadTimeout(Duration.ofSeconds(30))` を設定したうえで、引き続き `BufferingClientHttpRequestFactory` でラップする（`RestClientLoggingInterceptor` のボディ先読み互換性を維持）。
   - `BackendApiClient#execute()` および `executeVoid()` で `ResourceAccessException` を捕捉し、`new BackendApiException(503, "バックエンドサーバーに接続できませんでした。しばらくしてから再度お試しください。")` を送出する。併せて `FrontendExceptionHandler` にも防御的な `@ExceptionHandler(ResourceAccessException.class)` を追加し、`redirectAttributes.addFlashAttribute("errorMessage", ...)` でトップへ安全にリダイレクトする。
2. **BUG-H2（`FrontendExceptionHandler.java`）**:
   - `FrontendExceptionHandler` に `@ModelAttribute("currentUser") public UserDto currentUser(HttpSession session)` を追加し、`sessionAuthHelper.getCurrentUser(session)` を返す。これにより全コントローラ（特に未設定だった 6 コントローラ・12 画面）へ `currentUser` が自動注入される。なお `HomeController#index` で 401 時に `model.addAttribute("currentUser", null)` で上書きする処理はハンドラ実行時に行われるため、`@ModelAttribute` 事前注入後も意図通り未ログイン表示へフォールバックする。
3. **BUG-H3（`templates/news/form.html`）**:
   - 独自の `switchMdTab()` インライン `<script>` と独自ボタン構造を削除し、`issues/form.html` や `wiki/form.html` と同一の `data-markdown-editor` / `data-md-tab="write|preview"` / `data-md-input` / `data-md-preview` マークアップと `<script th:src="@{/js/markdown-preview.js}" defer></script>` に統一する。
4. **BUG-H4（`templates/time-entries/report.html`）**:
   - `includeClosed` の `<input type="hidden" value="false">` ＋ `<input type="checkbox" value="true">` の組み合わせを、`kanban/index.html:72-75` と同じ `<select id="b-include-closed" name="includeClosed">`（`true`: 含む / `false`: 含まない）へ変更する。これにより GET クエリに単一値のみが送信され、`TimeReportController` の `@RequestParam Boolean includeClosed` および `SearchFilterSessionStore` の双方で正しく動作する。
5. **BUG-M3（`templates/issues/detail.html`）**:
   - 222 行目の `<div th:each="j : ${journals}" ...>` へ `th:id="'journal-' + ${j.id}"` を追加し、`search/index.html` の `#journal-${item.id}` アンカーと一致させる。
6. **BUG-H5（`JwtAuthenticationFilter.java`）**:
   - `userDetailsService.loadUserByUsername(username)` を `try { ... } catch (UsernameNotFoundException ignored) { /* 認証情報を設定せず後続フィルタへ委譲 */ }` で囲み、削除／改名済みユーザーのトークンでも 500 にせず未認証として後続の認可フィルタ（401 応答または `permitAll` 許可）へ委譲する。

**Alternatives** (optional):

- **BUG-H4 代替案**: HTML はチェックボックスのままにし、`hidden` を後ろに置くか、コントローラ側で `@RequestParam(required = false) List<Boolean> includeClosed` を受けて `contains(Boolean.TRUE)` で判定する方法もある。ただし GET 送信時に重複クエリが URL に残り、`SearchFilterSessionStore` 側にも個別対応が必要になるため、`kanban/index.html` と統一した `<select>` 方式が最も簡潔で一貫性が高い。
- **BUG-H1 タイムアウト外部化**: 接続・読取タイムアウト値を `application.yml`（例：`backend.api.connect-timeout-seconds` 等）から `@Value` 注入できるようにすれば環境ごとの調整が容易になる（デフォルト 5 秒／30 秒）。

**Files likely to change**:

- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
- `frontend/src/main/java/org/parfait/prjmgr/frontend/web/FrontendExceptionHandler.java`
- `frontend/src/main/resources/templates/news/form.html`
- `frontend/src/main/resources/templates/time-entries/report.html`
- `frontend/src/main/resources/templates/issues/detail.html`
- `backend/src/main/java/org/parfait/prjmgr/backend/security/JwtAuthenticationFilter.java`
- 関連テストファイル（新規／更新）：
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/client/BackendApiClientTest.java`（新規：PATCH 送信・`ResourceAccessException` → `BackendApiException(503)` 変換）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/NewsControllerTest.java`（更新：`currentUser` ヘッダー表示、`markdown-preview.js` 参照と `data-markdown-editor` 属性の検証）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/TimeReportControllerTest.java`（更新：`includeClosed=true`/`false` の `<select>` 描画とパラメータ反映・`currentUser` ヘッダー表示の検証）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/GlobalSearchControllerTest.java` / `ActivityControllerTest.java` / `RoadmapControllerTest.java` / `WikiControllerTest.java`（更新：`currentUser` ヘッダー表示の検証）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueCommentEditDeleteTest.java` または `IssueJournalDetailViewTest.java`（更新：`id="journal-{id}"` 付与の検証）
  - `backend/src/test/java/org/parfait/prjmgr/backend/security/SecurityTest.java`（更新：削除／不在ユーザーの署名有効 JWT で 500 ではなく 401 が返ること、および `permitAll` エンドポイントで 500 にならないことの検証）

**Tests to add or update**:

- `BackendApiClient` が `JdkClientHttpRequestFactory` 経由で HTTP `PATCH` リクエストを送出でき、`ResourceAccessException` 発生時にステータス 503 の `BackendApiException` へ変換される単体テスト。
- `FrontendExceptionHandler` 経由で 6 コントローラ（Wiki・ニュース・工数レポート・横断検索・活動履歴・ロードマップ）のログイン済みリクエストに `currentUser` が注入され、ヘッダーにナビゲーション・ログアウトが表示される MockMvc テスト。
- `news/form.html` に `data-markdown-editor` と `/js/markdown-preview.js` が含まれ、旧 `switchMdTab` / `markdown:` キーが存在しないことを検証する MockMvc テスト。
- `time-entries/report.html` の予実タブで `includeClosed` が `<select name="includeClosed">` として描画され、`true` / `false` 指定が正しく `BackendApiClient` へ渡る MockMvc テスト。
- `issues/detail.html` の各コメントコンテナに `id="journal-{id}"` が描画される MockMvc テスト。
- `JwtAuthenticationFilter` に存在しないユーザー名入りの署名有効 JWT を渡した場合に 500 にならず、保護 API で 401・公開 API（`/api/health`）で 200 を返すテスト。

## Risks & Considerations

- **既存 `@WebMvcTest` への影響（BUG-H2）**: `FrontendExceptionHandler` に `@ModelAttribute("currentUser")` を追加すると、`@WebMvcTest` で `FrontendExceptionHandler` がロードされるテストにおいて `sessionAuthHelper.getCurrentUser(session)` が毎回呼ばれるようになる。Mockito の `@MockBean SessionAuthHelper` はデフォルトで `null` を返すため既存テストが壊れる可能性は低いが、厳格な `verifyNoMoreInteractions(sessionAuthHelper)` 等があれば調整が必要になるため全テスト実行で確認すること。
- **ログイン画面／エラー画面での `HttpSession` 生成（BUG-H2）**: `@ModelAttribute("currentUser") public UserDto currentUser(HttpSession session)` だと未ログインアクセス時に不要な `HttpSession` を自動生成する可能性がある。`HttpServletRequest request` を受け取り `request.getSession(false)` を経由して `session != null ? sessionAuthHelper.getCurrentUser(session) : null` とすることで、未ログイン時の不要なセッション生成を防止できる。
- **`BackendApiClient` の `checkHealth()` / `getHealthStatus()` との整合性（BUG-M2）**: `getHealthStatus()` が内部で例外を捕捉して `DOWN` を返す実装になっている場合、`execute()` の挙動変更がヘルスチェックのフォールバックを壊さないか `/speckit-bug-fix` 時に確認すること。
- **`news/form.html` の既存テスト（BUG-H3）**: `NewsControllerTest` で旧インライン `<script>` や要素 ID に依存するアサーションがないか確認し、必要に応じて更新する。
- **画面仕様書・スクリーンショット同期**: `time-entries/report.html` の UI 要素がチェックボックスからセレクトボックスへ変わるため、修正実施時に `docs/screens/SCR-*.md` 等の該当記述もあわせて更新を検討すること。

## Open Questions

- 現時点で仕様上の未確定事項なし（7 件すべて原因・修正方針が既存パターンと整合しており明確）。
