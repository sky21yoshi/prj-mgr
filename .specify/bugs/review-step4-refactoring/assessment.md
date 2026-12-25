# Bug Assessment: レビュー指摘対応 Step4 中長期リファクタリング（6 項目）

- **Slug**: review-step4-refactoring
- **Created**: 2026-12-25
- **Source**: pasted text
- **Verdict**: valid
- **Severity**: medium

## Report (verbatim or summarized)

> レビュー指摘対応Step4 中長期リファクタリング:
>
> - ARCH-M1〜M5 / ARCH-L1（巨大クラス分割、閲覧可能プロジェクト解決＆履歴差分記録＆フィルタ解析の共通化、テンプレート CSS/JS 外出しによる CSP 導入準備）

出典：`docs/98_review_result.md` の Step 4 改善ロードマップ該当 6 項目（`ARCH-M1`〜`ARCH-M5`, `ARCH-L1`）。

## Symptom

機能追加の積み重ねにより、以下の設計・保守性上の技術的負債が蓄積しており、変更時の影響範囲拡大・ロジック乖離・厳格な CSP（Content-Security-Policy）導入の障壁となっている。

1. **ARCH-M1（Frontend 巨大クラスの肥大化）**: `BackendApiClient.java`（2,889 行）、`IssueController.java`（1,654 行）、`ApiDtos.java`（1,318 行）へ全ドメインの通信・チケット関連責務・DTO が集中している。
2. **ARCH-M2（Backend 巨大サービスと履歴差分／権限判定の重複）**: `IssueService.java`（1,163 行）・`IssueBulkCsvService.java`（1,284 行）が肥大化し、チケット履歴差分記録ロジックが 4 クラス（`IssueService`, `IssueBulkCsvService`, `GitHubWebhookService`, `IssueRollupService`）に重複（小数表記も乖離）している。また `IssueBulkCsvService#hasProjectPermission` は既存の `AuthorizationService#hasProjectPermission` を使わず独自再実装している。
3. **ARCH-M3（閲覧可能プロジェクト解決の 5 重複＆全件ロード）**: `ProjectService`, `ActivityService`, `GlobalSearchService`, `TimeReportService`, `CalendarService` の 5 サービスに閲覧可能プロジェクト解決ロジックが重複し、いずれも `projectRepository.findAll()` で全件メモリロードしている。
4. **ARCH-M4（フィルタ解析・セッション保存パターンの重複）**: 統合担当者（`user:` / `group:` / `__UNASSIGNED__`）およびステータスフィルタ解析が 4 コントローラ（`Issue`, `Calendar`, `Gantt`, `Kanban`）に重複し、`NewsController` / `GlobalSearchController` では API 成功前のセッション保存が混在している。
5. **ARCH-M5（テンプレート内のインライン `onclick` / `onsubmit`・`<script>` 散在）**: 全 36 テンプレート内にインライン `onclick`/`onsubmit` ハンドラが 25 箇所（主に `return confirm(...)`）、`<script>` タグが 15 箇所散在しており、CSP `script-src 'self'` 導入の障壁になっている。
6. **ARCH-L1（日本語ステータス名ハードコード・古い Javadoc）**: `"新規"` / `"進行中"` / `"完了"` / `"却下"` が 4 サービスにハードコードされており、`ActivityService` / `ActivityController` の Javadoc に「既存 4 データソース」等の古い記述が残っている。

## Reproduction

1. **ARCH-M1 / ARCH-M2**: 対象 5 クラスの行数を計測すると、それぞれ 1,163〜2,889 行に達している。`IssueBulkCsvService#hasProjectPermission` が `AuthorizationService#requireProjectPermission` を `try-catch` で包む重複実装になっている。
2. **ARCH-M3**: 5 サービス（`ProjectService`, `ActivityService`, `GlobalSearchService`, `TimeReportService`, `CalendarService`）で `projectRepository.findAll()` を呼び、メモリ上で `isPublicProject() || memberIds.contains(id)` を個別フィルタしている。
3. **ARCH-M4**: 4 コントローラに `parseAssignee` / 統合担当者分岐コードが重複している。
4. **ARCH-M5**: `templates/**/*.html` に `onclick="return confirm(...)"` / `onsubmit="return confirm(...)"` が 25 箇所残存している。
5. **ARCH-L1**: `IssueRollupService`, `IssueActualDateService`, `GitHubWebhookService`, `RoadmapService` に日本語ステータス名リテラルが散在し、`ActivityService` / `ActivityController` に古い Javadoc が残存している。

## Suspected Code Paths

