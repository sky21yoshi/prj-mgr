# 実装状況一覧

対象仕様: `docs/01_overview.md`  
確認日: 2026-12-23

## サマリー

| 状況 | 件数 | 概要 |
| :--- | :---: | :--- |
| 実装済み | 11 | チケット基本機能・親子/関連、フィルタ・一括編集・CSV入出力、ガントチャート、カレンダー、ロードマップ、活動（アクティビティ）、工数記録、リポジトリ連携、ロール権限制御、チケットテンプレート |
| 一部実装 | 8 | 添付ファイル（チケット添付済み）、カンバンボード（カンバン済み）、工数集計、REST API、検索、プロジェクト管理、グループ、マイページ |
| 未実装 | 8 | 工数代理入力/CSV、Wiki/ニュース/フォーラム、メール通知/チャット連携、カスタムフィールド、高度なレポート等 |

---

## 機能別の実装状況

### 1. チケット管理・進捗可視化

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **チケット作成・編集・履歴管理** | **実装済み** | トラッカー、ステータス、優先度、担当者（ユーザー／グループ）、開始予定日、期日、開始日（実績）、完了日（実績）、ステータス連動の開始日・完了日 JST 当日自動入力（却下除外・再完了時上書き・未来日の未入力正規化・単体/一括/CSV/親ロールアップ全経路対応）、予定工数、進捗率、ウォッチャー、変更履歴・コメント（`issue_journals`：単体編集の全 15 項目差分記録・過去履歴を含む日本語ラベル＆名称解決・担当者 1 行統合・説明簡潔表示・非公開親チケット権限フォールバック）、説明欄・コメント欄のマークダウン描画および編集/プレビュー切替（`commonmark` + `jsoup` 許可リストサニタイズ、`POST /markdown/preview`） | — | `backend/.../entity/Issue.java`<br>`backend/.../service/IssueActualDateService.java`<br>`backend/.../controller/IssueController.java`<br>`backend/.../service/IssueJournalFormatterService.java`<br>`frontend/.../service/MarkdownRenderer.java`<br>`frontend/.../controller/MarkdownPreviewController.java`<br>`frontend/.../templates/issues/detail.html`<br>`frontend/.../templates/issues/form.html` |
| **親子チケット・関連チケット** | **実装済み** | 親子階層（`parent_id`）、プロジェクト横断認可チェック（全 4 経路の `parentId` 新規/変更時 `ISSUE_EDIT` 検証・単体 `versionId` 所属一致検証・`addRelation` 関連先閲覧権限検証）、子チケットからの親・祖先チケット自動反映（ステータス・予定工数合計・加重平均進捗率・却下除外・変化時履歴記録・子持ち親の 3 項目保護・編集画面読み取り専用）、チケット一覧での親子階層表示（`GET /api/issues?hierarchical=true`、親直下への子・孫再帰配置、`depth` 付与、インデント・`└` 記号・上限 5 段、循環参照安全処理）、親チケット番号入力時の題名プレビュー表示（`/issues/{id}/summary`）、関連チケットの追加・削除 | — | `backend/.../service/IssueRollupService.java`<br>`backend/.../service/IssueService.java`<br>`backend/.../service/IssueBulkCsvService.java`<br>`backend/.../controller/IssueController.java`<br>`frontend/.../templates/issues/list.html`<br>`frontend/.../templates/issues/form.html`<br>`frontend/.../templates/issues/bulk-form.html` |
| **フィルタ・一括編集・インポート／エクスポート** | **実装済み** | 複数条件での絞り込み（未クローズ既定 / すべて / 個別ステータス、`openOnly` API 対応）、チェックボックス選択による一括編集（`/issues/bulk-edit`、`POST /api/issues/bulk-edit`、All-or-Nothing・履歴記録）、選択チケットの CSV エクスポート（UTF-8 BOM・日本語ヘッダー・数式無害化）、CSV 一括インポート（`/issues/import`、テンプレート提供・日英ヘッダー両対応・`CREATE_ONLY` / `UPSERT`・All-or-Nothing） | — | `backend/.../service/IssueBulkCsvService.java`<br>`backend/.../controller/IssueController.java`<br>`frontend/.../service/IssueCsvCodec.java`<br>`frontend/.../templates/issues/list.html`<br>`frontend/.../templates/issues/bulk-edit.html`<br>`frontend/.../templates/issues/import.html` |
| **ガントチャート** | **実装済み** | 専用画面（`/gantt`）・専用 API（`GET /api/gantt`）および祝日マスタ（`holidays` テーブル・`/api/holidays`・管理者専用 `/admin/holidays`・2026〜2028 年初期祝日データ）による工程表描画。共通ヘッダー・プロジェクト詳細からの導線、閲覧権限チェック（非公開プロジェクト `403` / 不在 `404`）、親子階層表示（開始予定日昇順・期日昇順・ID 昇順、視覚上限 5 段、折りたたみ／展開連動）、予定バー・進捗率・片側日付単日マーカー・2 段実績バー（初期 ON、ON/OFF でコンパクト表示切替、進行中実績の JST 当日延伸）、JST 基準の遅延強調（完了・却下除外）・今日ライン・週末および祝日・休日背景色＆名称ツールチップ、バージョン期日のマイルストーン帯・破線表示、日／週／月切替・前後期間移動・今日へ移動、表示件数選択（`20/50/100/200/500` 件、ガント既定 100・チケット一覧 `/issues` 既定 20）・超過警告表示、任意基準日対応のイナズマ線（進捗線）SVG オーバーレイ（初期 OFF、粒度・折りたたみ・実績 ON/OFF 追従）、ツールチップ・詳細画面遷移、Sticky 左ペインによる左右行高さ・縦スクロール完全同期 | ドラッグ＆ドロップによる日付編集、依存関係矢印の描画、クリティカルパス計算、PDF／画像エクスポート | `DDL/07_create_holidays.sql`<br>`backend/.../controller/GanttController.java`<br>`backend/.../controller/HolidayController.java`<br>`backend/.../service/GanttService.java`<br>`backend/.../service/HolidayService.java`<br>`frontend/.../controller/GanttController.java`<br>`frontend/.../controller/AdminHolidayController.java`<br>`frontend/.../templates/gantt/index.html`<br>`frontend/.../templates/admin/holidays.html`<br>`frontend/.../static/css/gantt.css`<br>`frontend/.../static/js/gantt-chart.js` |
| **カレンダー** | **実装済み** | 専用画面（`/calendar`）・専用 API（`GET /api/calendar`）を実装。JST 基準・日曜日始まりの月表示／週表示切替、日付マーカー方式（開始／期日／単日統合）、当日／週末／祝日名称／期限超過強調、バージョンマイルストーン表示＆ロードマップ遷移、7 条件絞り込み（既定未クローズ・期間移動時の条件維持）、共通ヘッダー・プロジェクト詳細からの導線、閲覧権限チェック（非公開プロジェクト除外・直接指定 `403`）、月表示 1 日最大 4 件折りたたみ＋「他 N 件」モーダル全件一覧、上限 500 件超過警告に対応 | ドラッグ＆ドロップによる期日変更、インライン新規起票 | `backend/.../controller/CalendarController.java`<br>`backend/.../service/CalendarService.java`<br>`frontend/.../controller/CalendarController.java`<br>`frontend/.../templates/calendar/index.html` |
| **ロードマップ** | **実装済み** | プロジェクト単位の専用ロードマップ画面（`/projects/{id}/roadmap`）・専用集約 API（`GET /api/projects/{id}/roadmap`）およびバージョン登録・管理機能。プロジェクト詳細からの導線、閲覧権限チェック（非公開 `403` / 不在 `404`）、バージョン期日昇順表示、完了済みバージョン表示切替、トラッカー絞り込み連動の件数・進捗率・工数再集計、却下除外の達成度平均進捗バー、JST 期日超過強調、予定／実績工数合計・工数超過強調、配下チケット一覧（完了／却下の視覚区別・詳細遷移）、およびバージョン未設定未完了チケットの件数・折りたたみ一覧（最大 10 件） | 複数プロジェクト横断ロードマップ | `backend/.../controller/RoadmapController.java`<br>`backend/.../service/RoadmapService.java`<br>`frontend/.../controller/RoadmapController.java`<br>`frontend/.../templates/projects/roadmap.html`<br>`frontend/.../templates/projects/detail.html` |

