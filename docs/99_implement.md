# 実装状況一覧

対象仕様: `docs/01_overview.md`  
確認日: 2026-12-28

## サマリー

| 状況 | 件数 | 概要 |
| :--- | :---: | :--- |
| 実装済み | 14 | チケット基本機能・親子/関連、フィルタ・一括編集・CSV入出力、ガントチャート、カレンダー、ロードマップ、工数記録、工数集計・予実レポート、Wiki、ニュース、活動（アクティビティ）、リポジトリ連携、ロール権限制御、チケットテンプレート |
| 一部実装 | 7 | 添付ファイル（チケット添付済み）、カンバンボード（カンバン済み）、REST API、横断全文検索（6種別検索済み・Atom未実装）、プロジェクト管理、グループ、マイページ |
| 未実装 | 6 | 工数代理入力/CSV、フォーラム（掲示板）、メール通知/受信、カスタムフィールド、チャット連携、高度なレポート・分析 |

---

## 機能別の実装状況

### 1. チケット管理・進捗可視化

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **チケット作成・編集・履歴管理** | **実装済み** | トラッカー、ステータス、優先度、担当者（ユーザー／グループ）、開始予定日、期日、開始日（実績）、完了日（実績）、ステータス連動の開始日・完了日 JST 当日自動入力（却下除外・再完了時上書き・未来日の未入力正規化・単体/一括/CSV/親ロールアップ全経路対応）、予定工数・進捗率・境界値バリデーション、ウォッチャー、`@Version` 楽観ロック（`DDL/12`）、変更履歴・コメント（`issue_journals`：`IssueJournalRecorder` による差分記録共通化・日本語ラベル＆名称解決・担当者 1 行統合・説明簡潔表示・非公開親チケット権限フォールバック・コメント編集／削除［`DDL/09`、`updated_at` 表示］・横断検索用アンカー `#journal-{id}`）、説明欄・コメント欄のマークダウン描画および編集/プレビュー切替（`commonmark` + `jsoup` 許可リストサニタイズ、`POST /markdown/preview`） | — | `DDL/09_add_issue_journal_updated_at.sql`<br>`DDL/12_add_issue_version_and_indexes.sql`<br>`backend/.../entity/Issue.java`<br>`backend/.../service/IssueActualDateService.java`<br>`backend/.../service/IssueJournalRecorder.java`<br>`backend/.../service/IssueJournalFormatterService.java`<br>`backend/.../service/IssueStatusNames.java`<br>`backend/.../controller/IssueController.java`<br>`frontend/.../service/MarkdownRenderer.java`<br>`frontend/.../controller/MarkdownPreviewController.java`<br>`frontend/.../templates/issues/detail.html`<br>`frontend/.../templates/issues/form.html` |
| **親子チケット・関連チケット** | **実装済み** | 親子階層（`parent_id`）、2 段以上の親子循環参照防止（単体／CSV 一括）、プロジェクト横断認可チェック（全 4 経路の `parentId` 新規/変更時 `ISSUE_EDIT` 検証・単体 `versionId` 所属一致検証・`addRelation` 関連先閲覧権限検証）、子チケットからの親・祖先チケット自動反映（ステータス・予定工数合計・加重平均進捗率・却下除外・変化時履歴記録・子持ち親の 3 項目保護・編集画面読み取り専用）、チケット一覧での親子階層表示（`GET /api/issues?hierarchical=true`、親直下への子・孫再帰配置、`depth` 付与、インデント・`└` 記号・上限 5 段、循環参照安全処理）、親チケット番号入力時の題名プレビュー表示（`/issues/{id}/summary`）、関連チケットの追加・削除 | — | `backend/.../service/IssueRollupService.java`<br>`backend/.../service/IssueService.java`<br>`backend/.../service/IssueBulkCsvService.java`<br>`backend/.../controller/IssueController.java`<br>`frontend/.../templates/issues/list.html`<br>`frontend/.../templates/issues/form.html`<br>`frontend/.../templates/issues/bulk-form.html` |
| **フィルタ・一括編集・インポート／エクスポート** | **実装済み** | 複数条件での絞り込み（未クローズ既定 / すべて / 個別ステータス、`openOnly` API 対応、`IssueFilterParser` 共通化、`Pageable` 上限 500 制御）、検索条件のセッション保存・作業完了後自動復元（`SearchFilterSessionStore`）、チェックボックス選択による一括編集（`/issues/bulk-edit`、`POST /api/issues/batch-get` による一括取得 1 回化、`POST /api/issues/bulk-edit`、All-or-Nothing・履歴記録）、選択チケットの CSV エクスポート（UTF-8 BOM・日本語ヘッダー・数式無害化）、CSV 一括インポート（`/issues/import`、テンプレート提供・日英ヘッダー両対応・`CREATE_ONLY` / `UPSERT`・All-or-Nothing） | — | `backend/.../service/IssueBulkCsvService.java`<br>`backend/.../controller/IssueController.java`<br>`frontend/.../service/IssueCsvCodec.java`<br>`frontend/.../web/IssueFilterParser.java`<br>`frontend/.../web/SearchFilterSessionStore.java`<br>`frontend/.../templates/issues/list.html`<br>`frontend/.../templates/issues/bulk-edit.html`<br>`frontend/.../templates/issues/import.html` |
| **ガントチャート** | **実装済み** | 専用画面（`/gantt`）・専用 API（`GET /api/gantt`）および祝日マスタ（`holidays` テーブル・`/api/holidays`・管理者専用 `/admin/holidays`・2026〜2028 年初期祝日データ・年範囲検証）による工程表描画。共通ヘッダー・プロジェクト詳細からの導線、閲覧権限チェック（非公開プロジェクト `403` / 不在 `404`）、検索条件セッション保持、親子階層表示（開始予定日昇順・期日昇順・ID 昇順、視覚上限 5 段、折りたたみ／展開連動）、予定バー・進捗率・片側日付単日マーカー・2 段実績バー（初期 ON、ON/OFF でコンパクト表示切替、進行中実績の JST 当日延伸）、JST 基準の遅延強調（完了・却下除外）・今日ライン・週末および祝日・休日背景色＆名称ツールチップ、バージョン期日のマイルストーン帯・破線表示、日／週／月切替・前後期間移動・今日へ移動、表示件数選択（`20/50/100/200/500` 件、ガント既定 100・チケット一覧 `/issues` 既定 20）・超過警告表示、任意基準日対応のイナズマ線（進捗線）SVG オーバーレイ（初期 OFF、粒度・折りたたみ・実績 ON/OFF 追従）、ツールチップ・詳細画面遷移、Sticky 左ペインによる左右行高さ・縦スクロール完全同期 | ドラッグ＆ドロップによる日付編集、依存関係矢印の描画、クリティカルパス計算、PDF／画像エクスポート | `DDL/07_create_holidays.sql`<br>`backend/.../controller/GanttController.java`<br>`backend/.../controller/HolidayController.java`<br>`backend/.../service/GanttService.java`<br>`backend/.../service/HolidayService.java`<br>`frontend/.../controller/GanttController.java`<br>`frontend/.../controller/AdminHolidayController.java`<br>`frontend/.../templates/gantt/index.html`<br>`frontend/.../templates/admin/holidays.html`<br>`frontend/.../static/css/gantt.css`<br>`frontend/.../static/js/gantt-chart.js` |
| **カレンダー** | **実装済み** | 専用画面（`/calendar`）・専用 API（`GET /api/calendar`）を実装。JST 基準・日曜日始まりの月表示／週表示切替、日付マーカー方式（開始／期日／単日統合）、当日／週末／祝日名称／期限超過強調、バージョンマイルストーン表示＆ロードマップ遷移、7 条件絞り込み（既定未クローズ・期間移動時の条件維持・セッション保存復元）、共通ヘッダー・プロジェクト詳細からの導線、閲覧権限チェック（非公開プロジェクト除外・直接指定 `403`）、月表示 1 日最大 4 件折りたたみ＋「他 N 件」モーダル全件一覧、上限 500 件超過警告に対応 | ドラッグ＆ドロップによる期日変更、インライン新規起票 | `backend/.../controller/CalendarController.java`<br>`backend/.../service/CalendarService.java`<br>`frontend/.../controller/CalendarController.java`<br>`frontend/.../templates/calendar/index.html` |
| **ロードマップ** | **実装済み** | プロジェクト単位の専用ロードマップ画面（`/projects/{id}/roadmap`）・専用集約 API（`GET /api/projects/{id}/roadmap`）およびバージョン登録・管理機能。プロジェクト詳細からの導線、閲覧権限チェック（非公開 `403` / 不在 `404`）、バージョン期日昇順表示、完了済みバージョン表示切替、トラッカー絞り込み連動の件数・進捗率・工数再集計、却下除外の達成度平均進捗バー、JST 期日超過強調、予定／実績工数合計（子持ち親チケット除外による二重計上防止）・工数超過強調、配下チケット一覧（完了／却下の視覚区別・詳細遷移）、およびバージョン未設定未完了チケットの件数・折りたたみ一覧（最大 10 件） | 複数プロジェクト横断ロードマップ、画面からのバージョン編集／完了切替 UI（API `PUT` は実装済み） | `backend/.../controller/RoadmapController.java`<br>`backend/.../service/RoadmapService.java`<br>`frontend/.../controller/RoadmapController.java`<br>`frontend/.../templates/projects/roadmap.html`<br>`frontend/.../templates/projects/detail.html` |

