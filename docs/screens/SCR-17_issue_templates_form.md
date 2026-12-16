[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-17: チケットテンプレート登録・編集 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | SCR-17 |
| 画面名 | チケットテンプレート登録・編集 |
| URL・HTTP メソッド | `GET /issue-templates/new`（新規・複製フォーム表示） / `POST /issue-templates`（新規登録）<br>`GET /issue-templates/{id}/edit`（編集フォーム表示） / `POST /issue-templates/{id}`（更新） |
| テンプレートパス | `frontend/src/main/resources/templates/issue-templates/form.html` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.IssueTemplateController`（`newForm`, `editForm`, `create`, `update`） |
| 認証・権限要件 | ログイン必須（JWT セッション認証）。フォーム表示時は複製元／編集対象がプロジェクト固有の場合に該当プロジェクトの閲覧権限が必要。保存（作成・更新）時は、グローバル共通（`projectId == null`）がシステム管理者権限、プロジェクト固有が対象プロジェクトの `PROJECT_MANAGE` 権限を必要とする（更新時に対象プロジェクトを変更する場合は変更前・変更後両方の管理権限が必要）。 |
| 概要 | チケットテンプレートの基本情報（テンプレート名・対象プロジェクト・説明・有効フラグ）および 1 件以上の定型チケット明細（トラッカー・ステータス・優先度・題名・説明・予定工数・表示順）を新規登録・複製作成・編集する画面。 |

---

## 2. レイアウト構成

![SCR-17: チケットテンプレート登録・編集 詳細設計書](images/SCR-17_issue_templates_form.png)

### 主要セクション解説

1. **ページヘッダー**:
   - `template != null && template.id != null` で編集モードと新規（複製含む）モードを判定し、ページタイトル・`<title>`・フォーム送信先 URL（`/issue-templates` または `/issue-templates/{id}`）を切り替える。
2. **テンプレート基本情報エリア**:
   - テンプレート名・対象プロジェクトを 2 列グリッドで配置し、その下に説明欄と有効フラグチェックボックスを配置する。
   - 「全プロジェクト共通（システム管理者のみ）」の選択肢は `currentUser.admin == true` の場合のみ表示される。
3. **定型チケット明細テーブル（`#template-items-table`）**:
   - 明細行を 1 行以上入力する動的表形式エリア。ヘッダー右上の `＋ 明細行を追加` で行を追加でき、各行の操作列で並び替え（`↑` / `↓`）と行削除（`削除`）が可能。
   - 送信時は画面上の行順（上から 1 始まり連番）が `displayOrder` として保存され、一括起票（SCR-15）の明細表示順および親子セット作成時の 1 件目判定に使われる。

---

## 3. 項目定義

### テンプレート基本情報

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| テンプレート名 | `name="name"` / `id="t-name"` | text | 必須 | 新規: `""`<br>複製: `元名称 + " (コピー)"`<br>編集: 既存値 | `required`, `maxlength="255"`。Backend でも `@NotBlank`, `@Size(max=255)` | 前後空白は Backend で `trim()` |
| 対象プロジェクト | `name="projectId"` / `id="t-project"` | select | 任意（※） | 新規: クエリ `projectId`<br>複製: 複製元の `projectId`（ただし元が共通かつ非管理者の場合はクエリ `projectId` または先頭プロジェクト）<br>編集: 既存の `projectId` | 管理者: `""`（全プロジェクト共通）またはプロジェクト ID<br>非管理者: プロジェクト ID のみ選択可（共通選択肢が非表示） | 非管理者が `projectId=null` で送信した場合は Backend で `403` |
| 説明 | `name="description"` / `id="t-desc"` | textarea | 任意 | 新規: `""`<br>複製・編集: 元／既存値 | `rows="2"` | テンプレートの用途メモ等 |
| 有効フラグ | `name="active"` | checkbox | 任意 | 新規: チェック済み（`true`）<br>複製・編集: 元／既存値 | `value="true"`（未チェック時は `defaultValue="false"`） | 有効（`true`）のテンプレートのみ SCR-15 の選択肢に表示 |

### 定型チケット明細（行ごと・配列パラメータ）

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| トラッカー | `name="itemTrackerId"` | select（配列） | 必須 | 新規: マスタ先頭<br>複製・編集: 明細の `trackerId` | `required`、`@NotNull` | `masters.trackers` を展開 |
| ステータス | `name="itemStatusId"` | select（配列） | 必須 | 新規: マスタ先頭<br>複製・編集: 明細の `statusId` | `required`、`@NotNull` | `masters.statuses` を展開 |
| 優先度 | `name="itemPriorityId"` | select（配列） | 必須 | 新規: マスタ先頭<br>複製・編集: 明細の `priorityId` | `required`、`@NotNull` | `masters.priorities` を展開 |
| 題名 | `name="itemSubject"` | text（配列） | 必須 | 新規: `""`<br>複製・編集: 明細の `subject` | `required`, `maxlength="255"`、`@NotBlank`, `@Size(max=255)` | `{{変数名}}` プレースホルダー記述可。送信時に空白のみの行は Controller でスキップされる（有効明細 0 件なら Backend で 400） |
| 説明 | `name="itemDescription"` | textarea（配列） | 任意 | 新規: `""`<br>複製・編集: 明細の `description` | `rows="2"`（複数行可） | `{{変数名}}` プレースホルダー記述可（説明欄のみに出現する変数は SCR-15 で自動的に `textarea` 入力になる） |
| 予定工数 | `name="itemEstimatedHours"` | number（配列） | 任意 | 新規: `""`<br>複製・編集: 明細の `estimatedHours` | `step="0.25"`, `min="0"`、`@DecimalMin("0.0")` | 幅 `90px`。未入力時は `null` |

---

## 4. ボタン・イベント・画面動作

| 要素 / イベント | トリガー | 処理フロー・JS 動作 | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- |
| 新規／複製フォーム表示 | `GET /issue-templates/new?projectId=...&copyFrom=...` | 1. `copyFrom` 指定時は `GET /api/issue-templates/{copyFrom}` で複製元を取得し、ID を `null`、名称を `元名称 + " (コピー)"` にした DTO を作成。複製元がグローバル共通（`projectId == null`）かつログインユーザーが非管理者の場合、対象プロジェクトを `projectId` クエリまたは先頭プロジェクトへ自動補完する。<br>2. マスタ・プロジェクト一覧を取得し画面表示。<br>3. `DOMContentLoaded` 時に `updateMoveButtons()` を実行し、先頭行の `↑`・末尾行の `↓` を `disabled` に設定。 | `issue-templates/form` |
| 編集フォーム表示 | `GET /issue-templates/{id}/edit` | `GET /api/issue-templates/{id}` で既存テンプレートを取得し、マスタ・プロジェクト一覧とともに画面表示。 | `issue-templates/form` |
| 「＋ 明細行を追加」ボタン | クリック（`addTemplateRow()`） | `#template-items-body` の先頭 `.template-item-row` を `cloneNode(true)` で複製し、複製行内の `input` / `textarea` の値を空文字にリセットして末尾へ追加後、`updateMoveButtons()` を実行。 | 画面内 DOM 更新 |
| 行内「↑」 / 「↓」ボタン | クリック（`moveTemplateRow(this, -1 / 1)`） | 対象 `<tr>` を前または次の兄弟要素と入れ替え、`updateMoveButtons()` で先頭・末尾ボタンの `disabled` 状態を更新。 | 画面内 DOM 更新 |
| 行内「削除」ボタン | クリック（`removeTemplateRow(this)`） | 現在の `.template-item-row` が 1 行以下の場合は `alert('明細は1件以上必要です。')` を表示して中止。2 行以上の場合は対象行を削除し `updateMoveButtons()` を実行。 | 画面内 DOM 更新 |
| 「保存する」ボタン | フォーム送信（新規: `POST /issue-templates` / 編集: `POST /issue-templates/{id}`） | 1. `buildTemplateRequest()` で各配列パラメータを束ね、題名が空白の行を除いて `displayOrder` を 1 始まり連番で採番し `IssueTemplateRequest` を構築。<br>2. 新規は `POST /api/issue-templates`、編集は `PUT /api/issue-templates/{id}` を呼び出す。<br>3. 成功時はフラッシュメッセージを設定し一覧画面へリダイレクト。<br>4. Backend エラー時は `errorMessage` をモデルに設定し同フォームを再表示（編集時は既存テンプレートを再取得して再表示）。 | 成功: `redirect:/issue-templates`<br>エラー: `issue-templates/form` 再表示 |
| 「一覧へ戻る」 / 「キャンセル」ボタン | クリック | テンプレート一覧画面へ遷移する。 | `/issue-templates`（SCR-16） |

---

## 5. 連携 API・データ入出力

### フォーム表示時（およびエラー再表示時）

| メソッド | エンドポイント | 用途・主要パラメータ | 主要レスポンス項目 |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/issue-templates/{id}` | 複製元（`copyFrom`）または編集対象（`id`）のテンプレート詳細取得 | `id`, `projectId`, `projectName`, `name`, `description`, `active`, `items[]` |
| `GET` | `/api/masters` | 明細行のトラッカー・ステータス・優先度選択肢取得 | `trackers`, `statuses`, `priorities` |
| `GET` | `/api/projects` | 対象プロジェクト選択肢取得 | `id`, `name` |

### 保存（登録・更新）実行時

| 操作 | メソッド | エンドポイント | リクエストボディ（`IssueTemplateRequest`） | レスポンスボディ（`IssueTemplateDto`） |
| :--- | :--- | :--- | :--- | :--- |
| 新規登録 | `POST` | `/api/issue-templates` | `projectId`（`Long`, 共通時は `null`）, `name`, `description`, `active`, `items[]`（`displayOrder`, `trackerId`, `statusId`, `priorityId`, `subject`, `description`, `estimatedHours`） | 作成された `IssueTemplateDto` |
| 更新 | `PUT` | `/api/issue-templates/{id}` | 同上（明細は `template.replaceItems()` により全置換） | 更新後の `IssueTemplateDto` |

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システム挙動 | メッセージ / 遷移先 |
| :--- | :--- | :--- | :--- |
| 明細行の最後の 1 行を削除しようとする | 明細行数が 1 行の状態で「削除」をクリック | JS で削除をブロックしアラート表示 | `明細は1件以上必要です。` |
| 明細 0 件または必須項目欠落 | 全明細の題名が空白、テンプレート名が空・255 文字超、予定工数が負数等 | Backend の Bean Validation（`400`）で拒否され、Controller が `errorMessage` をモデルに設定し同フォームを再表示 | 例: `テンプレート名は必須です` / `テンプレート明細は1件以上登録してください` / `予定工数は0以上で入力してください` |
| 非管理者によるグローバルテンプレート複製 | 一般ユーザーが `projectId == null` のテンプレートを「複製して新規作成」 | `newForm()` で対象プロジェクトをクエリ `projectId` または先頭プロジェクトへ自動補正し、権限エラーにならない初期値でフォーム表示 | — |
| 権限不足（403） | 非管理者がグローバル共通テンプレートを登録・更新、または対象プロジェクト（変更前・変更後含む）の `PROJECT_MANAGE` 権限なし | Backend が `403` 返却。Controller が `BackendApiException` を捕捉し `errorMessage` 付きで同フォームを再表示 | Backend のアクセス拒否メッセージ |
| 編集・複製対象の不存在（404） | 存在しないテンプレート ID を URL 指定 | `GET` 時は `FrontendExceptionHandler` が捕捉してトップへリダイレクト | `チケットテンプレートが見つかりません: {id}` → `/` |
| セッション切れ / 未認証（401） | セッション未認証または JWT 期限切れ | `FrontendExceptionHandler` がセッションを破棄してログイン画面へリダイレクト（`POST` 時の `catch` 内で編集対象再取得を行う際も 401 ならハンドラへ伝播しログイン画面へ遷移） | `ログインしてください。` / `セッションが切れました。再度ログインしてください。` → `/login` |
| 成功時フラッシュメッセージ | 登録・更新正常終了 | 一覧画面（SCR-16）へリダイレクト | `チケットテンプレートを登録しました。` / `チケットテンプレートを更新しました。` → `/issue-templates` |
