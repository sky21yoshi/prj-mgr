# Bug Assessment: 既存機能の「決定的な穴」と整合性バグ修正（8 項目）

- **Slug**: review-ux-consistency-fixes
- **Created**: 2026-12-28
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: high

## Report (verbatim or summarized)

> レビュー指摘既存機能の「決定的な穴」と整合性バグ修正
>
> 1. BUG-M7（FE・工数管理）: time-entries/list.html にページング UI（現状 21 件目以降が画面から閲覧不可）＋作業時間 min="0.01"＋工数編集 UI（Backend PUT /api/time-entries/{id} は実装済み）を追加
> 2. BUG-M8（FE・ロードマップ）: projects/detail.html にマイルストーン（バージョン）の編集・期日変更・完了（CLOSED）／ロック（LOCKED）UI を追加（Backend PUT /api/projects/{id}/versions/{versionId} は実装済み）
> 3. BUG-H1（BE/FE）: WikiService#restoreRevision の expectedVersion 検証＆同一内容復元 409 バグ修正、Issue.lockVersion の API／編集フォーム連携（ロストアップデート防止）
> 4. BUG-M4 / BUG-M5（FE）: Wiki・チケット・プロジェクト・テンプレート・工数のエラー時入力値保持統一（redirect: による長文消失防止）、および工数レポートの summary/budget タブ別セッション保存キー分離
> 5. BUG-M2 / BUG-M3 / BUG-M6（BE）: 一括起票 BulkIssueItemOverride の負工数防止＋DB CHECK 制約＋桁数検証統一、CSV 同一バッチ相互循環検知、フィルタ分断時の親予定工数過小計上修正

出典：`docs/98_review_result.md`（2026-12-28 版）および優先実行ロードマップ Step 2 該当 8 項目。

## Symptom

実装済み機能の操作性・データ整合性に関して、以下の「決定的な穴」およびバグが残存している。

1. **BUG-M7（FE・工数一覧のページング UI・編集 UI 欠落＆`min="0"`）**: `TimeEntryController` は 20 件単位で `entryPage` を取得しているが、`time-entries/list.html` にページング UI が一切ないため **21 件目以降の工数記録を画面から閲覧できない**。また Backend に `PUT /api/time-entries/{id}` が実装済みであるにもかかわらず編集 UI がなく、作業時間入力欄が `min="0"` のため 0 時間が送信できてバックエンド 400 になる。
2. **BUG-M8（FE・マイルストーン編集／完了 UI 欠落）**: Backend に `PUT /api/projects/{projectId}/versions/{versionId}` が実装済みでロードマップ等も完了済みバージョン（`CLOSED`）に対応しているにもかかわらず、`projects/detail.html` にはバージョン作成フォームしかなく、**マイルストーンの名前・期日・説明変更や完了（`CLOSED`）／ロック（`LOCKED`）操作を画面から実行できない**。
3. **BUG-H1（BE/FE・Wiki 復元 409 バグ＆`Issue.lockVersion` 未連携）**:
   - `WikiService#restoreRevision` に `expectedVersion` 照合がなく、さらに復元先リビジョンと現在の `title`・`content`・`updatedBy` が完全一致すると Hibernate が `UPDATE wiki_pages` をスキップして `@Version` が増えず、直後の `saveRevision` が **`UNIQUE (wiki_page_id, version)` 違反（409）**を起こす。
   - `Issue.lockVersion`（`@jakarta.persistence.Version`）に getter/setter すら未定義で、`IssueResponse` / `IssueRequest` / `IssueService` / `issues/form.html` で送受信・照合しておらず、ユーザー間の画面編集ロストアップデートが防止できていない。