---

### 2. 工数管理（時間管理）

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **作業時間（工数）の記録** | **実装済み** | プロジェクト・チケット・作業分類名・作業日・作業時間・コメントの記録、一覧表示、削除（API では更新も可） | — | `backend/.../controller/TimeEntryController.java`<br>`frontend/.../controller/TimeEntryController.java`<br>`frontend/.../templates/time-entries/list.html` |
| **集計・レポート** | **一部実装** | プロジェクト・期間（API ではチケット・ユーザーも）条件での件数・合計時間集計（`GET /api/time-entries/summary`） | トラッカー単位の集計、予定工数と実績工数の比較レポート | `backend/.../service/TimeEntryService.java`<br>`frontend/.../templates/time-entries/list.html` |
| **代理入力・CSVインポート** | **未実装** | — | 他ユーザー分の代理入力（`TimeEntryRequest` にユーザー指定なし）、CSV インポート | `backend/.../dto/TimeEntryRequest.java` |

---

### 3. 情報共有・ドキュメント管理

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **Wiki** | **未実装** | — | ページ作成・共同編集・履歴・差分・エクスポート全般 | — |
| **ニュース** | **未実装** | — | お知らせ掲載・コメント機能全般 | — |
| **フォーラム（掲示板）** | **未実装** | — | トピック・スレッド議論機能全般 | — |
| **ファイル管理・添付ファイル** | **一部実装** | チケットへの画像・資料添付機能（`issue_attachments` テーブル・PostgreSQL `BYTEA` 保存・`DDL/08_create_issue_attachments.sql`、`/api/issues/{id}/attachments/**`、チケット詳細画面の添付一覧・画像インラインプレビュー［PNG/JPEG/GIF/WebP］・原本ダウンロード・削除・10MB/20件上限・許可拡張子検証・ファイル名無害化・`nosniff`・変更履歴自動記録・チケット削除連動） | プロジェクト単位ファイル共有、Wiki 添付 | `DDL/08_create_issue_attachments.sql`<br>`backend/.../controller/IssueAttachmentController.java`<br>`backend/.../service/IssueAttachmentService.java`<br>`frontend/.../controller/IssueController.java`<br>`frontend/.../templates/issues/detail.html` |
| **活動（アクティビティ）** | **実装済み** | 専用画面（`/activities`）・集約 API（`GET /api/activities`）およびマイページ「最近の活動」（最新 10 件）を実装。既存 4 テーブル（チケット起票・変更履歴/コメント・工数記録・リポジトリコミット）からの動的横断集約、JST 日付別グルーピング、プロジェクト・種別・期間（既定 30 日＋前後 30 日移動）絞り込み、非公開プロジェクト厳格除外（全体除外・直接指定 `403`）、上限 100 件保護・超過通知に対応 | Atom フィード配信、リアルタイム自動更新 | `backend/.../controller/ActivityController.java`<br>`backend/.../service/ActivityService.java`<br>`frontend/.../controller/ActivityController.java`<br>`frontend/.../templates/activities/index.html`<br>`frontend/.../templates/index.html` |

