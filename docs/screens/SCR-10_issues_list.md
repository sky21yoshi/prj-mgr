[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-10: チケット一覧 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-10` |
| 画面名 | チケット一覧 |
| URL・HTTP メソッド | `GET /issues`（一覧表示・検索・ページング）<br>`POST /issues/export`（選択チケット CSV エクスポート） |
| テンプレートパス | `frontend/src/main/resources/templates/issues/list.html` |
| 関連静的リソース | `frontend/src/main/resources/static/js/issue-list-selection.js`<br>`frontend/src/main/resources/static/css/style.css` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.IssueController`（`list`, `exportCsv`） |
| 認証・権限要件 | ログイン必須（セッション内 JWT 必須。未認証時は `/login` へリダイレクト）。<br>表示対象はシステム管理者なら全プロジェクト、一般ユーザーは公開プロジェクトまたは自身がメンバーとして所属するプロジェクトのチケットのみ。 |
| 概要 | 閲覧可能なチケットをプロジェクト・トラッカー・ステータス・優先度・統合担当者・キーワードで絞り込み、親子階層順（インデント表示）かつ 20 件／ページで一覧表示する画面。チェックボックス選択による一括編集遷移・CSV エクスポート、新規起票・テンプレート一括起票・CSV インポートへの導線を提供する。 |

---

## 2. レイアウト構成

![SCR-10: チケット一覧 詳細設計書](images/SCR-10_issues_list.png)

### 主要セクション解説

1. **ページヘッダー（`.page-header`）**: 画面タイトル「チケット一覧」と右寄せのアクションボタン群（`CSVインポート`、`テンプレート一括起票`、`新規チケット起票`）。いずれも現在絞り込み中の `projectId` をクエリパラメータとして引き継ぐ。
2. **検索フィルタフォーム（`form.form-inline`）**: 6 種類の絞り込み条件（プロジェクト・トラッカー・ステータス・優先度・担当者・キーワード）と「絞り込み」「リセット」を横並び（折り返し可）で配置。
3. **一括操作バー（`.bulk-action-bar`）**: チケットが 1 件以上表示されている場合のみ表示。左側に選択件数（`N 件選択中`）、右側に「一括編集」「CSVエクスポート」の 2 つのフォームボタンを配置。
4. **チケット一覧テーブル**: 13 列構成（選択チェックボックス、`#`、プロジェクト、トラッカー、ステータス、優先度、題名、担当者、開始予定日、期日、開始日、完了日、進捗。横スクロール対応）。親子階層構造（`depth > 0`）の行には薄い背景色（`.issue-row-child`）と左インデント（`--issue-depth`、最大 5 段）および階層記号 `└` を表示する。
5. **ページネーション（`.pagination`）**: 総ページ数（`issuePage.totalPages`）が 2 以上の場合のみ表示。全検索条件を維持したまま前後ページへ遷移する。

---

## 3. 項目定義

### 3.1 検索フィルタ項目

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| プロジェクト | `name="projectId"`<br>`id="f-project"` | `<select>` | 任意 | `""`（すべて） | 閲覧可能なプロジェクト ID（Long） | クエリ `projectId` 指定時は該当項目を選択状態にする |
| トラッカー | `name="trackerId"`<br>`id="f-tracker"` | `<select>` | 任意 | `""`（すべて） | トラッカーマスタ ID（Long） | `masters.trackers` を一覧表示 |
| ステータス | `name="statusId"`<br>`id="f-status"` | `<select>` | 任意 | `"open"`（未クローズ） | `"open"` / `"all"` / 正の整数ステータス ID | 未指定・空文字時はコントローラ側で既定 `"open"`（`openOnly=true`）を適用。個別選択肢は `masters.statuses` |
| 優先度 | `name="priorityId"`<br>`id="f-priority"` | `<select>` | 任意 | `""`（すべて） | 優先度マスタ ID（Long） | `masters.priorities` を一覧表示 |
| 担当者（統合） | `name="assignee"`<br>`id="f-assignee"` | `<select>` | 任意 | `""`（すべて） | `""` / `"unassigned"` / `"user:<id>"` / `"group:<id>"`（ID は正の整数） | `<optgroup label="ユーザー">` に `displayName (@username)`、`<optgroup label="グループ">` にグループ名を表示。旧クエリ `assigneeGroupId` も後方互換として受理 |
| キーワード | `name="keyword"`<br>`id="f-kw"` | `<input type="text">` | 任意 | `""` | 任意文字列（プレースホルダ: `題名・説明`） | 題名・説明に対する大文字小文字非区別の部分一致検索 |
| 表示件数 | `name="size"`<br>`id="f-size"` | `<select>` | 任意 | `20` | `20` / `50` / `100` / `200` / `500`（許容外は `20` へ補正） | 1 ページあたりの表示件数。ページ送りリンクにも `size` を引き継ぎ、リセット時は `20` へ復帰 |

### 3.2 一括操作・一覧テーブル表示項目

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| 選択件数表示 | `id="issue-selected-count"` | `<span>` | - | `0 件選択中` | - | チケット 1 件以上時のみ表示。JS でリアルタイム更新 |
| 全選択チェックボックス | `id="issue-select-all"` | `<input type="checkbox">` | - | 未チェック | - | 表示中ページの全行を一括選択／解除。一部選択時は `indeterminate = true` |
| 行選択チェックボックス | `class="issue-select-checkbox"`<br>`value="${i.id}"` | `<input type="checkbox">` | - | 未チェック | 値はチケット ID | `aria-label="チケット #<id> を選択"` |
| 選択 ID 送信コンテナ | `class="selected-ids-container"`<br>内部生成 `name="issueIds"` | `<input type="hidden">`（動的生成） | 1 件以上 | - | 正の整数 ID リスト（サーバー側で重複排除） | 「一括編集」「CSVエクスポート」フォーム送信時に JS で動的生成 |
| `#`（チケット番号） | - | テキスト | - | `i.id` | - | チケット ID |
| プロジェクト | - | テキスト | - | `i.projectName` | - | 所属プロジェクト名 |
| トラッカー | - | バッジ（`.badge`） | - | `i.trackerName` | - | トラッカー名 |
| ステータス | - | バッジ（`.badge`） | - | `i.statusName` | - | ステータス名 |
| 優先度 | - | テキスト | - | `i.priorityName` | - | 優先度名 |
| 題名（階層表示） | `class="issue-subject-cell"`<br>`data-depth="${i.depth}"` | リンク（`<a>`） | - | `i.subject` | - | 遷移先 `/issues/{id}`。`depth > 0` の行は `.issue-row-child` 付与、`--issue-depth` に `i.visualDepth()`（最大 5 段、`depth * 1.25rem` 左パディング）を設定し、記号 `└` を前置 |
| 担当者 | - | テキスト / バッジ | - | 排他表示 | - | 個人設定あり: `i.assigneeName`、グループのみ: バッジ `グループ: <assigneeGroupName>`、両方未設定: `-` |
| 開始予定日 | - | テキスト | - | `i.startDate` または `-` | `YYYY-MM-DD` 形式 | 未設定時は `-` |
| 期日 | - | テキスト | - | `i.dueDate` または `-` | `YYYY-MM-DD` 形式 | 未設定時は `-` |
| 開始日 | - | テキスト | - | `i.actualStartDate` または `-` | `YYYY-MM-DD` 形式 | 実績開始日。未設定時は `-` |
| 完了日 | - | テキスト | - | `i.actualEndDate` または `-` | `YYYY-MM-DD` 形式 | 実績完了日。未設定時は `-` |
| 進捗 | - | テキスト | - | `i.doneRatio + '%'` | `0%` 〜 `100%` | パーセント表記 |
| ページ表示 | - | テキスト | - | `ページ <number+1> / <totalPages>` | - | `issuePage.totalPages > 1` の場合のみ表示 |

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | 処理フロー / JS 動作 | 遷移先 / 結果 |
| :--- | :--- | :--- | :--- |
| 新規チケット起票 | `新規チケット起票` ボタン | 現在選択中の `projectId` を付与して遷移 | `GET /issues/new?projectId={projectId}`（SCR-11） |
| テンプレート一括起票 | `テンプレート一括起票` ボタン | 現在選択中の `projectId` を付与して遷移 | `GET /issues/bulk-new?projectId={projectId}`（SCR-13） |
| CSV インポート | `CSVインポート` ボタン | 現在選択中の `projectId` を付与して遷移 | `GET /issues/import?projectId={projectId}`（SCR-15） |
| 絞り込み検索 | `絞り込み` ボタン（submit） | フォーム値をクエリパラメータとして `GET /issues` 送信（`page` は既定 `0` にリセット） | `GET /issues?...`（SCR-10 再描画） |
| 検索リセット | `リセット` リンク | クエリパラメータなしで遷移。ステータスは既定の「未クローズ（`open`）」に戻る | `GET /issues`（SCR-10 初期状態） |
| 題名クリック | 題名リンク | 該当チケットの詳細画面へ遷移 | `GET /issues/{id}`（SCR-12） |
| 行チェックボックス変更 | `.issue-select-checkbox` (`change`) | `issue-list-selection.js` が選択件数を再計算し、`#issue-selected-count` を更新。0 件なら一括編集・CSV エクスポートボタンを `disabled` にし、全選択チェックボックスの `checked` / `indeterminate` を同期 | 画面内 UI 更新 |
| 全選択チェックボックス変更 | `#issue-select-all` (`change`) | 表示中ページの全 `.issue-select-checkbox` の `checked` を一括同期し、`updateUi()` を実行 | 画面内 UI 更新 |
| 一括編集 | `一括編集` ボタン（`#issue-bulk-edit-nav-form` submit） | JS で選択件数 0 件なら `preventDefault()`。1 件以上なら `.selected-ids-container` に `name="issueIds"` の hidden 要素を選択分生成して `GET` 送信 | `GET /issues/bulk-edit?issueIds=...`（SCR-14） |
| CSV エクスポート | `CSVエクスポート` ボタン（`#issue-csv-export-form` submit） | JS で選択件数 0 件なら `preventDefault()`。1 件以上なら hidden `issueIds` を生成して `POST /issues/export` 送信。サーバー側でバックエンド取得後、`IssueCsvCodec.encodeExport` で UTF-8 BOM 付き CSV を生成 | `issues-yyyyMMdd-HHmmss.csv` ダウンロード（`text/csv;charset=UTF-8`） |
| ページング | `前へ` / `次へ` リンク | 現在の検索条件（`projectId`, `statusId`, `trackerId`, `priorityId`, `assignee`, `keyword`）と `page ± 1` を付与して遷移 | `GET /issues?...&page={n}`（SCR-10 再描画） |

---

## 5. 連携 API・データ入出力

### 5.1 初期表示・検索時（`GET /issues`）

| 呼び出し API | HTTP | 用途 | 主なリクエストパラメータ / レスポンス項目 |
| :--- | :---: | :--- | :--- |
| `/api/masters` | `GET` | フィルタ用マスタ取得 | レスポンス: `trackers`, `statuses`（`closed` フラグ含む）, `priorities`, `roles` |
| `/api/issues` | `GET` | チケット一覧の親子階層ページング検索 | クエリ: `page`（既定 0）, `size=20`, `sort=updatedAt,desc`, `hierarchical=true`, `projectId`, `statusId`, `openOnly`（`statusId="open"` 時 `true`）, `trackerId`, `priorityId`, `assigneeId`, `assigneeGroupId`, `unassignedGroup`, `unassigned`, `keyword`<br>レスポンス: `PageDto<IssueDto>`（`content` 配列に `id`, `projectName`, `trackerName`, `statusName`, `priorityName`, `subject`, `assigneeName`, `assigneeGroupName`, `dueDate`, `doneRatio`, `depth`, `hasChildren` 等、`number`, `size`, `totalElements`, `totalPages`） |
| `/api/projects` | `GET` | プロジェクト選択肢取得 | レスポンス: `List<ProjectDto>`（`id`, `name` 等） |
| `/api/users` | `GET` | 統合担当者（ユーザー）選択肢取得 | レスポンス: `List<UserDto>`（`id`, `username`, `displayName` 等） |
| `/api/groups` | `GET` | 統合担当者（グループ）選択肢取得 | レスポンス: `List<UserGroupDto>`（`id`, `name` 等） |

※ 不正なフィルタ値（`invalidStatusFilter` または `invalidAssigneeFilter`）が指定された場合、`/api/issues` は呼び出さず空の `PageDto`（0 件）を返却する。

### 5.2 CSV エクスポート時（`POST /issues/export`）

| 呼び出し API | HTTP | 用途 | 主なリクエストボディ / レスポンス項目 |
| :--- | :---: | :--- | :--- |
| `/api/issues/export` | `POST` | 選択チケットのエクスポート行データ取得 | リクエスト JSON: `{ "issueIds": [10, 11, ...] }`（重複排除・正の整数正規化済み）<br>レスポンス: `List<IssueExportRowDto>`（`id`, `projectIdentifier`, `projectName`, `trackerName`, `statusName`, `priorityName`, `subject`, `description`, `assigneeUsername`, `assigneeGroupName`, `versionName`, `parentId`, `startDate`, `dueDate`, `estimatedHours`, `doneRatio`, `authorUsername`, `createdAt`, `updatedAt`） |

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・サーバーの挙動 |
| :--- | :--- | :--- |
| 未認証・セッション切れ（401） | セッションにトークンがない（`UnauthorizedSessionException`）またはバックエンドが HTTP 401 を返却 | `FrontendExceptionHandler` がセッションを破棄し、`errorMessage`（「ログインしてください。」または「セッションが切れました。再度ログインしてください。」）をフラッシュ設定して `/login` へリダイレクト |
| 権限不足（403）・API エラー | 一覧取得時の予期せぬ API エラーや、CSV エクスポートで閲覧権限のないチケット ID が含まれた場合 | `list` 時の `BackendApiException` は `FrontendExceptionHandler` により `errorMessage` 付きで `/` へリダイレクト。<br>`exportCsv` 時はメソッド内で捕捉し、`errorMessage` をフラッシュ設定して `/issues` へリダイレクト |
| 不正なクエリパラメータ | `statusId` が `"open"` / `"all"` / 正の整数以外、または `assignee` が `unassigned` / `user:<正の整数>` / `group:<正の整数>` 以外 | 例外にせず空の `PageDto`（`content=[]`, `totalElements=0`, `totalPages=0`）を生成し、「該当するチケットはありません。」を表示 |
| 旧クエリパラメータ後方互換 | `assignee` が未指定で旧 `assigneeGroupId` が指定された場合 | `"unassigned"` なら `unassignedGroup=true`・UI 選択値 `"unassigned"`、正の整数なら `groupIdFilter`・UI 選択値 `"group:<id>"` に自動変換して検索 |
| 0 件時（空データ） | 検索結果が 0 件の場合 | 一括操作バーと一覧テーブルを非表示にし、`<p class="muted">該当するチケットはありません。</p>` を表示 |
| 深い親子階層・孤立子チケット | 6 段以上の深い階層、または親がフィルタで除外された子チケット | サーバー側（`IssueService.buildHierarchicalIssueResponses`）は検索結果に親が存在しない子をトップレベル（`depth=0`）として出力し、循環参照も安全に回避。表示側では `IssueDto.visualDepth()` によりインデント上限を 5 段（`MAX_VISUAL_DEPTH = 5`）にクランプしてレイアウト崩壊を防止 |
| CSV エクスポート時の未選択送信 | JS をバイパスして `issueIds` 空または不正値のみで `POST /issues/export` された場合 | `normalizeIssueIds` の結果が空となり、`errorMessage`（「CSVエクスポートするチケットを1件以上選択してください。」）をフラッシュ設定して `/issues` へリダイレクト |
| フラッシュメッセージ表示 | 他画面（削除・一括編集・エクスポートエラー等）からのリダイレクト時 | `fragments/layout :: alerts` により `successMessage`（緑背景）または `errorMessage`（赤背景）を上部表示 |