4. **BUG-M4（FE・作成／編集エラー時の入力値消失）**: `WikiController`（特に 409 編集競合やタイトル重複時）・`IssueController`・`ProjectController`・`IssueTemplateController`・`TimeEntryController` が作成／編集エラー時に `redirect:` しているため、入力中の長文本文・タイトル・各種項目がすべて消失する（`NewsController` のみ入力値保持済みで不統一）。
5. **BUG-M5（FE・工数レポートのタブ間セッション条件上書き＆期間リセット）**: `TimeReportController` の `summary` タブと `budget` タブが単一セッションキー `SCREEN_TIME_REPORT` を共有しているため、片方のタブで「適用」すると他方タブの保存済み条件が上書き消去される。また `summary == null` 時（`budget` タブ表示時やエラー時）に `from` / `to` が当月初日・末日へ強制リセットされる。
6. **BUG-M2（BE・一括起票負工数保存可能＋3 経路の桁数検証漏れ＋DB `CHECK` 制約欠如）**: `BulkIssueItemOverride.estimatedHours` に `@DecimalMin`/`@Digits` がなく、`IssueTemplateService` から `issueService.createIssue` への Java 直接呼出で `@Valid` が効かず、`DDL/01_create_tables.sql` の `issues.estimated_hours` に `CHECK (estimated_hours >= 0)` 制約もないため負の予定工数が保存可能。また `IssueBulkEditRequest`・`IssueTemplateItemRequest`・`IssueBulkCsvService` で `NUMERIC(8,2)` 桁あふれ検証が漏れている。
7. **BUG-M3（BE・CSV `UPSERT` 同一バッチ相互循環すり抜け）**: `IssueBulkCsvService#hasIssueCycle` が DB 上の既存親子関係のみを辿るため、同一 `UPSERT` CSV 内で 2 行以上が相互に親を書き換える場合（例：`#1→#2`, `#2→#1`）に循環検知をすり抜けて DB に循環参照が登録される。
8. **BUG-M6（BE・フィルタ分断時の親チケット予定工数過小計上）**: `TimeReportService#getBudgetReport` と `RoadmapService#getRoadmap` で `parentIdsWithChildren` をフィルタ（`versionId`, `includeClosed`, `trackerId`）適用前の全チケットから算出しているため、親が集計対象・子がフィルタ除外となる条件では親が「子持ち」として除外され子も集計外となり予定工数が 0 に過小計上される。

## Reproduction

1. **BUG-M7**: 工数を 21 件以上登録して `/time-entries` を開く → 20 件しか表示されず「次へ」等のページングリンクが存在しない。既存行に「編集」操作もなく、作業時間に `0` を入力して送信できる。
2. **BUG-M8**: `/projects/{id}` を開く → バージョン一覧に状態表示のみで編集・完了（`CLOSED`）ボタンがなく、画面からマイルストーンを完了にできない。
3. **BUG-H1**: Wiki ページ v1 を作成して編集せずに v1 へ復元（`POST /api/projects/{pid}/wiki/{id}/revisions/1/restore`）する → `@Version` が増えず `wiki_page_revisions` 一意制約違反で 409 が発生する。また 2 タブで同一チケット編集画面を開き順次保存すると、2 番目の保存が 1 番目の変更を無警告で上書きする。
4. **BUG-M4**: `/projects/{id}/wiki/new` で重複タイトルと長文本文を入力して送信（または 409 競合発生）する → リダイレクトにより入力済み本文がすべて消失する。
5. **BUG-M5**: `/time-entries/report` の `budget` タブで `overrunOnly=true, includeClosed=false` を適用した後、`summary` タブへ移動して適用し再度 `budget` タブへ戻る → `overrunOnly` / `includeClosed` の保存条件が失われている。
6. **BUG-M2**: `POST /api/issue-templates/{id}/bulk-create` の `itemOverrides[].estimatedHours` に `-5.00` を送信する → 400 にならず負の予定工数でチケットが作成される。
7. **BUG-M3**: 既存チケット `#1`, `#2` に対し、同一 CSV `UPSERT` で `#1` の親を `#2`、`#2` の親を `#1` に同時指定する → 循環エラーにならず保存される。
8. **BUG-M6**: 親チケット（Version A、子合計 10h）と子チケット（Version B、10h）がある状態で Version A のロードマップまたは予実レポートを表示する → 親が子持ち除外され、予定工数が 0h として集計される。

