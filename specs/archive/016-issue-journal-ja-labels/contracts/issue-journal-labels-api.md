# Interface & UI Contract: チケット更新履歴の日本語ラベル表示

**Feature**: `016-issue-journal-ja-labels`  
**Date**: 2026-12-16

## 1. Backend REST API 契約

### `GET /api/issues/{id}/journals`

- **認証・認可**: Bearer JWT 必須、対象チケット所属プロジェクトの閲覧権限必須（既存どおり）。
- **レスポンス JSON（200 OK）**:

```json
[
  {
    "id": 10,
    "issueId": 5,
    "userId": 1,
    "userName": "山田太郎",
    "notes": "対応を開始しました。",
    "details": [
      { "field": "statusId", "oldValue": 1, "newValue": 2 },
      { "field": "assigneeGroupId", "oldValue": 3, "newValue": null },
      { "field": "assigneeId", "oldValue": null, "newValue": 1 },
      { "field": "description", "oldValue": "旧説明", "newValue": "新説明" },
      { "field": "estimatedHours", "oldValue": null, "newValue": "4.00" },
      { "field": "doneRatio", "oldValue": 0, "newValue": 50 }
    ],
    "createdAt": "2026-12-16T13:30:00+09:00",
    "displayDetails": [
      "ステータス: 新規 → 進行中",
      "担当者: 開発チーム（グループ） → 山田太郎",
      "説明を更新しました",
      "予定工数: 未設定 → 4.00時間",
      "進捗率: 0% → 50%"
    ]
  }
]
```

- 既存の `details` は変更せず維持（後方互換）。
- `displayDetails` はログイン中ユーザー（`userId`）の閲覧権限を考慮して解決される。閲覧権限のない非公開プロジェクトの親チケット ID は `#ID` のみ表示し、題名を返却しない。

### `PUT /api/issues/{id}`

- 単体チケット更新時の差分記録対象を全 13 項目（`trackerId`, `statusId`, `priorityId`, `subject`, `description`, `assigneeId`, `assigneeGroupId`, `versionId`, `parentId`, `startDate`, `dueDate`, `estimatedHours`, `doneRatio`）へ拡張する。
- 子チケットを持つ親チケット（`hasChildren == true`）の保護対象 3 項目（`statusId`, `estimatedHours`, `doneRatio`）は手動変更が無視されるため差分記録されない。
- 全項目に変更がなく更新コメントも空の場合は履歴レコードを作成しない。

## 2. Frontend 画面契約

### `GET /issues/{id}` (`templates/issues/detail.html`)

- 「履歴・コメント」欄の差分表示において：
  - `j.displayDetails != null && !j.displayDetails.isEmpty()` の場合は、`j.displayDetails` の各文字列を `<li>` で表示する。
  - 後方互換フォールバックとして `j.displayDetails` が空かつ `j.details` が非空の場合のみ従来の `field: oldValue → newValue` 形式で表示する。