---

### 2. 工数管理（時間管理）

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **作業時間（工数）の記録** | **実装済み** | プロジェクト・チケット・作業分類名・作業日・作業時間（境界値バリデーション）・コメントの記録、一覧表示（検索条件セッション保持・`Pageable` 上限 500）、更新（`issueId` 所属プロジェクト一致検証・移動先プロジェクト権限チェック）、削除 | — | `backend/.../controller/TimeEntryController.java`<br>`backend/.../service/TimeEntryService.java`<br>`frontend/.../controller/TimeEntryController.java`<br>`frontend/.../templates/time-entries/list.html` |
| **集計・レポート** | **実装済み** | 専用画面（`/time-entries/report`）・集計 API（`GET /api/time-entries/report`）・予実比較 API（`GET /api/time-entries/budget-report`）・簡易集計 API（`GET /api/time-entries/summary`）および CSV エクスポート（UTF-8 BOM・数式無害化）を実装。多軸集計（ユーザー／プロジェクト／トラッカー／作業分類／月次／チケット別）、予実比較（子持ち親チケット除外・超過強調・クローズ済み含む／含まない切替）、検索条件セッション保存、アクティブタブ限定 API 取得、閲覧権限フィルタ＆`JOIN FETCH` N+1 対策に対応 | — | `backend/.../controller/TimeReportController.java`<br>`backend/.../service/TimeReportService.java`<br>`backend/.../service/TimeEntryService.java`<br>`frontend/.../controller/TimeReportController.java`<br>`frontend/.../templates/time-entries/report.html` |
| **代理入力・CSVインポート** | **未実装** | — | 他ユーザー分の代理入力（`TimeEntryRequest` にユーザー指定なし）、CSV インポート | `backend/.../dto/TimeEntryRequest.java` |