---

### 4. 開発・外部連携・通知・自動化

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **リポジトリ連携** | **実装済み** | プロジェクト単位の GitHub リポジトリ連携設定（パブリック／プライベート PAT・Webhook シークレットの AES-256-GCM 暗号化保存・平文非露出・接続テスト）、`POST /webhooks/github/{webhookToken}` による HMAC-SHA256 署名検証付きプッシュ Webhook 受信、対象ブランチ判定・冪等コミット保存・一覧表示（`/projects/{id}/repository`）、`#ID` チケット紐付け（`/issues/{id}` 関連コミット表示）、クローズ用キーワード（`fixes`/`closes`/`resolves #ID` 等）によるチケット自動完了化（進捗率 100%・開始日/完了日自動入力・親自動集計・履歴記録） | SVN / Mercurial / GitLab・PR 連携・ソースコードブラウザ | `backend/.../controller/ProjectRepositoryController.java`<br>`backend/.../controller/GitHubWebhookController.java`<br>`backend/.../service/GitHubWebhookService.java`<br>`backend/.../service/SecretCryptoService.java`<br>`frontend/.../controller/ProjectRepositoryController.java`<br>`frontend/.../templates/projects/repository.html` |
| **メール通知・メール受信** | **未実装** | — | メール送信通知、受信メールからのチケット作成・更新全般 | — |
| **REST API・Webhooks** | **一部実装** | JWT 認証付きの REST API（認証、ユーザー／グループ、プロジェクト、チケット、ガントチャート、工数、テンプレート、マスタ） | イベント駆動の Webhooks | `backend/.../controller/*.java` |
| **全文検索・Atomフィード** | **一部実装** | チケット一覧の `keyword` 検索 | 複数機能をまたぐ横断全文検索、Atom フィード配信 | `backend/.../service/IssueService.java` |

