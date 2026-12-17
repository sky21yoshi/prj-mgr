[← 画面詳細設計書 目次へ戻る](README.md)

# SCR-13: チケット一括編集 詳細設計書

## 1. 基本情報

| 項目 | 内容 |
| :--- | :--- |
| 画面 ID | SCR-13 |
| 画面名 | チケット一括編集 |
| URL・HTTP メソッド | `GET /issues/bulk-edit`（フォーム表示） / `POST /issues/bulk-edit`（一括更新実行） |
| テンプレートパス | `frontend/src/main/resources/templates/issues/bulk-edit.html` |
| 対応 Controller | `org.parfait.prjmgr.frontend.controller.IssueController`（`bulkEditForm`, `bulkEdit`） |
| 認証・権限要件 | ログイン必須（JWT セッション認証）。表示時は各対象チケットの閲覧権限（`GET /api/issues/{id}`）、更新時は対象チケット全件の所属プロジェクトに対する `ISSUE_EDIT` 権限が必要（1 件でも権限不足があれば `403` で全件拒否）。 |
| 概要 | チケット一覧画面（SCR-09）でチェックボックス選択された複数チケット（最大 100 件）に対し、トラッカー・ステータス・優先度・進捗率・担当者・対象バージョン・予定工数・開始日・期日・更新コメントを All-or-Nothing 方式で一括更新する画面。 |

---

## 2. レイアウト構成

![SCR-13: チケット一括編集 詳細設計書](images/SCR-13_issues_bulk_edit.png)

### 主要セクション解説

1. **アラート・エラー詳細エリア**:
   - 共通フラッシュメッセージ（`fragments/layout :: alerts`）の下に、Backend から詳細エラーリスト（`errorDetails`）が返却された場合のみ箇条書きのエラー詳細ボックス（`.alert.alert-error`）を表示する。
2. **対象チケット一覧テーブル**:
   - 一括編集の対象となる選択チケット（`selectedIssues`）を `#`・`プロジェクト`・`ステータス`（バッジ）・`題名`（詳細画面へのリンク）で一覧表示する。
3. **一括編集フォーム（`.grid-2`）**:
   - 9 つの属性項目を 2 列グリッドで配置。すべての項目が任意指定であり、「（変更しない）」または未入力のままの項目は既存値を維持する。
   - フォーム内に各対象チケットの ID を `hidden` フィールド（`name="issueIds"`）として展開する。
   - クリア可能な任意項目は、セレクトボックス内の `__CLEAR__` 選択肢または専用チェックボックスで明示的に未設定へクリアできる。
4. **更新コメント・操作ボタンエリア**:
   - 全対象チケットの履歴（`issue_journals`）に共通で記録されるコメント入力欄と、`一括更新を実行` / `キャンセル` ボタンを配置する。

---

## 3. 項目定義