- `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java` (2,889 行) — HTTP 実行・エラー変換と全ドメイン API 呼び出しが単一クラスに集約（ARCH-M1）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueController.java` (1,654 行) — チケット CRUD・添付・一括編集・CSV・一括起票・コメント編集削除が単一クラスに集約（ARCH-M1）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/dto/ApiDtos.java` (1,318 行) — 全ドメイン DTO レコードが 1 ファイルに集約（ARCH-M1）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/{IssueService,IssueBulkCsvService,GitHubWebhookService,IssueRollupService}.java` — 履歴差分記録・小数整形・権限チェックの重複（ARCH-M2）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/{ProjectService,ActivityService,GlobalSearchService,TimeReportService,CalendarService}.java` — 閲覧可能プロジェクト解決の 5 重複（ARCH-M3）。
- `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/{IssueController,CalendarController,GanttController,KanbanController,NewsController,GlobalSearchController}.java` — フィルタ解析重複・セッション保存タイミング不統一（ARCH-M4）。
- `frontend/src/main/resources/templates/**/*.html` — 25 箇所のインライン `onclick`/`onsubmit`（`confirm(...)`）とインライン `<script>`（ARCH-M5）。
- `backend/src/main/java/org/parfait/prjmgr/backend/service/{IssueRollupService,IssueActualDateService,GitHubWebhookService,RoadmapService,ActivityService}.java` および `controller/ActivityController.java` — 日本語ステータス名ハードコード・古い Javadoc（ARCH-L1）。

## Root Cause Hypothesis

いずれの 6 項目もコード上で直接裏付けられる保守性・設計構造上の課題である（**confidence: high**）。各機能を独立した短サイクルで迅速に追加してきた結果、共通化ポイント（プロジェクト可視性解決・履歴差分記録・統合フィルタ解析・確認ダイアログ JS・ステータス定数・コントローラ責務分割）の抽出が後回しになったことが原因である。

## Proposed Remediation

**Preferred**（既存の全 116 Backend テスト・全 124 Frontend テストおよび URL／REST API 契約を 100% 維持しつつ、高い保守性効果を得られる段階的リファクタリングを実施する）:

1. **ARCH-M3（閲覧可能プロジェクト解決の一元化＆DB フィルタ化）**:
   - `ProjectRepository` に `findAccessibleProjects(@Param("memberProjectIds") Collection<Long> memberProjectIds)`（`WHERE p.publicProject = true OR p.id IN :memberProjectIds ORDER BY p.id ASC`）および `findByPublicProjectTrueOrderByIdAsc()` を追加する。
   - `AuthorizationService` に `findAccessibleProjects(Long userId)` および `findAccessibleProjectIds(Long userId)` を追加する（システム管理者は全件、非管理者は DB フィルタ済みの公開＋所属プロジェクトのみ取得）。
   - `ProjectService`, `ActivityService`, `GlobalSearchService`, `TimeReportService`, `CalendarService` の 5 サービスから重複していた `projectRepository.findAll()` ループを削除し、`authorizationService.findAccessibleProjects(userId)` へ統一する。
2. **ARCH-M2（`IssueJournalRecorder` 共通化＆重複権限判定の廃止）**:
   - `backend/.../service/IssueJournalRecorder.java` を新規作成し、`recordDiff`・`formatDate`・`formatDecimal`・`saveJournal` の共通ロジックを集約する。
   - `IssueService`, `IssueBulkCsvService`, `GitHubWebhookService`, `IssueRollupService` の履歴差分生成を `IssueJournalRecorder` へ委譲し、小数表記（`scale(2, HALF_UP)`）と履歴保存を一貫化する。
   - `IssueBulkCsvService#hasProjectPermission` の独自 `try-catch` 実装を削除し、`authorizationService.hasProjectPermission(projectId, userId, permission)` を直接呼び出す。
3. **ARCH-L1（ステータス名定数の一元化＆古い Javadoc 更新）**:
   - `backend/.../service/IssueStatusNames.java`（定数クラス：`NEW = "新規"`, `IN_PROGRESS = "進行中"`, `COMPLETED = "完了"`, `REJECTED = "却下"`）を新設し、`IssueRollupService`, `IssueActualDateService`, `GitHubWebhookService`, `RoadmapService` の文字列リテラルを置換する。
   - `ActivityService` および `ActivityController` の古い Javadoc（「既存 4 データソース」等）を最新仕様（全 8 イベント種別）へ更新する。
4. **ARCH-M4（`IssueFilterParser` 共通化＆セッション保存タイミング統一）**:
   - `frontend/.../web/IssueFilterParser.java` を新規作成し、統合担当者値（`user:<id>` / `group:<id>` / `__UNASSIGNED__` / `__UNASSIGNED_GROUP__`）の解析と正規化を集約して `IssueController`, `CalendarController`, `GanttController`, `KanbanController` から共通利用する。
   - `NewsController` / `GlobalSearchController` で API 呼び出し成功後にのみ `SearchFilterSessionStore.save(...)` を実行するよう統一する。
5. **ARCH-M5（確認ダイアログ `data-confirm` 外出し＆共通 JS 導入）**:
   - `frontend/src/main/resources/static/js/confirm-action.js` を新規作成し、`[data-confirm]` 属性を持つ `form`（`submit` イベント）および `button`/`a`（`click` イベント）に対して `window.confirm(el.dataset.confirm)` を共通イベント委譲で処理する。
   - `fragments/layout.html`（`head` または共通フッター／レイアウト）から `/js/confirm-action.js` を `defer` 読み込みし、全テンプレートのインライン `onclick="return confirm(...)"` / `onsubmit="return confirm(...)"` を `data-confirm="..."` へ置換する（CSP `script-src 'self'` 導入準備）。