---

### 5. プロジェクト・ユーザー・権限・カスタマイズ管理

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **プロジェクト管理** | **一部実装** | 複数プロジェクト作成・編集・削除、親子プロジェクト構造（`parent_id`）、ステータス管理（`ACTIVE` / `ARCHIVED` / `CLOSED`） | テンプレート的なプロジェクトコピー機能 | `backend/.../entity/Project.java`<br>`backend/.../service/ProjectService.java`<br>`frontend/.../templates/projects/form.html` |
| **ロール（役割）とアクセス制御** | **実装済み** | `roles` の権限識別子と `project_members` に基づくプロジェクト単位のアクセス制御、システム管理者判定 | （補足）ロール自体の管理画面はなく DB 初期データ定義ベース | `backend/.../service/AuthorizationService.java`<br>`backend/.../entity/Role.java` |
| **グループ・認証連携・多言語対応** | **一部実装** | グループ管理画面（`/admin/groups`：管理者専用の一覧・作成・編集・削除・メンバー追加／除外）および API（`UserController`：メンバー同梱一覧・更新・削除時チケット担当解除・メンバー追加／除外）、チケットの担当グループ指定・絞り込み、マイページのグループ担当集計 | LDAP／外部認証連携、多言語対応（i18n） | `backend/.../controller/UserController.java`<br>`backend/.../service/UserService.java`<br>`backend/.../entity/UserGroup.java`<br>`frontend/.../controller/AdminGroupController.java`<br>`frontend/.../templates/admin/groups.html` |
| **カスタムフィールド** | **未実装** | — | 独自項目の定義・保持・画面表示全般 | — |
| **マイページ** | **一部実装** | トップページ（`/`）＋集約 API（`GET /api/mypage`・`GET /api/activities?limit=10`）により、上部 4 サマリー（担当・期限超過・期限間近［7 日以内］・ウォッチ中）、期限間近・期限超過チケット（関与分の重複排除・緊急度バッジ）、担当チケット（個人＋所属グループ担当・グループ名バッジ・期日昇順・「すべて見る」導線）、ウォッチ中チケット（更新日時降順）、プロジェクト一覧、最近のチケット、および最近の活動（最新 10 件＋「すべての活動を見る」導線）を表示。非公開プロジェクト閲覧権限の厳格除外、および初回システム管理者自動登録・未ログイン導線制御に対応 | ウィジェットのレイアウトカスタマイズ | `backend/.../controller/MyPageController.java`<br>`backend/.../service/MyPageService.java`<br>`backend/.../controller/ActivityController.java`<br>`backend/.../controller/HealthController.java`<br>`backend/.../service/AuthService.java`<br>`frontend/.../controller/HomeController.java`<br>`frontend/.../templates/index.html` |

---

### 6. プラグインによる拡張（標準外の代表的機能）