| 項目名 | `name` / `id` 属性 | 種別 | 必須 | 初期値 | 入力制約・バリデーション | 表示条件・備考 |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| 対象チケット ID（隠し項目） | `name="issueIds"` | hidden（複数） | 必須 | 選択チケットの各 ID | 1 件以上、最大 100 件（重複排除・正の整数のみ有効） | `selectedIssues` 分だけ出力 |
| トラッカー | `name="trackerId"` / `id="be-tracker"` | select | 任意 | `""`（（変更しない）） | 登録済みトラッカー ID | `masters.trackers` を展開 |
| ステータス | `name="statusId"` / `id="be-status"` | select | 任意 | `""`（（変更しない）） | 登録済みステータス ID | `masters.statuses` を展開。**子チケットを持つ親チケットに対しては変更を自動スキップ（保護）** |
| 優先度 | `name="priorityId"` / `id="be-priority"` | select | 任意 | `""`（（変更しない）） | 登録済み優先度 ID | `masters.priorities` を展開 |
| 進捗率（%） | `name="doneRatio"` / `id="be-done-ratio"` | select | 任意 | `""`（（変更しない）） | 0〜100 の整数（画面選択肢は 0%〜100% の 10% 刻み） | **子チケットを持つ親チケットに対しては変更を自動スキップ（保護）** |
| 担当者 | `name="assignee"` / `id="be-assignee"` | select | 任意 | `""`（（変更しない）） | `""` / `__CLEAR__` / `user:<id>` / `group:<id>` のいずれか | 統合担当者セレクト。`optgroup` で「ユーザー」「グループ」を分類。個人・グループは完全排他（片方指定時にもう一方を自動クリア、`__CLEAR__` で両方クリア）。Controller は後方互換で `assigneeValue` / `assigneeGroupValue` も受理 |
| 対象バージョン | `name="versionValue"` / `id="be-version"` | select | 任意 | `""`（（変更しない）） | `""` / `__CLEAR__` / 対象プロジェクト内のバージョン ID | 選択チケットが単一プロジェクト（`singleProject == true`）の場合のみ活性。複数プロジェクト混在時は `disabled` となり注記を表示 |
| 予定工数（時間） | `name="estimatedHours"` / `id="be-estimated-hours"` | number | 任意 | 空文字 | `step="0.25"`, `min="0"`（0 以上の数値） | **子チケットを持つ親チケットに対しては変更・クリアを自動スキップ（保護）** |
| 予定工数をクリア | `name="clearEstimatedHours"` | checkbox | 任意 | 未チェック | `value="true"`（チェック時は `estimatedHours` を `null` 送信してクリア） | チェック時は値入力よりクリアが優先される（Controller 側で `clearEstimatedHours ? null : estimatedHours` に正規化） |
| 開始予定日 | `name="startDate"` / `id="be-start-date"` | date | 任意 | 空文字 | `YYYY-MM-DD` 形式。各チケットの有効な期日（更新後または既存値）以前であること | 整合性違反が 1 件でもあれば全件エラー |
| 開始予定日をクリア | `name="clearStartDate"` | checkbox | 任意 | 未チェック | `value="true"`（チェック時は `startDate` を `null` 送信してクリア） | チェック時は値入力よりクリアが優先される |
| 期日 | `name="dueDate"` / `id="be-due-date"` | date | 任意 | 空文字 | `YYYY-MM-DD` 形式。各チケットの有効な開始予定日（更新後または既存値）以降であること | 整合性違反が 1 件でもあれば全件エラー |
| 期日をクリア | `name="clearDueDate"` | checkbox | 任意 | 未チェック | `value="true"`（チェック時は `dueDate` を `null` 送信してクリア） | チェック時は値入力よりクリアが優先される |
| 開始日 | `name="actualStartDate"` / `id="be-actual-start-date"` | date | 任意 | 空文字 | `YYYY-MM-DD` 形式。各チケットの有効な完了日以前であること（未来日は未入力扱い） | ステータス変更時は自動入力ルール（新規・却下以外で未設定なら当日）が連動適用される |
| 開始日をクリア | `name="clearActualStartDate"` | checkbox | 任意 | 未チェック | `value="true"`（チェック時は `actualStartDate` を `null` 送信してクリア） | 自動入力条件を満たすステータス変更時は当日補完が優先される |
| 完了日 | `name="actualEndDate"` / `id="be-actual-end-date"` | date | 任意 | 空文字 | `YYYY-MM-DD` 形式。各チケットの有効な開始日以降であること（未来日は未入力扱い） | ステータス「完了」への遷移時は当日自動入力／再完了時上書きが連動適用される |
| 完了日をクリア | `name="clearActualEndDate"` | checkbox | 任意 | 未チェック | `value="true"`（チェック時は `actualEndDate` を `null` 送信してクリア） | ステータス「完了」遷移時は当日補完が優先される |
| 更新コメント | `name="notes"` / `id="be-notes"` | textarea | 任意 | 空文字 | `rows="3"` | 全対象チケットの更新履歴に記録。全属性が「変更しない」でもコメントのみ入力されていれば更新実行可能 |