---

### 3. 情報共有・ドキュメント管理

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **Wiki** | **実装済み** | プロジェクト単位の Wiki 機能（`wiki_pages` / `wiki_page_revisions` テーブル・`DDL/10_create_wiki_tables.sql`、`/api/projects/{id}/wiki/**`、`/projects/{id}/wiki/**`）。ページ一覧（本文除外軽量プロジェクション・キーワード検索・親子階層ツリー表示）、作成・編集（Markdown 描画＋共通プレビュー、親子循環参照防止、`@Version` 楽観ロック）、履歴一覧・版間差分表示・過去版復元、Markdown ファイルエクスポート、閲覧／編集権限チェック、活動タイムライン連携、横断検索対応 | Wiki ページ専用のファイル添付機能 | `DDL/10_create_wiki_tables.sql`<br>`backend/.../controller/WikiController.java`<br>`backend/.../service/WikiService.java`<br>`backend/.../repository/WikiPageRepository.java`<br>`frontend/.../controller/WikiController.java`<br>`frontend/.../templates/wiki/*.html` |
| **ニュース** | **実装済み** | プロジェクトニュースおよびシステム管理者専用のシステム全体のお知らせ（`project_id IS NULL`）機能（`news` / `news_comments` テーブル・`DDL/11_create_news_tables.sql`、`/api/news/**`、`/news/**`）。一覧（ピン留め優先・キーワード／スコープ検索・検索条件セッション保持・1 クエリ O(1) 権限判定）、作成・編集・削除（Markdown 描画＋共通 `/js/markdown-preview.js` プレビュー）、詳細画面コメント投稿／編集／削除、活動タイムライン（`NEWS_CREATED`）連携、マイページ上部サマリー直下への最新 5 件表示、横断検索対応 | — | `DDL/11_create_news_tables.sql`<br>`backend/.../controller/NewsController.java`<br>`backend/.../service/NewsService.java`<br>`frontend/.../controller/NewsController.java`<br>`frontend/.../controller/HomeController.java`<br>`frontend/.../templates/news/*.html` |
| **フォーラム（掲示板）** | **未実装** | — | トピック・スレッド議論機能全般 | — |
| **ファイル管理・添付ファイル** | **一部実装** | チケットへの画像・資料添付機能（`issue_attachments` テーブル・PostgreSQL `BYTEA` 保存・`DDL/08_create_issue_attachments.sql`、`/api/issues/{id}/attachments/**`、チケット詳細画面の添付一覧・画像インラインプレビュー［PNG/JPEG/GIF/WebP］・原本ダウンロード・削除・10MB/20件上限・許可拡張子検証・ファイル名無害化・`nosniff`・変更履歴自動記録・チケット削除連動のバルク DELETE 化・専用フロントエンドコントローラ分離） | プロジェクト単位ファイル共有、Wiki 添付 | `DDL/08_create_issue_attachments.sql`<br>`backend/.../controller/IssueAttachmentController.java`<br>`backend/.../service/IssueAttachmentService.java`<br>`frontend/.../controller/IssueAttachmentController.java`<br>`frontend/.../templates/issues/detail.html` |
| **活動（アクティビティ）** | **実装済み** | 専用画面（`/activities`）・集約 API（`GET /api/activities`）およびマイページ「最近の活動」（最新 10 件）を実装。全 8 イベント種別（チケット起票・変更履歴/コメント・工数記録・リポジトリコミット・添付ファイル・Wiki 作成/更新・ニュース投稿）の動的横断集約、JST 日付別グルーピング、プロジェクト・種別・期間（既定 30 日＋前後 30 日移動）絞り込み、非公開プロジェクト厳格除外（`AuthorizationService` 一元化・直接指定 `403`）、上限 100 件保護・超過通知に対応 | Atom フィード配信、リアルタイム自動更新 | `backend/.../controller/ActivityController.java`<br>`backend/.../service/ActivityService.java`<br>`frontend/.../controller/ActivityController.java`<br>`frontend/.../templates/activities/index.html`<br>`frontend/.../templates/index.html` |