## Suspected Code Paths

- `frontend/src/main/resources/templates/time-entries/list.html:45-120`・`frontend/.../controller/TimeEntryController.java:104-175`・`frontend/.../client/BackendApiClient.java` — ページング UI・編集 UI・`updateTimeEntry` 欠落、`min="0"`（`BUG-M7`）。
- `frontend/src/main/resources/templates/projects/detail.html:40-78`・`frontend/.../controller/ProjectController.java`・`frontend/.../client/BackendApiClient.java` — バージョン編集／ステータス切替 UI・`updateVersion` 欠落（`BUG-M8`）。
- `backend/.../service/WikiService.java:325-355`・`backend/.../controller/WikiController.java:204-213`・`backend/.../entity/Issue.java:89-91`・`backend/.../dto/{IssueRequest,IssueResponse}.java`・`backend/.../service/IssueService.java`・`frontend/.../templates/issues/form.html` — Wiki 復元 `expectedVersion`/同一内容 409、`Issue.lockVersion` 未連携（`BUG-H1`）。
- `frontend/.../controller/{WikiController,IssueController,ProjectController,IssueTemplateController,TimeEntryController}.java` — エラー時 `redirect:` による入力消失（`BUG-M4`）。
- `frontend/.../controller/TimeReportController.java:144-182`・`frontend/.../web/SearchFilterSessionStore.java` — 単一キー共有・`fromDate`/`toDate` 上書き（`BUG-M5`）。
- `backend/.../dto/{BulkIssueItemOverride,IssueBulkEditRequest,IssueTemplateItemRequest}.java`・`backend/.../service/{IssueTemplateService,IssueBulkCsvService}.java`・`DDL/01_create_tables.sql:160` — 負工数・桁数検証漏れ・DB `CHECK` 制約欠如（`BUG-M2`）。
- `backend/.../service/IssueBulkCsvService.java:791-796, 1262-1276` — DB 既存値のみの循環検証（`BUG-M3`）。
- `backend/.../service/{TimeReportService,RoadmapService}.java` — フィルタ前集合での `parentIdsWithChildren` 算出（`BUG-M6`）。

## Root Cause Hypothesis

8 項目すべてコード・テンプレート・DDL 上で直接確認できる明確な UI 欠落・整合性バグである（**confidence: high**）。Backend API 実装後に Frontend UI 展開が未完だった箇所（`BUG-M7`, `BUG-M8`）、楽観ロック導入時のエンドツーエンド接続・エッジケース検証漏れ（`BUG-H1`）、フォーム PRG パターンでのエラー時入力保持およびタブ別セッションキーの考慮不足（`BUG-M4`, `BUG-M5`）、および一括経路でのバリデーション・グラフ検証・集計スコープ境界の考慮漏れ（`BUG-M2`, `BUG-M3`, `BUG-M6`）が直接原因である。

## Proposed Remediation

**Preferred**:

1. **BUG-M7（工数一覧ページング UI・`min="0.01"`・工数編集 UI）**:
   - `BackendApiClient` に `updateTimeEntry(String token, Long id, TimeEntryRequest request)`（`PUT /api/time-entries/{id}`）を追加。
   - `TimeEntryController` に `POST /time-entries/{id}/edit` を追加し、更新成功／失敗時のメッセージ付きリダイレクト（フィルタ・ページ維持）を実装。
   - `time-entries/list.html` に `issues/list.html` と同等のページング UI（総件数・ページ表示・前へ／次へリンク）、作業時間 `min="0.01"`、および各行の編集操作（トグル式インライン編集フォームまたは折りたたみ編集行：作業日・作業分類・時間・メモ編集）を追加する。
2. **BUG-M8（マイルストーン編集／完了 UI）**:
   - `BackendApiClient` に `updateVersion(String token, Long projectId, Long versionId, VersionRequest request)`（`PUT /api/projects/{projectId}/versions/{versionId}`）を追加。
   - `ProjectController` に `POST /projects/{id}/versions/{versionId}/edit` を追加。
   - `projects/detail.html` のバージョン一覧テーブルに操作列を追加し、バージョン名・期日・説明・ステータス（`OPEN` / `LOCKED` / `CLOSED`）を編集・保存できる折りたたみ編集フォーム（およびワンクリック完了／再オープン切替）を配置する。