---

## 4. ボタン・イベント・画面動作

| 要素 / イベント | トリガー | 処理フロー・JS 動作 | 遷移先 / リダイレクト先 |
| :--- | :--- | :--- | :--- |
| 画面初期表示 | `GET /issues/bulk-edit?issueIds=...` | 1. セッションの JWT を検証。<br>2. `issueIds` の重複排除・正の整数正規化。空ならエラーメッセージを設定して一覧へ戻す。<br>3. 各チケット詳細を `GET /api/issues/{id}` で取得し、所属プロジェクト集合から `singleProject` を判定。<br>4. 単一プロジェクトならバージョン一覧も取得し、`issues/bulk-edit` をレンダリング。 | `issues/bulk-edit`（未選択・API エラー時は `redirect:/issues`） |
| 対象チケット「題名」リンク | クリック | 該当チケットの詳細画面へ遷移する。 | `/issues/{id}`（SCR-10） |
| 「一覧へ戻る」 / 「キャンセル」ボタン | クリック | 一括編集を中断しチケット一覧へ戻る。 | `/issues`（SCR-09） |
| 「一括更新を実行」ボタン | フォーム送信（`POST /issues/bulk-edit`） | 1. `issueIds` 正規化（空なら一覧へリダイレクト）。<br>2. 統合 `assignee` パラメータを解析（`__CLEAR__` なら `clearAssignee=true, clearAssigneeGroup=true`、`user:<id>` / `group:<id>` なら対応 ID を設定、形式不正時はエラー再表示）。<br>3. `versionValue` および日付・工数のクリアフラグを `IssueBulkEditRequest` へ組み立て。<br>4. `POST /api/issues/bulk-edit` を呼び出す。<br>5. 成功時は更新件数をフラッシュメッセージに設定し一覧へリダイレクト。<br>6. Backend エラー時は `errorMessage` と `errorDetails` をモデルに設定し、対象チケット・マスタを再取得して同画面を再表示。 | 成功: `redirect:/issues`<br>エラー: `issues/bulk-edit` 再表示（JS によるクライアント側制御なし） |

---

## 5. 連携 API・データ入出力

### 初期表示時（およびエラー再表示時）

| 順序 | メソッド | エンドポイント | 用途・主要パラメータ | 主要レスポンス項目 |
| :--- | :--- | :--- | :--- | :--- |
| 1 | `GET` | `/api/issues/{id}` | 選択チケット数分ループ実行し、対象チケット情報と所属プロジェクトを取得 | `id`, `projectId`, `projectName`, `statusName`, `subject` |
| 2 | `GET` | `/api/projects` | 共通フォームモデル（`populateFormModel`）のプロジェクト一覧取得 | `List<ProjectDto>` |
| 3 | `GET` | `/api/masters` | トラッカー・ステータス・優先度の選択肢取得 | `trackers`, `statuses`, `priorities` |
| 4 | `GET` | `/api/users` | 担当者（ユーザー）選択肢取得 | `id`, `username`, `displayName` |
| 5 | `GET` | `/api/groups` | 担当者（グループ）選択肢取得 | `id`, `name` |
| 6 | `GET` | `/api/projects/{projectId}/versions` | `singleProject == true` の場合のみ対象バージョン選択肢を取得 | `id`, `name` |

### 一括更新実行時