---

### 4. 開発・外部連携・通知・自動化

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **リポジトリ連携** | **実装済み** | プロジェクト単位の GitHub リポジトリ連携設定（パブリック／プライベート PAT・Webhook シークレットの用途ラベル付き HMAC-SHA256 鍵導出＋AES-256-GCM 暗号化保存・本番シークレット fail-fast＆鍵分離・非管理者向け `webhookPath`/`lastWebhookMessage` マスク・接続テスト）、`POST /webhooks/github/{webhookToken}` による HMAC-SHA256 署名検証付きプッシュ Webhook 受信、対象ブランチ判定・冪等コミット保存・一覧表示（`/projects/{id}/repository`）、`#ID` チケット紐付け（`/issues/{id}` 関連コミット表示）、クローズ用キーワード（`fixes`/`closes`/`resolves #ID` 等）によるチケット自動完了化（進捗率 100%・開始日/完了日自動入力・親自動集計・履歴記録） | SVN / Mercurial / GitLab・PR 連携・ソースコードブラウザ | `backend/.../controller/ProjectRepositoryController.java`<br>`backend/.../controller/GitHubWebhookController.java`<br>`backend/.../service/GitHubWebhookService.java`<br>`backend/.../service/SecretCryptoService.java`<br>`frontend/.../controller/ProjectRepositoryController.java`<br>`frontend/.../templates/projects/repository.html` |
| **メール通知・メール受信** | **未実装** | — | メール送信通知、受信メールからのチケット作成・更新全般 | — |
| **REST API・Webhooks** | **一部実装** | JWT 認証付きの REST API（認証、ユーザー／グループ、プロジェクト、チケット／一括取得、ガントチャート、カレンダー、カンバン、ロードマップ、活動、工数／予実レポート、Wiki、ニュース、横断検索、テンプレート、祝日・マスタ）および `GlobalExceptionHandler` による統一 `ErrorResponse`（400/401/403/404/409/500） | イベント駆動の外部通知 Webhooks | `backend/.../controller/*.java`<br>`backend/.../exception/GlobalExceptionHandler.java` |
| **全文検索・Atomフィード** | **一部実装** | 6 種別横断検索機能（チケット・Wiki・チケットコメント・コミット・ニュース・ニュースコメント）を既存 DB のみ（JPA `Specification`＋LIKE エスケープ＋`root.fetch` N+1 解消）で実装。REST API（`GET /api/search`）・検索画面（`GET /search`）・共通ヘッダークイック検索欄、種別別ファセット総件数、タイトルのみ検索、HTML エスケープ先行 `<mark>` 強調表示、コメントアンカー直接ジャンプ（`#journal-{id}`）、検索条件セッション保持、非公開プロジェクト 100% 秘匿に対応 | Atom フィード配信（および専用全文検索エンジン連携） | `backend/.../controller/GlobalSearchController.java`<br>`backend/.../service/GlobalSearchService.java`<br>`frontend/.../controller/GlobalSearchController.java`<br>`frontend/.../service/SearchHighlightHelper.java`<br>`frontend/.../templates/search/index.html` |