3. **BUG-H1（Wiki 復元 409 修正＆`Issue.lockVersion` エンドツーエンド連携）**:
   - `WikiController#restoreRevision` に任意クエリ／パラメータ `expectedVersion`（`@RequestParam(required = false) Integer expectedVersion`）を追加し、`WikiService#restoreRevision` で `expectedVersion != null && !expectedVersion.equals(page.getVersion())` なら `ConflictException`（409）を送出。
   - 復元対象リビジョンの `title`・`content` が現在版と完全一致する場合は `unchanged=true` で無変更返却（`saveRevision` を呼ばず 409 一意制約違反を根絶）。
   - `Issue.java` に `getLockVersion()` / `setLockVersion(int)` を追加し、`IssueResponse` に `Integer lockVersion`、`IssueRequest` に任意 `Integer lockVersion`（既存コンストラクタ互換オーバーロード維持）を追加。`IssueService#updateIssue` で `request.lockVersion() != null && !request.lockVersion().equals(issue.getLockVersion())` の場合に `ConflictException("他のユーザーによって既に更新されています。最新の内容を確認してから再度実行してください。")`（409）を送出。Frontend の `ApiDtos`・`issues/form.html`（hidden input `lockVersion`）・`IssueController#update` へ連携する。
4. **BUG-M4 / BUG-M5（エラー時入力保持統一＆工数レポートタブ別セッションキー分離）**:
   - `WikiController`（`create`/`update`）、`IssueController`（`create`/`update`）、`ProjectController`（`create`/`update`）、`IssueTemplateController`（`create`/`update`）、`TimeEntryController`（`create`）でバリデーション／API エラー時にリダイレクトせず送信値をモデルへ戻してフォーム画面を再描画（`NewsController` パターンへ統一）。
   - `SearchFilterSessionStore` に `SCREEN_TIME_REPORT_SUMMARY` と `SCREEN_TIME_REPORT_BUDGET` を定義し、`TimeReportController` でタブごとに保存・復元を分離。また `fromDate`/`toDate` は `summary != null ? summary.fromDate() : (from != null ? from : nowYm.atDay(1))` のフォールバックへ修正する。
5. **BUG-M2 / BUG-M3 / BUG-M6（境界値・DB 制約・CSV 相互循環・親予定工数スコープ）**:
   - `BulkIssueItemOverride.estimatedHours`、`IssueBulkEditRequest.estimatedHours`、`IssueTemplateItemRequest.estimatedHours` に `@DecimalMin("0.0")`・`@Digits(integer = 6, fraction = 2)` を付与。`IssueTemplateService` 側でも `estimatedHours < 0`・桁数超過を明示チェックし、`IssueBulkCsvService` でも `NUMERIC(8,2)` 上限・小数桁数検証を追加。`DDL/01_create_tables.sql` および新規冪等マイグレーション `DDL/13_add_issue_estimated_hours_check.sql` に `CHECK (estimated_hours >= 0)` 制約を追加。
   - `IssueBulkCsvService`: 全行パース後に `plannedParentById`（CSV で指定された予定 `parentId` マップ）を構築し、`hasIssueCycle` が「予定マップ優先、未指定時は DB 既存親」を辿るよう変更して同一バッチ内の相互循環（`#1→#2` & `#2→#1`）を 400 で拒否する。
   - `TimeReportService#getBudgetReport` と `RoadmapService#getRoadmap`: フィルタ適用後の対象チケット集合（`RoadmapService` は同一バージョン内チケット集合、`TimeReportService` はフィルタ通過後チケット集合）に実際に子が含まれる親 ID のみを二重計上除外対象とする。

**Alternatives** (optional):