6. **ARCH-M1（Frontend 巨大クラスの責務分離 — 既存テスト互換ファサード維持）**:
   - `BackendApiClient` から HTTP 実行・401 変換・503 変換・`ErrorResponse` 解析の共通基盤を `RestClientExecutor`（パッケージプライベート／Spring Bean 化またはコンストラクタ生成）へ抽出して責務を分離する（`BackendApiClient` の公開メソッドシグネチャは 100% 維持し、既存 30 超の `@MockitoBean BackendApiClient` テストとの互換性を保持）。
   - `IssueController` から独立性の高い添付ファイル操作（アップロード・ダウンロード・削除）を `IssueAttachmentController` へ分離し、`IssueController` の肥大化を軽減する（URL マッピング `/issues/{id}/attachments/**` は完全維持）。

**Alternatives** (optional):

- **ARCH-M1 の全面分割 vs 段階的分割**: `BackendApiClient` や `ApiDtos` を一度に 10 個以上の別クラスへ破壊的分割すると、全 35 テストクラスの `@MockitoBean` / `import` を全面書き換えすることになり変更リスクが過大になる。本ステップでは共通基盤 `RestClientExecutor` 抽出と独立コントローラ分離（`IssueAttachmentController`）までを安全に完了させ、残りのドメイン分割は必要に応じて後続ステップで行うのが最も安全。

**Files likely to change**:

- Backend 新規：
  - `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueJournalRecorder.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/service/IssueStatusNames.java`
- Backend 更新：
  - `backend/src/main/java/org/parfait/prjmgr/backend/repository/ProjectRepository.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/service/{AuthorizationService,ProjectService,ActivityService,GlobalSearchService,TimeReportService,CalendarService,IssueService,IssueBulkCsvService,GitHubWebhookService,IssueRollupService,IssueActualDateService,RoadmapService}.java`
  - `backend/src/main/java/org/parfait/prjmgr/backend/controller/ActivityController.java`
- Frontend 新規：
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/client/RestClientExecutor.java`
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/web/IssueFilterParser.java`
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/IssueAttachmentController.java`
  - `frontend/src/main/resources/static/js/confirm-action.js`
- Frontend 更新：
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/client/BackendApiClient.java`
  - `frontend/src/main/java/org/parfait/prjmgr/frontend/controller/{IssueController,CalendarController,GanttController,KanbanController,NewsController,GlobalSearchController}.java`
  - `frontend/src/main/resources/templates/fragments/layout.html` および `confirm(...)` を含む各 HTML テンプレート
- テスト（新規／更新）：
  - `backend/src/test/java/org/parfait/prjmgr/backend/service/IssueJournalRecorderTest.java`（新規）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/web/IssueFilterParserTest.java`（新規）
  - `frontend/src/test/java/org/parfait/prjmgr/frontend/controller/IssueAttachmentFrontendTest.java`（`@WebMvcTest` 対象コントローラ更新が必要な場合）

**Tests to add or update**:

- `IssueJournalRecorderTest`: 差分記録・`null`/空文字正規化・小数表記統一（`scale(2, HALF_UP)`）の単体テスト。
- `IssueFilterParserTest`: `user:<id>` / `group:<id>` / `__UNASSIGNED__` / `__UNASSIGNED_GROUP__` / 不正値の解析単体テスト。
- 既存全テスト（Backend 116 件・Frontend 124 件）がリファクタリング後も一切の挙動変更なく全パスすることを確認。
- テンプレートから `onclick="return confirm(` / `onsubmit="return confirm(` が 0 件になり、`data-confirm` および `/js/confirm-action.js` が読み込まれていることを検証。

## Risks & Considerations

- **既存テストの `@WebMvcTest` スライス（ARCH-M1）**: `IssueController` から `IssueAttachmentController` を分離する場合、`IssueAttachmentFrontendTest` が `@WebMvcTest(IssueController.class)` になっている場合は `@WebMvcTest(IssueAttachmentController.class)` へ更新が必要（`@SpringBootTest` ならそのまま動作）。
- **`AuthorizationService#findAccessibleProjects` の H2 / PostgreSQL 互換性（ARCH-M3）**: 非管理者の所属プロジェクトが空（`memberProjectIds.isEmpty()`）の場合、JPQL の `p.id IN :memberProjectIds` は空コレクションで SQL エラーになるため、`memberProjectIds.isEmpty()` 時は `findByPublicProjectTrueOrderByIdAsc()` を呼ぶ分岐を必ず設けること。
- **インライン `confirm(...)` 置換時の既存テストアサーション（ARCH-M5）**: `WikiControllerTest` / `NewsControllerTest` 等で `onclick="return confirm` を直接文字列検証しているテストがあれば `data-confirm` 検証へ更新すること。
- **リファクタリングの原則**: 振る舞い（API 契約・画面機能・権限ルール）を一切変えず、構造改善のみを安全に行うこと。

## Open Questions

- 現時点で仕様上の未確定事項なし（段階的・後方互換維持の方針で安全に実施可能）。
