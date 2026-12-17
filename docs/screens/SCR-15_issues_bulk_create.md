[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-15: テンプレート一括チケット起票 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | SCR-15 |
| 画面名 | テンプレート一括チケット起票 |
| URL・HTTP メソッド | `GET /issues/bulk-new`（フォーム表示） / `POST /issues/bulk-new`（一括起票実行） / `GET /issues/{id}/summary`（親チケット概要取得 JSON API） |
| テンプレートパス | `frontend/src/main/resources/templates/issues/bulk-form.html` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.IssueController`（`bulkCreateForm`, `bulkCreate`, `getIssueSummary`） |
| 認証・権限要件 | ログイン必須（JWT セッション認証）。一括起票実行には対象プロジェクトの `ISSUE_CREATE` 権限が必要。共通親チケット（`parentId`）を指定する場合は、親チケット所属プロジェクトの `ISSUE_EDIT` 権限も必要。 |
| 概要 | 登録済みの有効なチケットテンプレートを選択し、共通条件（バージョン・親チケット・統合担当者・共通開始日・親子セット作成）、`{{変数名}}` プレースホルダー展開、および明細単位の取捨選択・個別上書きを行って複数チケットを単一トランザクションで一括起票する画面。 |

---

## 2. レイアウト構成

![SCR-15: テンプレート一括チケット起票 詳細設計書](images/SCR-15_issues_bulk_create.png)

### 主要セクション解説

1. **一括登録結果カード（条件付き表示）**:
   - 一括起票成功後のリダイレクト時（フラッシュ属性 `bulkResult != null`）のみ画面上部に表示。作成件数と、作成された全チケットの `#ID 題名`（詳細リンク）およびトラッカーバッジを列挙する。
2. **共通条件入力エリア**:
   - 対象プロジェクト・テンプレート・対象バージョン・親チケット番号（リアルタイム概要プレビュー付き）・統合担当者・共通開始日（`startDate`）・親子セット同時作成チェックボックスを配置。
   - 二重送信防止用のワンタイムトークン（`submissionToken`）を `hidden` で保持する。
3. **変数（プレースホルダー）入力エリア（動的生成）**:
   - 選択中テンプレートの全明細の題名・説明から `{{変数名}}` を抽出し、1 つ以上存在する場合のみ表示。
   - **説明欄のみに出現する変数**は自動的に複数行入力（`<textarea rows="3">`、2 列幅フルスパン `grid-column: 1 / -1`）へ切り替え、題名に出現する変数は単一行 `<input type="text">` として描画する。
4. **起票明細プレビュー・個別調整テーブル（動的生成）**:
   - 選択中テンプレートの明細を行単位で展開。起票対象の ON/OFF、分類バッジ、変数展開済みの題名（手動編集可）・説明プレビュー、個別担当者（統合セレクト）、予定工数の個別調整を行える。

---

## 3. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| ワンタイム送信トークン | `name="submissionToken"` | hidden | 必須 | サーバー発行 UUID | セッション内 `LinkedHashSet`（最大 10 件保持）で原子的検証・1 回限り消費 | 二重クリック・並列再送・ブラウザバック再送による二重起票を防止 |
| 対象プロジェクト | `name="projectId"` / `id="b-project"` | select | 必須 | クエリ `projectId`（未指定時は先頭プロジェクト） | `required` | 変更時に `/issues/bulk-new?projectId=<id>` へリロードし、プロジェクト別の有効テンプレート・バージョンを再取得 |
| チケットテンプレート | `name="templateId"` / `id="b-template"` | select | 必須 | クエリ `templateId`（未指定時は先頭テンプレート） | `required`、有効なテンプレートのみ | `テンプレート名（N件 / 共通 or プロジェクト名）` 形式で表示。変更時に変数欄・明細テーブルを動的再描画 |
| 対象バージョン（共通） | `name="versionId"` / `id="b-version"` | select | 任意 | `""`（指定なし） | 対象プロジェクトに属するバージョン ID | 対象プロジェクトのバージョン一覧（`versions`）を展開 |
| 親チケット番号（共通） | `name="parentId"` / `id="b-parent"` | number | 任意 | 空文字 | `min="1"`（既存チケット ID） | 入力時に 250ms デバウンスで `/issues/{id}/summary` を非同期取得し、直下の `#parent-summary-preview` へ概要表示 |
| 担当者（共通） | `name="assignee"` / `id="b-assignee"` | select | 任意 | `""`（未割り当て） | `""` / `user:<id>` / `group:<id>` | 統合担当者セレクト（`optgroup` でユーザー／グループ分類）。Controller は後方互換で `assigneeId` / `assigneeGroupId` も受理 |
| 開始予定日（共通） | `name="startDate"` / `id="b-start-date"` | date | 任意 | 空文字 | `YYYY-MM-DD` 形式（Controller で `LocalDate.parse` 検証） | 起票する全チケットに共通の開始予定日として適用 |
| 親子セット作成フラグ | `name="createParentChildSet"` / `id="b-parent-child-set"` | checkbox | 任意 | 未チェック | `value="true"` | ON 時は 1 件目の有効明細を親チケット、2 件目以降をその子チケットとして作成（共通 `parentId` 併用時は 1 件目の親に `parentId` を設定） |
| プレースホルダー変数名 | `name="varName"` | hidden（動的） | — | 抽出された変数名 | 正規表現 `/\{\{\s*([^\s{}]+)\s*\}\}/g` で明細の出現順に重複排除して抽出 | 変数が 1 つ以上ある場合のみ生成 |
| プレースホルダー変数値 | `name="varValue"` | text または textarea（動的） | 任意 | 空文字 | 説明欄のみに出現する変数は `<textarea rows="3">`（`gridColumn = '1 / -1'`）、題名に出現する変数は `<input type="text">` | 未入力の変数はプレビュー上では `{{変数名}}` のまま表示し、サーバー送信時は空文字に置換 |
| 明細テンプレート ID | `name="itemTemplateItemId"` | hidden（動的・行ごと） | 必須 | `item.id` | 選択中テンプレートに属する明細 ID | 全明細行に対して出力 |
| 明細起票対象 | `name="itemIncludedId"` | checkbox（動的・行ごと） | 任意 | チェック済み（`checked=true`） | `value=item.id`。チェック OFF 行はスキップ（最低 1 件は ON 必須） | チェック OFF 時は該当行の透明度を `0.5` に変更 |
| 明細題名 | `name="itemSubject"` | text（動的・行ごと） | 必須 | テンプレート明細の題名（変数展開反映） | `required`, `maxlength="255"`。変数展開後に空文字不可 | ユーザーが直接編集すると `dataset.manualEdited = 'true'` となり、以降の変数入力による自動上書きを抑止 |
| 明細個別担当者 | `name="itemAssignee"` | select（動的・行ごと） | 任意 | `""`（共通設定に従う） | `""`（共通設定に従う） / `unassigned`（未割り当てへクリア） / `user:<id>` / `group:<id>` | 統合担当者セレクト。個別指定は共通担当者より優先される |
| 明細予定工数 | `name="itemEstimatedHours"` | number（動的・行ごと） | 任意 | テンプレート明細の予定工数 | `step="0.25"`, `min="0"`（0 以上の数値） | 空欄時は `null`（予定工数なし）として送信 |

---

## 4. ボタン・イベント・画面動作

| 要素 / イベント | トリガー | 処理フロー・JS 動作 | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- |
| 画面初期表示 | `GET /issues/bulk-new?projectId=...&templateId=...` | 1. プロジェクト一覧・有効テンプレート一覧（`activeOnly=true`）・バージョン・ユーザー・グループを取得。<br>2. セッション排他制御（`WebUtils.getSessionMutex`）下で UUID ワンタイムトークンを発行・登録（上限 10 件、超過時は最古から削除）。<br>3. `DOMContentLoaded` 時に `onTemplateChange()` と `initBulkSubmitGuard()` を実行し、初期選択テンプレートの変数欄・明細プレビューを描画。 | `issues/bulk-form` |
| 対象プロジェクト変更 | `#b-project` の `onchange` | `location.href='/issues/bulk-new?projectId=' + encodeURIComponent(this.value)` でページ再読み込み。 | `/issues/bulk-new?projectId=<id>` |
| テンプレート変更 | `#b-template` の `onchange` | `BULK_TEMPLATES`（インライン JSON）から選択テンプレートを検索し、`extractVariables()` → `renderVariables()` → `renderPreviewRows()` → `refreshPreviewExpansion()` を実行して変数欄と明細テーブルを再構築する。 | 画面内 DOM 更新 |
| 親チケット番号入力 | `#b-parent` の `oninput` | 250ms デバウンス後、`fetch('/issues/' + id + '/summary')` を実行。成功時は `親チケット: #<id> <subject> (<projectName>)`、失敗時は `該当するチケットが見つかりません。` を表示。空文字時はクリア。 | 画面内非同期更新 |
| 変数入力 | `varValue` の `input` イベント | `refreshPreviewExpansion()` を呼び出し、手動未編集の題名入力欄および `.preview-desc` の表示内容をリアルタイムに置換する。 | 画面内 DOM 更新 |
| 明細「対象」チェック切替 | `itemIncludedId` の `change` イベント | 該当 `<tr>` の `opacity` を `1` / `0.5` で切り替える。 | 画面内スタイル更新 |
| bfcache 復帰 | `window` の `pageshow` イベント | `event.persisted === true`（ブラウザバック等で bfcache から復元）の場合、`window.location.reload()` を実行して新しい `submissionToken` を再取得する。 | ページリロード |
| 「一括登録を実行」ボタン | `#bulk-create-form` の `submit` / `POST /issues/bulk-new` | 1. **クライアント側二重送信ガード**: `isBulkSubmitting` フラグを確認し、送信中なら `event.preventDefault()`。初回はボタンを `disabled = true`・文言を「登録中...」へ変更。<br>2. **サーバー側トークン検証**: `consumeBulkSubmissionToken()` でセッション内の `submissionToken` を原子的に削除・検証。無効／消費済みなら一括起票を行わずエラーメッセージ付きでリダイレクト。<br>3. `startDate`・統合担当者・変数マップ・明細オーバーライドを抽出し、`POST /api/issue-templates/{id}/bulk-create` を呼び出す。<br>4. 成功時は `bulkResult` と `successMessage` をフラッシュ属性へ格納し、`projectId`・`templateId` を引き継いでリダイレクト。 | `redirect:/issues/bulk-new?projectId=...&templateId=...` |
| 「チケット一覧へ戻る」 / 「キャンセル」 | クリック | 選択中プロジェクトを引き継いでチケット一覧へ遷移。 | `/issues?projectId={selectedProjectId}`（SCR-09） |
| 「テンプレートを登録する」ボタン | クリック（有効テンプレート 0 件時のみ表示） | 選択中プロジェクトを引き継いでテンプレート新規登録画面へ遷移。 | `/issue-templates/new?projectId={selectedProjectId}`（SCR-17） |

---

## 5. 連携 API・データ入出力

### 初期表示時

| メソッド | エンドポイント | 用途・主要パラメータ | 主要レスポンス項目 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/projects` | 対象プロジェクト選択肢取得 | `id`, `name` |
| `GET` | `/api/issue-templates?activeOnly=true&projectId={id}` | 選択プロジェクトで利用可能な有効テンプレート一覧取得 | `id`, `projectId`, `projectName`, `name`, `items[]`（`id`, `trackerName`, `statusName`, `priorityName`, `subject`, `description`, `estimatedHours`） |
| `GET` | `/api/projects/{projectId}/versions` | 共通バージョン選択肢取得（`effectiveProjectId != null` 時） | `id`, `name` |
| `GET` | `/api/users` | 担当者（ユーザー）選択肢取得 | `id`, `username`, `displayName` |
| `GET` | `/api/groups` | 担当者（グループ）選択肢取得 | `id`, `name` |

### 親チケット入力補助（非同期）

| メソッド | エンドポイント（Frontend 経由） | Backend エンドポイント | レスポンス JSON |
| :--- | :--- | :--- | :--- |
| `GET` | `/issues/{id}/summary` | `GET /api/issues/{id}` | `{"id": 10, "subject": "...", "projectName": "..."}`（未認証時は `401` JSON） |

### 一括起票実行時

| メソッド | エンドポイント | リクエストボディ（`BulkIssueCreateRequest`） | レスポンスボディ（`BulkIssueCreateResponseDto`） |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/issue-templates/{id}/bulk-create` | `projectId`, `versionId`, `assigneeId`, `assigneeGroupId`, `parentId`, `createParentChildSet`, `variables`（`Map<String, String>`）, `items`（`List<BulkIssueItemOverride>`: `templateItemId`, `included`, `subject`, `assigneeId`, `assigneeGroupId`, `clearAssignee`, `estimatedHours`）, `startDate`（`LocalDate`） | `createdCount`（作成件数）, `issues`（`List<IssueDto>`） |

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システム挙動 | メッセージ / 遷移先 |
| :--- | :--- | :--- | :--- |
| 有効テンプレート 0 件 | 選択プロジェクトで利用可能な有効テンプレートが存在しない | フォームを非表示にし、案内メッセージと「テンプレートを登録する」ボタンを表示 | `このプロジェクトで利用可能な有効テンプレートがありません。` |
| 二重送信・無効トークン | ダブルクリック、並列再送、ブラウザバック後の再送、またはセッション上限（10 件）押し出しによるトークン無効化 | サーバー側で `consumeBulkSubmissionToken()` が `false` を返し、Backend API を呼ばずにリダイレクト | フラッシュエラー: `すでに一括登録が実行されたか、フォームの有効期限が切れました。チケット一覧で登録結果をご確認ください。` → `/issues/bulk-new` |
| 日付・工数・担当者形式不正 | `startDate` が `YYYY-MM-DD` 以外、`itemEstimatedHours` が数値以外、`assignee` / `itemAssignee` が不正形式 | Controller で `IllegalArgumentException` を捕捉しフラッシュエラーでリダイレクト | `開始日は YYYY-MM-DD 形式で指定してください` / `予定工数は数値で入力してください` / `担当者の指定形式が不正です` / `明細の担当者指定が不正です` |
| 起票明細 0 件・題名空 | 全明細のチェックを外して送信、または変数展開後に題名が空文字になる | Backend が `400` を返し単一トランザクション全体をロールバック。フラッシュエラーでリダイレクト | `起票対象の明細を1件以上選択してください` / `起票対象の題名は必須です` / `変数展開後の題名が空になる明細があります` |
| 無効テンプレート・他プロジェクト専用テンプレート | フォーム表示後にテンプレートが無効化された、または他プロジェクト専用テンプレートを指定 | Backend が `400` / `403` を返却しリダイレクト | `無効化されたテンプレートは一括登録に使用できません` / `他プロジェクト専用のテンプレートは使用できません` |
| 権限不足（403） | 対象プロジェクトの `ISSUE_CREATE` 権限なし、または指定した `parentId` 所属プロジェクトの `ISSUE_EDIT` 権限なし | Backend が `403` を返却しフラッシュエラーでリダイレクト | Backend のアクセス拒否メッセージ |
| セッション切れ / 未認証（401） | 画面遷移・送信時: `FrontendExceptionHandler` がセッション破棄＋ログインへリダイレクト<br>親チケット概要 API（`/issues/{id}/summary`）: リダイレクトせず `401` JSON を返却 | 親チケットプレビューには `該当するチケットが見つかりません。` を表示 | `ログインしてください。` / `セッションが切れました。再度ログインしてください。` → `/login` |
| 成功時フラッシュメッセージ | 一括起票正常終了 | `bulkResult` と `successMessage` を引き継いで `/issues/bulk-new` へリダイレクト | `N 件のチケットを一括登録しました。` |
