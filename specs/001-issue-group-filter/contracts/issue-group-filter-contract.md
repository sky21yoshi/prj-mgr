# Interface Contracts: チケット一覧画面の担当グループ絞り込みフィルター

**Feature**: `001-issue-group-filter`
**Date**: 2026-12-03

## 1. バックエンド REST API 契約

### `GET /api/issues`

既存の認証（Bearer JWT 必須）および権限フィルタ（非管理者は公開プロジェクトまたは所属プロジェクトのみ）を維持したまま、クエリパラメータを拡張する。

- **追加・関連クエリパラメータ**:
  - `assigneeGroupId` (`Long`, optional): 担当グループ ID による完全一致絞り込み
  - `unassignedGroup` (`Boolean`, optional, default `false`): `true` の場合、担当グループが未設定（`NULL`）のチケットのみ抽出する。`true` の場合は `assigneeGroupId` より優先して未設定判定を適用する。
- **既存クエリパラメータとの結合**:
  - `projectId`, `statusId`, `trackerId`, `priorityId`, `assigneeId`, `versionId`, `keyword` とすべて AND 条件で結合する。
- **レスポンス**:
  - `200 OK`: `Page<IssueResponse>`（各要素に `assigneeGroupId`, `assigneeGroupName` を含む）
  - `401 Unauthorized`: 未認証時

---

## 2. フロントエンド画面契約

### `GET /issues`（チケット一覧画面）

- **クエリパラメータ**:
  - `projectId` (`Long`, optional)
  - `statusId` (`Long`, optional)
  - `trackerId` (`Long`, optional)
  - `priorityId` (`Long`, optional)
  - `assigneeGroupId` (`String`, optional): `""`（すべて）、`"unassigned"`（未設定）、またはグループ ID の数値文字列
  - `keyword` (`String`, optional)
  - `page` (`int`, default `0`)
- **テンプレートモデル属性** (`issues/list.html`):
  - `groups`: `List<UserGroupDto>`（`GET /api/groups` から取得した全グループ一覧）
  - `assigneeGroupId`: `String`（現在の選択値を保持し、`<select>` の `th:selected` およびページネーションリンク `th:href` に使用）
- **UI 要素仕様**:
  - 検索フォーム（`<form th:action="@{/issues}" method="get">`）内に「担当グループ」ラベルと `<select id="f-assignee-group" name="assigneeGroupId">` を配置する。
  - 選択肢順序:
    1. `すべて`（`value=""`）
    2. `未設定`（`value="unassigned"`）
    3. 登録済みグループ一覧（`value="${g.id}"`, 表示テキスト `${g.name}`）
  - ページネーションリンク（「前へ」「次へ」）に `assigneeGroupId=${assigneeGroupId}` を含める。
  - 「リセット」リンク（`th:href="@{/issues}"`）により全条件を初期化する。
