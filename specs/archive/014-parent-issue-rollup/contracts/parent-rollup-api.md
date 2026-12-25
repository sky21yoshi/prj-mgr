# Interface Contract: 親チケット自動反映（API・画面 UI）

**Feature**: `014-parent-issue-rollup` | **Date**: 2026-12-15

## 1. REST API 契約

### `IssueResponse` 拡張（`GET /api/issues/{id}`, `PUT /api/issues/{id}` 等）

- 既存 JSON フィールドに加え、末尾に `"hasChildren": true | false` を返却する。
- `GET /api/issues/{id}` および `PUT /api/issues/{id}` では当該チケットに子チケットが 1 件以上存在する場合 `true`、0 件の場合 `false` を返却する。

### 自動反映トリガー対象エンドポイント（既存エンドポイントの副作用拡張）

| エンドポイント | 自動反映・保護の挙動 |
| :--- | :--- |
| `POST /api/issues` | `parentId` 指定時、作成後に親〜全祖先チケットを再計算 |
| `PUT /api/issues/{id}` | 対象が子チケットを持つ場合、`statusId`・`estimatedHours`・`doneRatio` の手動変更を無視して維持。更新後に旧親（変更時）および新親〜全祖先を再計算 |
| `DELETE /api/issues/{id}` | 削除後に元親〜全祖先を再計算 |
| `POST /api/issue-templates/{id}/bulk-create` | 内部の `createIssue` 経由で作成された子チケット群の親〜全祖先を再計算 |
| `POST /api/issues/bulk-edit` | 対象に子チケットを持つ親が含まれる場合、その親の `statusId`・`estimatedHours`・`doneRatio` 変更指定のみエラーにせず無視し他項目を適用。全更新後に影響する親〜全祖先を再計算 |
| `POST /api/issues/import` | UPSERT 更新対象に子チケットを持つ親が含まれる場合、その親の `status`・`estimatedHours`・`doneRatio` 上書きをエラーにせず無視し他項目を適用。全行保存後に影響する旧親・新親〜全祖先を再計算 |

## 2. フロントエンド画面 UI 契約

### チケット編集画面（`GET /issues/{id}/edit` — `templates/issues/form.html`）

- `isEdit == true` かつ `issue.hasChildren == true` の場合：
  - **ステータス**: `<select id="statusId" disabled>` として選択不可にし、`<input type="hidden" name="statusId" th:value="${issue.statusId}">` で現在値を送信。補助文言「※ 子チケットから自動集計されます」を表示。
  - **予定工数（時間）**: `<input id="estimatedHours" readonly>` として編集不可にし、補助文言「※ 子チケットから自動集計されます」を表示。
  - **進捗率（%）**: `<input id="doneRatio" readonly>` として編集不可にし、補助文言「※ 子チケットから自動集計されます」を表示。
- `isEdit == false`（新規作成）または `issue.hasChildren == false`（子なしチケット）の場合は従来どおり全項目編集可能。