---

### 5. プロジェクト・ユーザー・権限・カスタマイズ管理

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **プロジェクト管理** | **一部実装** | 複数プロジェクト作成・編集・削除、親子プロジェクト構造（`parent_id`、2 段以上循環参照防止）、ステータス管理（`ACTIVE` / `ARCHIVED` / `CLOSED`） | テンプレート的なプロジェクトコピー機能 | `backend/.../entity/Project.java`<br>`backend/.../service/ProjectService.java`<br>`frontend/.../templates/projects/form.html` |
| **ロール（役割）とアクセス制御** | **実装済み** | `roles` の権限識別子と `project_members` に基づくプロジェクト単位のアクセス制御、`AuthorizationService` による閲覧可能プロジェクト解決・権限判定の一元化、システム管理者判定（最後の有効システム管理者降格保護） | （補足）ロール自体の管理画面はなく DB 初期データ定義ベース | `backend/.../service/AuthorizationService.java`<br>`backend/.../entity/Role.java` |
| **グループ・認証連携・多言語対応** | **一部実装** | グループ管理画面（`/admin/groups`：管理者専用の一覧・作成・編集・削除・メンバー追加／除外）および API（`UserController`：メンバー同梱一覧・更新・削除時チケット担当解除・メンバー追加／除外）、チケットの担当グループ指定・絞り込み、マイページのグループ担当集計 | LDAP／外部認証連携、多言語対応（i18n） | `backend/.../controller/UserController.java`<br>`backend/.../service/UserService.java`<br>`backend/.../entity/UserGroup.java`<br>`frontend/.../controller/AdminGroupController.java`<br>`frontend/.../templates/admin/groups.html` |
| **カスタムフィールド** | **未実装** | — | 独自項目の定義・保持・画面表示全般 | — |
| **マイページ** | **一部実装** | トップページ（`/`）＋集約 API（`GET /api/mypage`・`GET /api/activities?limit=10`・`GET /api/news`）により、上部 4 サマリー（担当・期限超過・期限間近［7 日以内］・ウォッチ中）、最新ニュース（最新 5 件）、期限間近・期限超過チケット（関与分の重複排除・緊急度バッジ）、担当チケット（個人＋所属グループ担当・グループ名バッジ・期日昇順・「すべて見る」導線）、ウォッチ中チケット（更新日時降順）、プロジェクト一覧、最近のチケット、および最近の活動（最新 10 件＋「すべての活動を見る」導線）を表示。非公開プロジェクト閲覧権限の厳格除外、および初回システム管理者自動登録・未ログイン導線制御に対応 | ウィジェットのレイアウトカスタマイズ | `backend/.../controller/MyPageController.java`<br>`backend/.../service/MyPageService.java`<br>`backend/.../controller/ActivityController.java`<br>`backend/.../controller/NewsController.java`<br>`backend/.../controller/HealthController.java`<br>`backend/.../service/AuthService.java`<br>`frontend/.../controller/HomeController.java`<br>`frontend/.../templates/index.html` |

---

