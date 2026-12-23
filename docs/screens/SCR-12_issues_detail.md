[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-12: チケット詳細 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | `SCR-12` |
| 画面名 | チケット詳細 |
| URL・HTTP メソッド | 詳細表示: `GET /issues/{id}`<br>チケット削除: `POST /issues/{id}/delete`<br>コメント投稿: `POST /issues/{id}/journals`<br>コメント編集: `POST /issues/{id}/journals/{journalId}/edit`<br>コメント削除: `POST /issues/{id}/journals/{journalId}/delete`<br>関連チケット追加: `POST /issues/{id}/relations`<br>関連チケット解除: `POST /issues/{id}/relations/{relationId}/delete`<br>ウォッチャー追加: `POST /issues/{id}/watchers`<br>ウォッチャー削除: `POST /issues/{id}/watchers/{userId}/delete`<br>マークダウンプレビュー（内部 JSON API）: `POST /markdown/preview` |
| テンプレートパス | `frontend/src/main/resources/templates/issues/detail.html` |
| 関連静的リソース | `frontend/src/main/resources/static/js/markdown-preview.js`<br>`frontend/src/main/resources/static/css/style.css` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.IssueController`（`detail`, `delete`, `addComment`, `editComment`, `deleteComment`, `addRelation`, `deleteRelation`, `addWatcher`, `removeWatcher`）<br>`org.parfait.prjmgr.frontend.controller.MarkdownPreviewController`（`preview`） |
| 認証・権限要件 | ログイン必須（セッション内 JWT 必須）。<br>詳細閲覧には対象プロジェクトの閲覧権限（システム管理者・公開プロジェクト・所属メンバー）。<br>コメント投稿・関連チケット追加／解除・ウォッチャー追加／削除には対象プロジェクトの `ISSUE_EDIT` 権限（関連追加時は関連先プロジェクトの閲覧権限も必要）。<br>コメント編集・削除はコメント投稿者本人（対象プロジェクト閲覧権限保持）・対象プロジェクト管理者（`PROJECT_MANAGE`）・システム管理者のみ実行可能。<br>チケット削除には対象プロジェクトの `ISSUE_DELETE` 権限が必要。 |
| 概要 | チケットの属性情報、マークダウン描画された説明文、関連チケット、ウォッチャー、および日本語ラベル整形された更新履歴・コメント一覧を表示し、コメント投稿・関連／ウォッチャー管理・編集遷移・削除を実行できる画面。 |

---

## 2. レイアウト構成

![SCR-12: チケット詳細 詳細設計書](images/SCR-12_issues_detail.png)

### 主要セクション解説

1. **基本情報・説明カード**: トラッカー・ステータスバッジ、チケット番号＋題名、プロジェクト／作成者／親チケット（設定時のみ）のメタ行、右上に「編集」「一覧へ」「削除」ボタンを配置。属性テーブル（優先度・統合担当者・開始予定日／期日・開始日／完了日・バージョン・予定工数・進捗バー付き進捗率）に続き、サーバーサイドで HTML 変換・サニタイズされた説明欄を表示する。
2. **関連チケットカード（左カラム）**: 発着双方の関連一覧（種別バッジ＋相手チケットへのリンク＋「解除」ボタン）と、下部にインライン追加フォームを配置。
3. **ウォッチャーカード（右カラム）**: ウォッチャー一覧（`displayName (@username)`＋「削除」ボタン）と、下部にインライン追加フォームを配置。
4. **履歴・コメントカード**: 作成日時昇順の履歴一覧（投稿者名、日時、日本語ラベル整形済み変更差分 `displayDetails`、マークダウン描画されたコメント本文）と、マークダウン編集／プレビュータブ付きのコメント投稿フォームを配置。

---

## 3. 項目定義

### 3.1 チケット基本情報・説明（表示項目）

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| トラッカー・ステータス | - | バッジ（`.badge`） | - | `issue.trackerName`, `issue.statusName` | - | ヘッダー上部に表示 |
| チケット番号・題名 | - | 見出し（`<h1>`） | - | `'#' + issue.id + ' ' + issue.subject` | - | `<title>` にも同形式で設定 |
| プロジェクト | - | リンク（`<a>`） | - | `issue.projectName` | - | 遷移先 `/projects/{projectId}` |
| 作成者 | - | テキスト | - | `issue.authorName` | - | 作成者表示名 |
| 親チケット | - | リンク（`<a>`） | - | `'#' + issue.parentId` | - | `issue.parentId != null` の場合のみ表示。遷移先 `/issues/{parentId}` |
| 優先度 | - | テキスト | - | `issue.priorityName` | - | - |
| 担当者 | - | テキスト / バッジ | - | 排他表示 | - | 個人設定あり: `issue.assigneeName`、グループのみ: バッジ `グループ: <assigneeGroupName>`、両方未設定: `未割り当て` |
| 開始予定日 / 期日 | - | テキスト | - | `<startDate> 〜 <dueDate>` | - | 未設定側は `-` 表示 |
| 開始日 / 完了日 | - | テキスト | - | `<actualStartDate> 〜 <actualEndDate>` | - | 実績日付。未設定側は `-` 表示 |
| バージョン | - | テキスト | - | `issue.versionName` または `-` | - | 未設定時は `-` |
| 予定工数 | - | テキスト | - | `<estimatedHours> 時間` または `-` | - | 未設定時は `-` |
| 進捗率 | - | プログレスバー＋テキスト | - | `issue.doneRatio + '%'` | `0%` 〜 `100%` | `.progress-fill` の `width` に `doneRatio%` を適用 |
| 説明 | `class="markdown-body"` | HTML（`th:utext`） | - | `renderedDescription` | `MarkdownRenderer` による GFM 変換・サニタイズ済み | 空・未設定時は「説明はありません。」を表示 |

### 3.2 関連チケット・ウォッチャー・履歴・コメント項目

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :---: | :--- | :--- | :--- |
| 関連一覧項目 | - | リスト（`<li>`） | - | `r.relationType`, 相手チケット `#<id>` | - | 0 件時は「関連チケットはありません。」を表示。相手 ID は `issueFromId == issue.id ? issueToId : issueFromId` で判定 |
| 関連種別（追加用） | `name="relationType"`<br>`id="rel-type"` | `<select>` | 必須 | `"relates"` | `relates`（関連） / `blocks`（ブロック） / `duplicates`（重複） | サーバー側既定値 `"relates"` |
| 関連先チケット ID（追加用） | `name="issueToId"`<br>`id="rel-to"` | `<input type="number">` | 必須 | `""` | `min="1"`, `required`、自分自身や重複関連は不可 | - |
| ウォッチャー一覧項目 | - | リスト（`<li>`） | - | `w.displayName + ' (@' + w.username + ')'` | - | 0 件時は「ウォッチャーはいません。」を表示 |
| ウォッチャーユーザー（追加用） | `name="userId"`<br>`id="w-user"` | `<select>` | 必須 | 先頭ユーザー | `required`、登録済みユーザー ID | `users` 一覧を表示 |
| 履歴・変更差分 | - | リスト（`<ul><li>`） | - | `j.displayDetails`（フォールバック: `j.details`） | - | 0 件時は「履歴やコメントはまだありません。」を表示。**日本語ラベル表示**: `j.displayDetails` 存在時はバックエンド整形済み日本語行（例: `ステータス: 新規 → 進行中`、`担当者: 未設定 → 佐藤花子`、`担当者: 佐藤花子 → 開発チーム（グループ）`、`説明を更新しました`、`親チケット: 未設定 → #1 題名`、`予定工数: 1.00時間 → 2.50時間`、`進捗率: 0% → 50%`）を優先表示。空の場合のみ旧 `j.details` の生差分へフォールバック |
| 履歴コメント本文 | `class="markdown-body"`<br>`id="journal-body-{j.id}"` | HTML（`th:utext`） | - | `renderedJournalNotes[j.id]` | `MarkdownRenderer` による GFM 変換・サニタイズ済み | コメント本文が存在する履歴のみ表示。編集済み（`j.updatedAt != null`）時はヘッダーに「（編集済み: 日時）」を表示 |
| コメントインライン編集フォーム | `id="journal-edit-form-{j.id}"`<br>`name="notes"` | `<form>` / `<textarea>` | 必須 | `j.notes` | `required`、空白のみ不可、マークダウン記法対応 | `j.editable == true` の履歴のみ描画（初期状態 `hidden`）。「編集」「プレビュー」タブ・保存・キャンセルボタン付き |
| コメント投稿欄 | `name="notes"`<br>`id="j-notes"`<br>`data-md-input` | `<textarea>` | 必須 | `""` | `required`、マークダウン記法対応（プレースホルダ: `マークダウン記法で記述できます`） | 「編集」「プレビュー」タブ付き（`markdown-preview.js` 連携） |

---

## 4. ボタン・イベント・画面動作

| 操作・イベント | トリガー要素 | 処理フロー / JS 動作 | 遷移先 / 結果 |
| :--- | :--- | :--- | :--- |
| 編集 | `編集` ボタン | 対象チケットの編集フォームへ遷移 | `GET /issues/{id}/edit`（SCR-11） |
| 一覧へ | `一覧へ` ボタン | 当該チケットの `projectId` で絞り込んだチケット一覧へ遷移 | `GET /issues?projectId={issue.projectId}`（SCR-10） |
| 削除 | `削除` ボタン（submit） | `onclick="return confirm('このチケットを削除しますか？')"` で確認ダイアログ表示。OK で `POST /issues/{id}/delete` 送信。バックエンドで履歴削除・チケット削除後、親チケットがあれば祖先を自動再集計。フラッシュ `successMessage`（「チケットを削除しました。」）を付与 | `redirect:/issues`（SCR-10） |
| 関連チケット追加 | 関連カード内 `追加` ボタン | `POST /issues/{id}/relations` 送信。成功時は `successMessage`（「関連チケットを追加しました。」）を付与 | `redirect:/issues/{id}`（SCR-12 再描画） |
| 関連チケット解除 | 関連項目横 `解除` ボタン | `POST /issues/{id}/relations/{rid}/delete` 送信。成功時は `successMessage`（「関連チケットを削除しました。」）を付与 | `redirect:/issues/{id}`（SCR-12 再描画） |
| ウォッチャー追加 | ウォッチャーカード内 `追加` ボタン | `POST /issues/{id}/watchers` 送信（バックエンドは既に登録済みでも冪等に処理）。成功時は `successMessage`（「ウォッチャーを追加しました。」）を付与 | `redirect:/issues/{id}`（SCR-12 再描画） |
| ウォッチャー削除 | ウォッチャー項目横 `削除` ボタン | `POST /issues/{id}/watchers/{uid}/delete` 送信。成功時は `successMessage`（「ウォッチャーを削除しました。」）を付与 | `redirect:/issues/{id}`（SCR-12 再描画） |
| コメントプレビュー切替 | `[data-md-tab="preview"]` / `["write"]` (`click`) | `markdown-preview.js` により編集／プレビューを切替。プレビュー時は `POST /markdown/preview`（CSRF ヘッダ付与）を呼び出してサニタイズ済み HTML を表示 | 画面内プレビュー表示 |
| コメント投稿 | `投稿する` ボタン（submit） | `POST /issues/{id}/journals` 送信。成功時は `successMessage`（「コメントを投稿しました。」）を付与 | `redirect:/issues/{id}`（SCR-12 再描画） |
| コメントインライン編集開閉 | `[data-journal-edit-toggle]` / `[data-journal-edit-cancel]` (`click`) | `j.editable == true` のコメントに表示。「編集」押下で対象フォームを表示し本文を非表示、「キャンセル」押下でフォームをリセットして閉じ本文を再表示 | 画面内フォーム開閉 |
| コメント編集保存 | インライン編集フォーム内 `保存` ボタン（submit） | `POST /issues/{id}/journals/{journalId}/edit` 送信。空白チェック後 `PUT /api/issues/{id}/journals/{journalId}` を呼び出し、成功時は `successMessage`（「コメントを更新しました。」）を付与 | `redirect:/issues/{id}`（SCR-12 再描画） |
| コメント削除 | コメント横 `削除` ボタン（submit） | `onsubmit="return confirm('このコメントを削除しますか？')"` で確認ダイアログ表示。OK で `POST /issues/{id}/journals/{journalId}/delete` 送信（属性差分付き履歴は差分を保持して本文のみ消去）。成功時は `successMessage`（「コメントを削除しました。」）を付与 | `redirect:/issues/{id}`（SCR-12 再描画） |
| プロジェクト／親／関連リンククリック | 各 `<a>` リンク | プロジェクト詳細（`/projects/{projectId}`）または該当チケット詳細（`/issues/{targetId}`）へ遷移 | 各詳細画面 |

---

## 5. 連携 API・データ入出力

### 5.1 詳細初期表示時（`GET /issues/{id}`）

| 呼び出し API | HTTP | 用途 | 主なレスポンス項目 |
| :--- | :---: | :--- | :--- |
| `/api/issues/{id}` | `GET` | チケット詳細取得 | `IssueDto`（全基本属性＋`hasChildren`） |
| `/api/issues/{id}/journals` | `GET` | 更新履歴・コメント一覧取得（作成日時昇順） | `List<IssueJournalDto>`（`id`, `issueId`, `userId`, `userName`, `notes`, `details`, `createdAt`, `displayDetails`, `updatedAt`, `editable`） |
| `/api/issues/{id}/relations` | `GET` | 関連チケット一覧取得（発着双方） | `List<IssueRelationDto>`（`id`, `issueFromId`, `issueToId`, `relationType`, `createdAt`） |
| `/api/issues/{id}/watchers` | `GET` | ウォッチャー一覧取得 | `List<IssueWatcherDto>`（`issueId`, `userId`, `username`, `displayName`, `createdAt`） |
| `/api/users` | `GET` | ウォッチャー追加用ユーザー選択肢取得 | `List<UserDto>`（`id`, `displayName` 等） |

### 5.2 各操作時

| 画面操作 | 呼び出し API | HTTP | 主なリクエストボディ / レスポンス |
| :--- | :--- | :---: | :--- |
| チケット削除 | `/api/issues/{id}` | `DELETE` | レスポンス: `204 No Content` |
| コメント投稿 | `/api/issues/{id}/journals` | `POST` | リクエスト JSON: `{ "notes": "..." }` / レスポンス（201）: `IssueJournalDto` |
| コメント編集 | `/api/issues/{id}/journals/{journalId}` | `PUT` | リクエスト JSON: `{ "notes": "..." }` / レスポンス（200）: `IssueJournalDto` |
| コメント削除 | `/api/issues/{id}/journals/{journalId}` | `DELETE` | レスポンス: `204 No Content` |
| 関連チケット追加 | `/api/issues/{id}/relations` | `POST` | リクエスト JSON: `{ "issueToId": 2, "relationType": "relates" }` / レスポンス（201）: `IssueRelationDto` |
| 関連チケット解除 | `/api/issues/{id}/relations/{relationId}` | `DELETE` | レスポンス: `204 No Content` |
| ウォッチャー追加 | `/api/issues/{id}/watchers/{userId}` | `POST` | レスポンス（201）: `IssueWatcherDto` |
| ウォッチャー削除 | `/api/issues/{id}/watchers/{userId}` | `DELETE` | レスポンス: `204 No Content` |
| コメントプレビュー | `/markdown/preview`（フロントエンド内部） | `POST` | リクエスト JSON: `{ "text": "..." }` / レスポンス（200）: `{ "html": "..." }` |

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・サーバーの挙動 |
| :--- | :--- | :--- |
| 未認証・セッション切れ（401） | 詳細表示・各種 POST 時にセッション未認証またはバックエンド 401 | `FrontendExceptionHandler` がセッションを破棄し、`errorMessage` 付きで `/login` へリダイレクト。<br>マークダウンプレビュー時の 401 はプレビュー領域内に「セッションが切れました。再度ログインしてください。」を表示 |
| 存在しないチケット（404）・閲覧権限不足（403） | 存在しない `id` や閲覧権限のない非公開プロジェクトのチケットへアクセス | `FrontendExceptionHandler` が `BackendApiException` を捕捉し、`errorMessage` をフラッシュ設定して `/` へリダイレクト |
| コメント・関連・ウォッチャー追加時のエラー（400/403/404/409） | 編集権限不足（403）、自分自身との関連付け（400）、重複関連登録（409）、存在しない関連先チケット・閲覧権限のない関連先（404/403）、空コメント等 | `addComment` / `addRelation` / `addWatcher` 内で `BackendApiException` を捕捉し、`errorMessage` をフラッシュ設定して `/issues/{id}` へリダイレクト |
| チケット削除・関連解除・ウォッチャー削除時のエラー（403/404） | `ISSUE_DELETE` / `ISSUE_EDIT` 権限不足、対象リソース不存在 | `delete` / `deleteRelation` / `removeWatcher` では個別 catch せず `FrontendExceptionHandler` へ委譲され、`errorMessage` 付きで `/` へリダイレクト |
| 更新履歴の非公開親チケット題名保護 | 履歴の `parentId` 変更差分に含まれる親チケットが非公開プロジェクトに属し、閲覧者が権限を持たない場合 | バックエンド `IssueJournalFormatterService` が権限判定を行い、権限ありなら `#<id> <題名>`、権限なしまたは削除済みなら `#<id>` のみを `displayDetails` へ出力（題名漏洩を防止） |
| 更新履歴の削除済みマスタ・ユーザー参照 | 履歴内のトラッカー・ステータス・優先度・ユーザー・グループ・バージョンが削除済みの場合 | `IssueJournalFormatterService` が `ID: <id>`（グループは `ID: <id>（グループ）`）へ安全にフォールバック表示 |
| 履歴 `displayDetails` 未設定（後方互換） | 旧形式等で `displayDetails` が null または空の場合 | テンプレートが `j.details` を参照し `<field>: <oldValue> → <newValue>` 形式でフォールバック表示 |
| 子チケット更新による自動集計履歴 | 子チケットの更新・作成・削除で親チケットが自動集計された場合 | 親チケットの履歴にノート「子チケットの更新に伴い自動反映しました。」と変更差分（ステータス・予定工数・進捗率）が記録され、本画面の履歴・コメント欄に表示される |
| 空データ表示 | 説明・関連チケット・ウォッチャー・履歴がそれぞれ空の場合 | 各セクションに専用の空状態メッセージ（「説明はありません。」「関連チケットはありません。」「ウォッチャーはいません。」「履歴やコメントはまだありません。」）を表示 |


> 補足（2026-12-18 追記）: 履歴・コメントカードの上部に「関連コミット」カード（`GET /api/issues/{id}/commits` 連携、短縮ハッシュ GitHub リンク・メッセージ・作成者・日時）を追加。


---

## 7. 添付ファイルセクション（チケットへの画像・資料添付）

- **表示内容**: 添付件数バッジ（`N / 20 件`）、添付ファイル一覧（画像形式は `/issues/{id}/attachments/{attId}/preview` サムネイル付き・別タブ原寸確認可、ファイル名ダウンロードリンク、整形サイズ、説明、アップロード者・登録日時、ダウンロード／削除ボタン）、およびアップロードフォーム（`multipart/form-data`、`file`・`description`）。
- **連携 API**: `GET / POST / DELETE /api/issues/{issueId}/attachments` および `GET /api/issues/{issueId}/attachments/{attachmentId}/download?inline={boolean}`。
- **制約・セキュリティ**: 1 ファイル最大 10MB・1 チケット最大 20 件、許可拡張子限定（HTML/SVG/実行形式拒否）、ファイル名無害化、`X-Content-Type-Options: nosniff`、追加・削除時の `issue_journals` 自動記録。