| メソッド | エンドポイント | リクエストボディ（`IssueBulkEditRequest`） | レスポンスボディ（`IssueBulkEditResponseDto`） |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/issues/bulk-edit` | `issueIds`（`List<Long>`）, `trackerId`, `statusId`, `priorityId`, `assigneeId`, `clearAssignee`, `assigneeGroupId`, `clearAssigneeGroup`, `versionId`, `clearVersion`, `startDate`, `clearStartDate`, `dueDate`, `clearDueDate`, `estimatedHours`, `clearEstimatedHours`, `doneRatio`, `notes` | `updatedCount`（更新件数）, `issues`（`List<IssueDto>`） |

> **Backend 側トランザクション・ロールアップ処理**:
> - 単一トランザクション（All-or-Nothing）で全件検証後に更新を実行する。
> - **子持ち親チケット 3 項目保護**: `issueRollupService.hasChildren(issue.getId())` が `true` のチケットでは、`status`・`estimatedHours`（値設定・クリア両方）・`doneRatio` の更新および差分履歴記録をスキップする。
> - 更新完了後、影響を受けた親チケット集合（`affectedParentIds`）に対して `issueRollupService.recalculateAncestors` で祖先ロールアップ（ステータス・進捗率・予定工数）を再計算する。

---

## 6. エラー・エッジケース処理

| ケース | 発生条件 | 画面・システム挙動 | メッセージ / 遷移先 |
| :--- | :--- | :--- | :--- |
| チケット未選択 | `issueIds` が未指定・空・すべて不正値（0 以下） | 一覧画面へリダイレクト | フラッシュエラー: `一括編集するチケットを1件以上選択してください。` → `/issues` |
| 件数上限超過 | 選択チケットが 100 件超 | Backend が `400` 返却 → 同画面再表示 | `一括編集は1回あたり最大100件までです` |
| 変更項目未指定 | 全フィールド未変更かつ `notes` も空 | Backend が `400` 返却 → 同画面再表示 | `変更する項目または更新コメントを1つ以上指定してください` |
| 担当者形式不正 | `assignee` が `""` / `__CLEAR__` / `user:<id>` / `group:<id>` 以外 | Frontend で検知し同画面再表示 | `担当者の指定形式が不正です。` |
| 整合性エラー（All-or-Nothing） | 存在しないチケット ID・マスタ ID、開始日 > 期日（既存値との組み合わせ含む）、他プロジェクトのバージョン指定 | Backend が `400`（`BulkValidationException`）を返し全件ロールバック。`errorMessage` と `errorDetails`（各チケット別の詳細一覧）を同画面に表示 | `一括編集の入力内容に誤りがあります` ＋ `errorDetails` リスト表示 |
| 複数プロジェクト選択時の対象バージョン | 選択チケットに複数プロジェクトが混在 | `singleProject = false` となり対象バージョン `<select>` が `disabled`、注記を表示（`versions` は空リスト） | `複数プロジェクトのチケットが選択されているため、対象バージョンは一括変更できません。` |
| 子チケットを持つ親チケットが含まれる場合 | 対象チケットに子チケットが存在する親チケットが含まれる | エラーにはせず、該当チケットのみ **ステータス・予定工数・進捗率の 3 項目** の更新を自動スキップし、他項目とコメントのみ更新する | 正常完了（フラッシュ: `N 件のチケットを一括更新しました。`） |
| 権限不足（403） | 対象チケットのいずれかのプロジェクトで `ISSUE_EDIT` 権限がない（表示時は閲覧権限なし） | 表示時: 一覧へリダイレクト<br>更新時: 全件ロールバックし `403` エラーメッセージを同画面に表示 | Backend のアクセス拒否メッセージ |
| セッション切れ / 未認証（401） | セッションにトークンなし、または JWT 期限切れ | `FrontendExceptionHandler` がセッションを破棄しログイン画面へリダイレクト（`POST` 内で `BackendApiException` を catch する箇所では 401 メッセージが画面表示される場合あり） | `ログインしてください。` / `セッションが切れました。再度ログインしてください。` → `/login` |
| 成功時フラッシュメッセージ | 一括更新正常終了 | チケット一覧画面へリダイレクト | `N 件のチケットを一括更新しました。` → `/issues` |
