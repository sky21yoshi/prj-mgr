# Interface Contracts: チケットテンプレートの改善

## 1. Backend REST API Contract

### 1.1 テンプレート一括起票（拡張）

- **Endpoint**: `POST /api/issue-templates/{id}/bulk-create`
- **Auth / Permission**: JWT 認証必須、`request.projectId` に対する `ISSUE_CREATE` 権限必須
- **Request Body** (`application/json`):

  ```json
  {
    "projectId": 1,
    "versionId": 2,
    "assigneeId": 3,
    "assigneeGroupId": null,
    "parentId": 10,
    "createParentChildSet": true,
    "variables": {
      "機能名": "プロフィール編集",
      "対象日": "2026-12-10"
    },
    "items": [
      {
        "templateItemId": 101,
        "included": true,
        "subject": "[プロフィール編集] 設計",
        "assigneeId": 3,
        "estimatedHours": 4.0
      },
      {
        "templateItemId": 102,
        "included": false,
        "subject": "[プロフィール編集] 実装",
        "assigneeId": null,
        "estimatedHours": 8.0
      },
      {
        "templateItemId": 103,
        "included": true,
        "subject": "[プロフィール編集] テスト",
        "assigneeId": 5,
        "estimatedHours": 3.5
      }
    ]
  }
  ```

- **Behavior**:
  1. `items` が未指定（`null`）の場合は後方互換モードとしてテンプレートの全明細を既定値で起票する。
  2. `items` が指定された場合は、`template.getItems()` の順序を保ちつつ各 `templateItemId` に対応するオーバーライドを適用し、`included != false` の明細のみ抽出する。抽出結果が 0 件の場合は `400 Bad Request`（`"起票対象の明細を1件以上選択してください"`）を返す。
  3. 不正な `templateItemId`（対象テンプレートに属さない ID）が含まれる場合は `400 Bad Request` を返す。
  4. `subject`（上書き値があれば上書き値、なければテンプレート値）および `description` に対して `{{変数名}}` を置換する。`variables` に該当キーが存在し値が非 null ならその値、存在しないまたは空白/null なら `""` に置換する。置換後の `subject` が空文字になる場合は `400 Bad Request` を返す。
  5. `assigneeId` は `override.assigneeId() != null ? override.assigneeId() : request.assigneeId()` を使用する。
  6. `createParentChildSet == true` の場合：
     - 1 件目の `parentId` = `request.parentId()`
     - 2 件目以降の `parentId` = 1 件目で作成されたチケットの `id`
- **Response (`201 Created`)**: 既存の `BulkIssueCreateResponse` (`createdCount`, `issues`)

## 2. Frontend MVC & UI Contract

### 2.1 テンプレート一覧・複製・登録・編集

- `GET /issue-templates`: 一覧の各テンプレート行に「複製して新規作成」リンク（`GET /issue-templates/new?copyFrom={id}`）を表示する。
- `GET /issue-templates/new?copyFrom={id}`:
  - `copyFrom` で指定されたテンプレートを取得し、テンプレート名に `" (コピー)"` を付与、説明・有効フラグ・全明細をフォーム初期値として設定して `issue-templates/form.html` を新規作成モード（`templateId` なし、`POST /issue-templates` 送信）で表示する。
  - 非システム管理者が `projectId == null` の共通テンプレートを複製する場合、対象プロジェクトの初期選択は選択可能な先頭プロジェクト（またはクエリ `projectId`）とし、「全プロジェクト共通」選択肢は表示しない（または無効化する）。
- `issue-templates/form.html`:
  - 明細「説明」を `<textarea name="itemDescription" rows="2">` とし、改行入力・表示を保持する。
  - 各明細行に「↑」「↓」並び替えボタンを設け、行順を入れ替えられるようにする。

### 2.2 一括チケット起票画面 (`GET / POST /issues/bulk-new`)

- `GET /issues/bulk-new`:
  - テンプレート選択時に、明細プレビューテーブル（チェックボックス `itemIncluded`、トラッカー・ステータス・優先度、題名入力 `itemSubject`、担当者セレクト `itemAssigneeId`、予定工数 `itemEstimatedHours`、説明プレビュー）を表示する。
  - 選択テンプレートの明細内の `{{変数名}}` を検出し、重複なしの変数入力欄を自動生成する。
  - 「1件目を親チケット、2件目以降を子チケットとして作成する」チェックボックス（`createParentChildSet`）を表示する。
- `POST /issues/bulk-new`:
  - 画面から送信された `itemTemplateItemId`, `itemIncludedIndex`（または行ごとの選択値）, `itemSubject`, `itemAssigneeId`, `itemEstimatedHours`, `varNames`/`varValues`, `createParentChildSet` を `BulkIssueCreateRequest` に組み立ててバックエンドへ送信する。

### 2.3 通常の新規チケット起票画面 (`GET /issues/new`)

- フォーム上部に「テンプレートから入力」セレクトボックス（対象プロジェクトで利用可能な有効テンプレート一覧）を表示する。
- テンプレート選択時：
  - 先頭（1件目）の明細の `trackerId`, `statusId`, `priorityId`, `subject`, `description`, `estimatedHours` をフォームに自動入力する。
  - 選択明細に `{{変数名}}` が含まれる場合は変数入力欄を表示し、入力値に応じて `subject` と `description` をリアルタイム展開する（未入力変数は空文字 `""` に置換）。
- プロジェクトセレクト変更時：`/issues/new?projectId={selectedProjectId}` へ遷移して利用可能なテンプレート一覧を切り替え・再読込する。