- **BUG-M4 の対象範囲**: 5 コントローラのうち特に長文編集の被害が大きい `WikiController`・`IssueController`・`ProjectController` は即座にモデル再描画へ統一し、`TimeEntryController` / `IssueTemplateController` も同様にフラッシュ＋入力値復元または再描画とする。

**Files likely to change**:

- Backend:
  - `DDL/01_create_tables.sql`, `DDL/13_add_issue_estimated_hours_check.sql`（新規）
  - `backend/.../entity/Issue.java`
  - `backend/.../dto/{IssueRequest,IssueResponse,BulkIssueItemOverride,IssueBulkEditRequest,IssueTemplateItemRequest}.java`
  - `backend/.../controller/WikiController.java`
  - `backend/.../service/{WikiService,IssueService,IssueTemplateService,IssueBulkCsvService,TimeReportService,RoadmapService}.java`
- Frontend:
  - `frontend/.../dto/ApiDtos.java`
  - `frontend/.../client/BackendApiClient.java`
  - `frontend/.../web/SearchFilterSessionStore.java`
  - `frontend/.../controller/{TimeEntryController,ProjectController,WikiController,IssueController,IssueTemplateController,TimeReportController}.java`
  - `frontend/src/main/resources/templates/{time-entries/list.html,projects/detail.html,issues/form.html,wiki/revisions.html}`
- テスト（新規／更新）および画面ドキュメント同期（`docs/screens/SCR-*.md`）

**Tests to add or update**:

- **BUG-M7**: `TimeEntryControllerTest`（または `FrontendControllersTest`）で 21 件以上のページングリンク描画、`min="0.01"`、および `POST /time-entries/{id}/edit` 呼び出しを検証。
- **BUG-M8**: `ProjectController` テストで `projects/detail.html` のバージョン編集フォーム描画および `POST /projects/{id}/versions/{versionId}/edit`（`status=CLOSED` 等）を検証。
- **BUG-H1**: `WikiIntegrationTest` で同一内容復元が 409 にならず `unchanged=true` で返ること・`expectedVersion` 不一致が 409 になることを検証。`Issue` 更新で旧 `lockVersion` 送信時に 409 Conflict になる統合テストを追加。
- **BUG-M4 / BUG-M5**: `WikiControllerTest` でエラー時にリダイレクトせず入力タイトル・本文が保持されることを検証。`TimeReportControllerTest` で `summary`/`budget` タブ切替時に他方タブの保存条件が消えないことを検証。
- **BUG-M2 / BUG-M3 / BUG-M6**: `BulkIssueItemOverride` 負工数 400 拒否、CSV 同一バッチ相互循環（`#1→#2` & `#2→#1`）400 拒否、フィルタ分断時（親 Version A・子 Version B）に親の予定工数が 0 にならず計上されるテストを追加。

## Risks & Considerations

- **既存レコードコンストラクタ互換（`BUG-H1`）**: `IssueRequest`・`IssueResponse`（Backend）および `ApiDtos.IssueRequest` / `IssueDto`（Frontend）に `lockVersion` を追加する際、既存テストや呼び出し元が従来の引数数で `new IssueRequest(...)` 等を呼んでいる箇所が多いため、必ず**後方互換の補助コンストラクタ**を残して既存テストの破壊を防ぐこと。
- **既存テストのアサーション追従（`BUG-M4`）**: `WikiControllerTest` や `FrontendControllersTest` でエラー時に `3xxRedirection` を期待しているテストがあれば、`200 OK` + フォーム再描画 + 入力値保持の検証へ更新すること。
- **DB `CHECK` 制約マイグレーション（`BUG-M2`）**: 既存 DB に負の `estimated_hours` が万一存在すると `ADD CONSTRAINT` が失敗する可能性があるため、`DDL/13_add_issue_estimated_hours_check.sql` は `NOT VALID` または事前チェック付き冪等 `DO $$ ... $$` ブロックで安全に適用する。

## Open Questions

- 現時点で仕様上の未確定事項なし（8 項目すべて原因・修正方針・互換性配慮が明確であり、`/speckit-bug-fix slug=review-ux-consistency-fixes` へ進行可能）。