### 6. プラグインによる拡張（標準外の代表的機能）

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **カンバン／スクラムボード・バーンダウンチャート** | **一部実装** | 専用カンバンボード画面（`/kanban`）・専用 API（`GET /api/kanban`, `PATCH /api/kanban/issues/{id}/status`、`JdkClientHttpRequestFactory` による HTTP `PATCH` 送信）を実装。ステータスマスタ順の縦列表示、カード並び順（期日昇順→優先度順→更新日時降順→ID 昇順）、JST 期限超過強調、HTML5 ドラッグ＆ドロップ＋代替ステータスセレクトによる即時更新（変更履歴・実績日 JST 自動入力・親自動集計・親持ち子移動時の自動リロード・子持ち親保護・失敗時ロールバック）、6 条件絞り込み＆クローズ済み列表示切替（検索条件セッション保持）、共通ヘッダー・プロジェクト詳細からの導線、閲覧／編集権限検証、上限 500 件超過警告に対応 | スプリント管理、バーンダウンチャート、WIP 上限、スイムレーン | `backend/.../controller/KanbanController.java`<br>`backend/.../service/KanbanService.java`<br>`frontend/.../controller/KanbanController.java`<br>`frontend/.../templates/kanban/index.html` |
| **チケットテンプレート** | **実装済み** | テンプレートの CRUD・複製・複数行説明・明細上下並び替え、一括起票（共通開始日指定・明細プレビュー・個別調整・親子セット起票・`{{変数名}}` 展開＆展開後 255 文字長検証・UI 送信中ガード＋セッションワンタイムトークンによる二重登録防止）、通常新規起票（`/issues/new`）からのテンプレート適用 | — | `backend/.../controller/IssueTemplateController.java`<br>`backend/.../service/IssueTemplateService.java`<br>`frontend/.../controller/IssueTemplateController.java`<br>`frontend/.../templates/issues/bulk-form.html` |
| **チャット連携** | **未実装** | — | Slack / Teams / Google Chat / Chatwork 等への通知連携全般 | — |
| **高度なレポート・分析** | **未実装** | — | EVM、コスト管理、リソース配分、カスタムダッシュボード全般 | — |

---

## 補足（`01_overview.md` 記載外の実装済み機能・品質基盤）

- **管理者によるパスワード初期化**: システム管理者向けのユーザー一覧画面から対象ユーザーのパスワードを初期化する機能が実装済み（`frontend/.../controller/AdminUserController.java`, `backend/.../controller/UserController.java`）。
- **ユーザー自身のプロフィール・パスワード・下位ロール変更**: ヘッダーのユーザー名リンク（`/profile`）から基本情報編集、パスワード変更、システム権限の自己降格（最後の有効システム管理者保護付き）、および参加プロジェクトの同等以下ロール追加を行う機能が実装済み（`frontend/.../controller/ProfileController.java`, `backend/.../controller/UserController.java`）。
- **検索条件のセッション保存・作業完了後自動復元**: 検索条件付き各画面（チケット一覧・ガントチャート・カレンダー・カンバン・工数一覧・工数レポート・ニュース一覧・横断検索・活動履歴）で検索条件をセッションへ保存し、作業完了後に自動復元する機能が実装済み（`frontend/.../web/SearchFilterSessionStore.java`）。
- **セキュリティ・堅牢性・性能・保守性基盤（レビュー指摘対応 Step 1〜4 完了）**:
  - **セキュリティ**: 既定ログレベル `INFO` 化＋汎用機密 JSON キーマスク＋バイナリログ除外（`HttpLoggingFilter` / `RestClientLoggingInterceptor`）、ログイン／登録時のセッション ID ローテーション（`changeSessionId()`）＆ログアウト・401 時 `session.invalidate()`、401 専用例外（`UnauthorizedSessionException`）、`BackendApiClient` URI ビルダー統一、削除済みユーザー JWT の未認証フォールバック、本番シークレット fail-fast＆鍵分離。
  - **性能・堅牢性**: `JdkClientHttpRequestFactory`（接続 5 秒・読取 30 秒）＆通信断 503 変換、`@ControllerAdvice` による全画面 `currentUser` 自動注入、`hibernate.default_batch_fetch_size: 50`、派生削除の単一バルク DELETE 化、DB インデックス 11 本追加（`DDL/12_add_issue_version_and_indexes.sql`）、`RestClientExecutor` 分離、`confirm-action.js` によるインライン確認ダイアログ外出し。
  - **品質ゲート・仕様アーカイブ**: Maven `-Xlint`/`-Werror`・Checkstyle・Spotless・SpotBugs（努力目標）を整備。過去の機能仕様書（001〜034）は `docs/archive/specs_001_034.md`、バグ・レビュー対応履歴は `docs/archive/bugs_archive.md` へ統合アーカイブ済み。
