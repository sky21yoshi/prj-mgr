[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-11: チケット新規作成／編集 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-11` |
| 画面名 | チケット新規作成／編集 |
| URL・HTTP メソッド | 新規作成フォーム表示: `GET /issues/new`（任意クエリ: `projectId`）<br>新規作成実行: `POST /issues`<br>編集フォーム表示: `GET /issues/{id}/edit`<br>編集更新実行: `POST /issues/{id}`<br>親チケット題名プレビュー（内部 JSON API）: `GET /issues/{id}/summary`<br>マークダウンプレビュー（内部 JSON API）: `POST /markdown/preview` |
| テンプレートパス | `frontend/src/main/resources/templates/issues/form.html` |
| 関連静的リソース | `frontend/src/main/resources/static/js/markdown-preview.js`<br>`frontend/src/main/resources/static/css/style.css` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.IssueController`（`createForm`, `create`, `editForm`, `update`, `getIssueSummary`）<br>`org.parfait.prjmgr.frontend.controller.MarkdownPreviewController`（`preview`） |
| 認証・権限要件 | ログイン必須（セッション内 JWT 必須）。<br>新規作成には対象プロジェクトの `ISSUE_CREATE` 権限（親チケット指定時は親のプロジェクトに対する `ISSUE_EDIT` 権限も必要）。<br>編集表示にはチケット閲覧権限、編集更新には対象プロジェクト（プロジェクト移動時は移動先、親チケット変更時は新親プロジェクトも含む）の `ISSUE_EDIT` 権限が必要。 |
| 概要 | チケットの新規起票および既存チケットの編集を行う共通フォーム画面。新規作成時はテンプレート適用（プレースホルダー変数置換含む）に対応し、説明欄にはマークダウン編集／プレビュー切替タブ、親チケット番号欄には非同期の題名プレビューを備える。編集時に子チケットを持つ親チケットの場合は、自動集計対象の 3 項目（ステータス・予定工数・進捗率）を読み取り専用として保護する。 |

---

## 2. レイアウト構成

![SCR-11: チケット新規作成／編集 詳細設計書](images/SCR-11_issues_form.png)

### 主要セクション解説

1. **ページヘッダー**: `isEdit` に応じて見出し（「新規チケット起票」／「チケット `#<id>` 編集」）および「戻る」ボタン遷移先（`/issues` ／ `/issues/{id}`）を切り替える。
2. **テンプレート適用パネル（新規作成専用）**: 有効なテンプレートが存在する場合にフォーム上部に表示。テンプレート選択で先頭明細を自動入力し、題名・説明に `{{変数名}}` が含まれる場合は変数入力欄を動的生成する。
3. **基本属性グリッド（2 カラム）**: プロジェクト、トラッカー、ステータス、優先度を配置。
4. **題名・説明エリア**: 説明欄には `data-markdown-editor` コンポーネントを適用し、「編集」「プレビュー」タブ切替を提供する。
5. **詳細属性グリッド（2 カラム）**: 統合担当者（ユーザー／グループ排他）、対象バージョン（`versions != null` 時のみ表示）、開始予定日、期日、開始日、完了日、予定工数、進捗率、親チケット番号（題名プレビュー付き）を配置。
6. **更新コメント欄（編集専用）**: 変更理由や作業メモを履歴（ジャーナル）に記録するためのテキストエリア。

---

## 3. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| テンプレートから入力 | `id="templateSelector"`（`name` なし） | `<select>` | 任意 | `""` | 有効テンプレート ID | `!isEdit && templates != null && !templates.isEmpty()` の場合のみ表示。表示形式: `名前（共通）` または `名前（プロジェクト名）` |
| テンプレート変数入力欄 | `data-var-name="<変数名>"`（動的生成） | `<input type="text">` または `<textarea rows="3">` | 任意 | `""` | 変数名パターン `/\{\{\s*([^\s{}]+)\s*\}\}/g` | 選択テンプレート先頭明細に変数がある場合のみ表示。説明欄のみに出現する変数は複数行 `<textarea>`、題名に出現する変数は単行 `<input>` |
| プロジェクト | `name="projectId"`<br>`id="projectId"` | `<select>` | 必須 | 新規: `selectedProjectId`（クエリ指定時）または先頭<br>編集: `issue.projectId` | `required`、サーバー `@NotNull` | 新規作成時に変更すると `onProjectChange` により `/issues/new?projectId={id}` へリロードし、バージョン・テンプレート選択肢を更新 |
| トラッカー | `name="trackerId"`<br>`id="trackerId"` | `<select>` | 必須 | 新規: 先頭項目<br>編集: `issue.trackerId` | `required`、サーバー `@NotNull` | `masters.trackers` を一覧表示 |
| ステータス | `name="statusId"`<br>`id="statusId"` | `<select>`（＋子持ち親編集時は同名の `<input type="hidden">`） | 必須 | 新規: 先頭項目<br>編集: `issue.statusId` | `required`、サーバー `@NotNull` | **子持ち親保護**: `isEdit && issue.hasChildren` 時は `<select disabled>`＋hidden 送信＋「※ 子チケットから自動集計されます」表示。サーバー側でも手動上書きを無視 |
| 優先度 | `name="priorityId"`<br>`id="priorityId"` | `<select>` | 必須 | 新規: `pr.defaultPriority == true` の項目<br>編集: `issue.priorityId` | `required`、サーバー `@NotNull` | `masters.priorities` を一覧表示 |
| 題名 | `name="subject"`<br>`id="subject"` | `<input type="text">` | 必須 | 新規: `""`<br>編集: `issue.subject` | `required`、サーバー `@NotBlank`, `@Size(max = 255)` | テンプレート変数使用時は送信時に未入力変数を空文字置換して `trim()` |
| 説明 | `name="description"`<br>`id="description"`<br>`data-md-input` | `<textarea>` | 任意 | 新規: `""`<br>編集: `issue.description` | マークダウン記法（GFM 相当）対応 | 「編集」「プレビュー」タブ付き。プレビュー表示中もフォーム送信値が欠落しないよう `disabled` にはせず `hidden` のみ切り替え |
| 担当者（統合） | `name="assignee"`<br>`id="assignee"` | `<select>` | 任意 | 新規: `""`（未割り当て）<br>編集: `user:<assigneeId>` または `group:<assigneeGroupId>` | `""` / `"user:<正の整数>"` / `"group:<正の整数>"`（個人・グループ排他） | `<optgroup label="ユーザー">` と `<optgroup label="グループ">` に分類。サーバー側で `resolveFormAssignee` により `assigneeId` / `assigneeGroupId` へ排他変換（旧パラメータも後方互換対応） |
| 対象バージョン | `name="versionId"`<br>`id="versionId"` | `<select>` | 任意 | 新規: `""`（なし）<br>編集: `issue.versionId` | 対象プロジェクトに属するバージョン ID | `versions != null` の場合のみ表示（新規作成で `projectId` 未指定時は非表示） |
| 開始予定日 | `name="startDate"`<br>`id="startDate"` | `<input type="date">` | 任意 | 新規: `""`<br>編集: `issue.startDate` | ISO-8601 日付（`YYYY-MM-DD`、期日以前） | 旧「開始日」から名称変更 |
| 期日 | `name="dueDate"`<br>`id="dueDate"` | `<input type="date">` | 任意 | 新規: `""`<br>編集: `issue.dueDate` | ISO-8601 日付（`YYYY-MM-DD`、開始予定日以降） | - |
| 開始日 | `name="actualStartDate"`<br>`id="actualStartDate"` | `<input type="date">` | 任意 | 新規: `""`<br>編集: `issue.actualStartDate` | ISO-8601 日付（`YYYY-MM-DD`、完了日以前。未来日は未入力扱い） | ステータスを「新規」「却下」以外へ変更時、未設定なら JS で JST 当日を自動反映（保存時にもサーバー側で補完） |
| 完了日 | `name="actualEndDate"`<br>`id="actualEndDate"` | `<input type="date">` | 任意 | 新規: `""`<br>編集: `issue.actualEndDate` | ISO-8601 日付（`YYYY-MM-DD`、開始日以降。未来日は未入力扱い） | ステータスを「完了」へ変更時、JS で JST 当日を自動反映／再完了時も上書き（保存時にもサーバー側で補完） |
| 予定工数（時間） | `name="estimatedHours"`<br>`id="estimatedHours"` | `<input type="number">` | 任意 | 新規: `""`<br>編集: `issue.estimatedHours` | `step="0.25"`, `min="0"`、`BigDecimal` | **子持ち親保護**: `isEdit && issue.hasChildren` 時は `readonly`＋「※ 子チケットから自動集計されます」表示。サーバー側でも手動上書きを無視 |
| 進捗率（%） | `name="doneRatio"`<br>`id="doneRatio"` | `<input type="number">` | 任意（既定 0） | 新規: `0`<br>編集: `issue.doneRatio` | `min="0"`, `max="100"`, `step="10"`、サーバー `@Min(0) @Max(100)` | **子持ち親保護**: `isEdit && issue.hasChildren` 時は `readonly`＋「※ 子チケットから自動集計されます」表示。サーバー側でも手動上書きを無視 |
| 親チケット番号 | `name="parentId"`<br>`id="parentId"` | `<input type="number">` | 任意 | 新規: `""`<br>編集: `issue.parentId` | `min="1"`（正の整数）。編集時に自分自身の ID 指定不可 | 直下の `#parentSubjectPreview` に非同期取得した `#<id> <題名>（<プロジェクト名>）` を表示 |
| 更新コメント | `name="notes"`<br>`id="notes"` | `<textarea>` | 任意 | `""` | 任意文字列（プレースホルダ: `変更理由や作業内容メモ`） | `isEdit == true` の場合のみ表示。履歴（ジャーナル）に記録される |

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | 処理フロー / JS 動作 | 遷移先 / 結果 |
| :--- | :--- | :--- | :--- |
| プロジェクト変更（新規作成時） | `#projectId` (`change`) | `onProjectChange(projectId)`: `!IS_EDIT && projectId` の場合、ページをリダイレクトして対象プロジェクトのバージョン一覧・テンプレート一覧を再取得 | `GET /issues/new?projectId={projectId}` |
| テンプレート選択（新規作成時） | `#templateSelector` (`change`) | `onSingleTemplateSelect(templateId)`: 選択テンプレートの先頭明細（`items[0]`）からトラッカー・ステータス・優先度・題名・説明・予定工数をフォームへ反映し、説明欄へ `md:refresh` イベントを発火。明細が 2 件以上の場合は `#templateApplyHint` に注記表示。`{{変数}}` があれば入力欄を動的生成 | フォーム値の自動入力＋変数入力欄表示 |
| テンプレート変数入力 | `[data-var-name]` (`input`) | `updateSingleTemplateFields(false)`: 題名・説明へリアルタイム置換（未入力変数は `{{変数名}}` のまま保持）し、説明欄へ `md:refresh` イベントを発火 | 題名・説明欄のリアルタイム反映 |
| マークダウン「プレビュー」切替 | `[data-md-tab="preview"]` (`click`) | `markdown-preview.js`: タブ状態を切替、`textarea` を `hidden=true`、プレビュー領域を `hidden=false` にして `POST /markdown/preview`（CSRF ヘッダ付与・`credentials: 'same-origin'`）を非同期呼び出し。リクエスト連番（`requestCounter`）で古い応答を破棄し、サニタイズ済み HTML を描画 | プレビュー表示（空入力時は「プレビューする内容がありません。」） |
| マークダウン「編集」切替 | `[data-md-tab="write"]` (`click`) | `markdown-preview.js`: タブ状態を切替、`textarea` を表示・プレビュー領域を非表示に戻す | 編集モードへ復帰 |
| 親チケット番号入力 | `#parentId` (`input`) / 編集画面初期表示時 | 250ms デバウンス後に `lookupParentSubject()` を実行。空なら表示クリア、1 未満の整数以外はバリデーション文言表示。正の整数なら `GET /issues/{issueId}/summary` を `fetch` し、応答時点で入力値が変わっていなければ `#<id> <subject>（<projectName>）` を `#parentSubjectPreview` に表示 | 親チケット題名プレビュー更新 |
| 作成する（新規送信） | `作成する` ボタン（`#issueForm` submit） | テンプレート変数有効時は未入力変数を空文字へ置換（題名は `trim()`）してから `POST /issues` 送信。成功時はフラッシュ `successMessage`（「チケット `#<id>` を作成しました。」）を付与。親チケット指定時はバックエンドで祖先チケットの自動集計（`IssueRollupService`）を実行 | 成功: `redirect:/issues/{createdId}`（SCR-12）<br>失敗: `redirect:/issues/new?projectId={projectId}` |
| 更新する（編集送信） | `更新する` ボタン（`#issueForm` submit） | `POST /issues/{id}` 送信。バックエンドで全 13 項目の差分検出とジャーナル記録を実行（子持ち親の場合はステータス・予定工数・進捗率の手動変更を無視）。親チケット変更・子更新時は旧親・新親の祖先チケットを自動再集計。成功時はフラッシュ `successMessage`（「チケットを更新しました。」）を付与 | 成功: `redirect:/issues/{id}`（SCR-12）<br>失敗: `redirect:/issues/{id}/edit` |
| 戻る | `戻る` ボタン | 新規作成時は一覧へ、編集時は詳細画面へ戻る | 新規: `GET /issues`（SCR-10）<br>編集: `GET /issues/{id}`（SCR-12） |

---

## 5. 連携 API・データ入出力

### 5.1 フォーム表示時（`GET /issues/new`, `GET /issues/{id}/edit`）

| 呼び出し API | HTTP | 用途 | 主なリクエストパラメータ / レスポンス項目 |
| :--- | :---: | :--- | :--- |
| `/api/issues/{id}` | `GET` | 編集対象チケット取得（編集時のみ） | レスポンス: `IssueDto`（全フィールド＋`hasChildren` フラグ） |
| `/api/projects` | `GET` | プロジェクト選択肢取得 | レスポンス: `List<ProjectDto>` |
| `/api/masters` | `GET` | トラッカー・ステータス・優先度マスタ取得 | レスポンス: `MasterResponse` |
| `/api/users` | `GET` | 担当者（ユーザー）選択肢取得 | レスポンス: `List<UserDto>` |
| `/api/groups` | `GET` | 担当者（グループ）選択肢取得 | レスポンス: `List<UserGroupDto>` |
| `/api/projects/{projectId}/versions` | `GET` | 対象バージョン選択肢取得（`projectId != null` 時のみ） | レスポンス: `List<VersionDto>` |
| `/api/issue-templates` | `GET` | 適用可能テンプレート一覧取得（新規作成時のみ） | クエリ: `projectId={effectiveProjectId}&activeOnly=true`<br>レスポンス: `List<IssueTemplateDto>`（`items` 明細配列を含む） |

### 5.2 非同期プレビュー（フロントエンド内部エンドポイント）

| 呼び出し URL | HTTP | 用途 | リクエスト / レスポンス |
| :--- | :---: | :--- | :--- |
| `/issues/{id}/summary` | `GET` | 親チケット題名プレビュー（内部で Backend `GET /api/issues/{id}` を呼び出し） | レスポンス JSON（200）: `{ "id": 1, "subject": "...", "projectName": "..." }` |
| `/markdown/preview` | `POST` | 説明欄マークダウンプレビュー（`MarkdownRenderer` で CommonMark GFM 変換＋Jsoup 許可リストサニタイズ） | リクエスト JSON: `{ "text": "..." }`（CSRF ヘッダ必須）<br>レスポンス JSON（200）: `{ "html": "..." }` |

### 5.3 作成・更新送信時（`POST /issues`, `POST /issues/{id}`）

| 呼び出し API | HTTP | 用途 | 主なリクエストボディ / レスポンス項目 |
| :--- | :---: | :--- | :--- |
| `/api/issues` | `POST` | チケット新規作成 | リクエスト JSON (`IssueRequest`): `projectId`, `trackerId`, `statusId`, `priorityId`, `parentId`, `versionId`, `subject`, `description`, `assigneeId`, `assigneeGroupId`, `startDate`, `dueDate`, `estimatedHours`, `doneRatio`, `notes: null`<br>レスポンス（201）: `IssueDto` |
| `/api/issues/{id}` | `PUT` | チケット更新・差分履歴記録 | リクエスト JSON (`IssueRequest`): 上記＋`notes`（更新コメント）<br>レスポンス（200）: `IssueDto`（`hasChildren` 含む） |

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・サーバーの挙動 |
| :--- | :--- | :--- |
| バリデーションエラー・業務エラー | 必須未入力、題名 255 文字超過、進捗率 0〜100 範囲外、担当者形式不正、自分自身を親に指定（編集時）、存在しない親チケット ID 等 | `create` / `update` 内で `IllegalArgumentException` または `BackendApiException` を捕捉し、`errorMessage` をフラッシュ設定してフォームへリダイレクト（新規: `/issues/new?projectId={projectId}`、編集: `/issues/{id}/edit`） |
| 権限不足（403） | 作成時 `ISSUE_CREATE` 不足、編集時 `ISSUE_EDIT` 不足、親チケットのプロジェクトに対する `ISSUE_EDIT` 不足、非公開プロジェクトの編集画面直接アクセス | フォーム表示時の 403 は `FrontendExceptionHandler` により `errorMessage` 付きで `/` へリダイレクト。送信時の 403 はフォームへリダイレクトして `errorMessage` を表示 |
| セッション切れ（401） | 画面遷移・フォーム送信時にセッション未認証またはバックエンド 401 | `FrontendExceptionHandler` がセッションを破棄し、`errorMessage` 付きで `/login` へリダイレクト |
| 非同期 API のセッション切れ（401） | プレビュー操作時にセッション切れ | `/markdown/preview` が 401 を返すとプレビュー領域に「セッションが切れました。再度ログインしてください。」（`.md-preview-error`）を表示。<br>`/issues/{id}/summary` が 401 等の非 2xx を返すと `#parentSubjectPreview` に「該当するチケットが見つかりません」を表示 |
| マークダウンプレビュー通信エラー・5xx | `/markdown/preview` への通信失敗または 500 応答 | 通信例外時は「通信エラーが発生したためプレビューを表示できませんでした。」、非 2xx 時は「プレビューの生成に失敗しました。時間をおいて再試行してください。」をプレビュー領域に表示 |
| 親チケットプレビューの異常入力・存在しない ID | `parentId` に 0 以下・小数を入力、存在しない ID・閲覧権限のない非公開プロジェクトの ID を入力、通信失敗 | 1 未満または非整数: 「1以上のチケット番号を入力してください」<br>非 2xx（404/403 等）: 「該当するチケットが見つかりません」<br>通信例外: 「チケット情報の取得に失敗しました」 |
| 子持ち親チケットの 3 項目保護（エッジケース） | `isEdit && issue.hasChildren` のチケットを編集（または HTML 改ざんによる直接 POST） | UI ではステータスを `disabled`（hidden で既存値送信）、予定工数・進捗率を `readonly` に固定。さらにバックエンド `IssueService.updateIssue` でも `hasChildren == true` 時は 3 項目を強制的に更新前の値へ復元して手動上書きを無効化する |
| マークダウン XSS 対策 | 説明欄に `<script>`、`javascript:` URL、外部ドメイン画像 `<img>` 等を記述 | `MarkdownRenderer` が許可タグ・属性リスト（Jsoup `Safelist`）でサニタイズ。外部リンクには `target="_blank" rel="noopener noreferrer"` を自動付与し、危険スキーム URL は `href` 除去、外部ドメイン画像はタグ除去、タスクリストチェックボックスは `disabled` 化 |