| 機能 | 状況 | 実装済み内容 | 未実装・不足点 | 主な関連ファイル |
| :--- | :--- | :--- | :--- | :--- |
| **カンバン／スクラムボード・バーンダウンチャート** | **一部実装** | 専用カンバンボード画面（`/kanban`）・専用 API（`GET /api/kanban`, `PATCH /api/kanban/issues/{id}/status`）を実装。ステータスマスタ順の縦列表示、カード並び順（期日昇順→優先度順→更新日時降順→ID 昇順）、JST 期限超過強調、HTML5 ドラッグ＆ドロップ＋代替ステータスセレクトによる即時更新（変更履歴・実績日 JST 自動入力・親自動集計・親持ち子移動時の自動リロード・子持ち親保護・失敗時ロールバック）、6 条件絞り込み＆クローズ済み列表示切替、共通ヘッダー・プロジェクト詳細からの導線、閲覧／編集権限検証、上限 500 件超過警告に対応 | スプリント管理、バーンダウンチャート、WIP 上限、スイムレーン | `backend/.../controller/KanbanController.java`<br>`backend/.../service/KanbanService.java`<br>`frontend/.../controller/KanbanController.java`<br>`frontend/.../templates/kanban/index.html` |
| **チケットテンプレート** | **実装済み** | テンプレートの CRUD・複製・複数行説明・明細上下並び替え、一括起票（共通開始日指定・明細プレビュー・個別調整・親子セット起票・`{{変数名}}` 展開）、通常新規起票（`/issues/new`）からのテンプレート適用 | — | `backend/.../controller/IssueTemplateController.java`<br>`backend/.../service/IssueTemplateService.java`<br>`frontend/.../controller/IssueTemplateController.java`<br>`frontend/.../templates/issues/bulk-form.html` |
| **チャット連携** | **未実装** | — | Slack / Teams / Google Chat / Chatwork 等への通知連携全般 | — |
| **高度なレポート・分析** | **未実装** | — | EVM、コスト管理、リソース配分、カスタムダッシュボード全般 | — |

---

## 補足（`01_overview.md` 記載外の実装済み機能）

- **管理者によるパスワード初期化**: システム管理者向けのユーザー一覧画面から対象ユーザーのパスワードを初期化する機能が実装済み（`frontend/.../controller/AdminUserController.java`, `backend/.../controller/UserController.java`）。
- **ユーザー自身のプロフィール・パスワード・下位ロール変更**: ヘッダーのユーザー名リンク（`/profile`）から基本情報編集、パスワード変更、システム権限の自己降格、および参加プロジェクトの同等以下ロール追加を行う機能が実装済み（`frontend/.../controller/ProfileController.java`, `backend/.../controller/UserController.java`）。
- **ニュース（お知らせ）＋マイページ連携**: プロジェクトニュースおよびシステム管理者専用のシステム全体のお知らせ（`project_id IS NULL`）の投稿・一覧（ピン留め優先・キーワード/スコープ検索・検索条件保持）・詳細（Markdown サニタイズ描画・コメント投稿/編集/削除）・活動タイムライン（`NEWS_CREATED`）連携およびマイページ上部サマリー直下への最新 5 件自動表示を実装済み（`DDL/11_create_news_tables.sql`, `backend/.../service/NewsService.java`, `backend/.../controller/NewsController.java`, `frontend/.../controller/NewsController.java`, `frontend/.../controller/HomeController.java`）。
- **横断検索（6 種別一括検索）**: チケット・Wiki・チケットコメント・コミット・ニュース・ニュースコメントの 6 種別を既存 DB のみ（JPA `Specification`＋LIKE エスケープ）で横断検索する REST API（`GET /api/search`）および検索画面（`GET /search`＋共通ヘッダークイック検索欄、種別別ファセット総件数、タイトルのみ検索、HTML エスケープ先行 `<mark>` 強調表示、セッション検索条件保持、非公開プロジェクト 100% 秘匿）を実装済み（`backend/.../service/GlobalSearchService.java`, `frontend/.../controller/GlobalSearchController.java`, `frontend/.../service/SearchHighlightHelper.java`）。
