# Interface & UI Contract: テンプレート一括チケット起票の共通開始日

**Feature**: `015-bulk-create-start-date`  
**Date**: 2026-12-15

## 1. Backend REST API 契約

### `POST /api/issue-templates/{id}/bulk-create`

- **認証・認可**: Bearer JWT 必須、対象プロジェクトの `ISSUE_CREATE` 権限必須（既存どおり）。
- **リクエスト JSON（追加フィールドのみ抜粋）**:

```json
{
  "projectId": 1,
  "versionId": null,
  "assigneeId": null,
  "assigneeGroupId": null,
  "parentId": null,
  "createParentChildSet": false,
  "variables": {},
  "items": [],
  "startDate": "2026-12-20"
}
```

- `startDate` は省略可（または `null`）。省略・`null` 時は作成チケットの `startDate` が `null` となる。
- `startDate` に `"2026-12-20"` 等の有効な ISO-8601 日付を指定した場合、起票される全対象チケット（親子セット同時起票時の親・子を含む）の `startDate` に同値が設定される。
- `startDate` に `"invalid-date"` 等の不正な日付文字列を指定した場合、`400 Bad Request`（`ErrorResponse`）を返し、チケットは 1 件も作成されない。

- **レスポンス JSON（201 Created）**:
  - 既存の `BulkIssueCreateResponse`（`createdCount`, `issues`）を変更なし。各 `IssueResponse.startDate` に設定された開始日が返却される。

## 2. Frontend 画面・フォーム契約

### `GET /issues/bulk-new` (`templates/issues/bulk-form.html`)

- 上部共通項目エリア（`担当者（共通・任意）` と同一 2 カラムグリッド行）に以下を追加する：
  - ラベル: `開始日（共通・任意）`
  - 入力欄: `<input id="b-start-date" name="startDate" type="date" class="form-control">`
  - 初期値: 空欄（未入力）
- テンプレート選択変更時（`onTemplateChange()`）も `#b-start-date` の入力値をクリアせず保持する。

### `POST /issues/bulk-new` (`IssueController#bulkCreate`)

- 追加パラメータ: `startDate`（任意、文字列 `YYYY-MM-DD` または空文字）
- 空文字／未指定時は `null` として Backend API へ送信する。
- 有効な `YYYY-MM-DD` 形式の場合は `LocalDate` へ変換して Backend API へ送信する。
- 不正な日付形式の場合は Backend API を呼び出さず、`errorMessage` フラッシュメッセージ（`開始日は YYYY-MM-DD 形式で指定してください`）を設定して `/issues/bulk-new` へリダイレクトする。
