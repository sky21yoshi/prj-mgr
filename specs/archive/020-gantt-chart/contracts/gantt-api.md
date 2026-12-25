# Contract: ガントチャートデータ取得 REST API

**Feature**: `020-gantt-chart`  
**Date**: 2026-12-21  
**Base Path**: `/api/gantt`

---

## `GET /api/gantt`

認証済み利用者が閲覧権限を持つプロジェクトのチケットおよびバージョン（マイルストーン）から、ガントチャート描画用のデータを取得する。

### 認証・認可

- **認証**: 必須（`Authorization: Bearer <JWT>`）
- **認可**:
  - システム管理者：全プロジェクトのチケット・バージョンを閲覧可能。
  - 一般ユーザー：公開プロジェクト（`is_public = true`）および自身がメンバーとして参加しているプロジェクトのチケット・バージョンのみ閲覧可能。
  - `projectId` が明示指定された場合：対象プロジェクトが存在しなければ `404 Not Found`、非公開プロジェクトかつ非メンバーであれば `403 Forbidden` を返却する（非公開プロジェクトのチケット・バージョンは一切返却しない）。

### クエリパラメータ

| パラメータ | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `projectId` | `Long` | 任意 | プロジェクト ID による絞り込み |
| `statusId` | `Long` | 任意 | ステータス ID による絞り込み |
| `openOnly` | `Boolean` | 任意 | `true` の場合、未クローズステータス（`is_closed = false`）のチケットのみ抽出 |
| `trackerId` | `Long` | 任意 | トラッカー ID による絞り込み |
| `priorityId` | `Long` | 任意 | 優先度 ID による絞り込み |
| `assigneeId` | `Long` | 任意 | 担当者（個人ユーザー）ID による絞り込み |
| `assigneeGroupId` | `Long` | 任意 | 担当グループ ID による絞り込み |
| `unassignedGroup` | `Boolean` | 任意 | `true` の場合、担当グループ未設定のみ抽出（後方互換） |
| `unassigned` | `Boolean` | 任意 | `true` の場合、個人・グループともに未割り当てのチケットのみ抽出 |
| `versionId` | `Long` | 任意 | 対象バージョン ID による絞り込み |
| `keyword` | `String` | 任意 | 題名または説明の部分一致検索（大文字小文字区別なし） |

### レスポンス (`200 OK`, `application/json;charset=UTF-8`)

```json
{
  "today": "2026-12-21",
  "rangeStart": "2026-11-24",
  "rangeEnd": "2027-01-29",
  "totalCount": 2,
  "maxItems": 500,
  "truncated": false,
  "items": [
    {
      "id": 10,
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "parentId": null,
      "displayParentId": null,
      "depth": 0,
      "hasChildren": true,
      "trackerName": "Feature",
      "statusName": "進行中",
      "closed": false,
      "priorityName": "通常",
      "versionId": 3,
      "versionName": "v1.0",
      "subject": "要件定義・設計",
      "assigneeName": "山田 太郎",
      "assigneeGroupName": null,
      "startDate": "2026-12-01",
      "dueDate": "2026-12-25",
      "actualStartDate": "2026-12-02",
      "actualEndDate": null,
      "doneRatio": 60,
      "delayed": false
    },
    {
      "id": 11,
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "parentId": 10,
      "displayParentId": 10,
      "depth": 1,
      "hasChildren": false,
      "trackerName": "Task",
      "statusName": "進行中",
      "closed": false,
      "priorityName": "高",
      "versionId": 3,
      "versionName": "v1.0",
      "subject": "画面設計書作成",
      "assigneeName": null,
      "assigneeGroupName": "開発チーム",
      "startDate": "2026-12-01",
      "dueDate": "2026-12-15",
      "actualStartDate": "2026-12-02",
      "actualEndDate": null,
      "doneRatio": 80,
      "delayed": true
    }
  ],
  "milestones": [
    {
      "id": 3,
      "projectId": 1,
      "projectName": "サンプルプロジェクト",
      "name": "v1.0",
      "dueDate": "2027-01-15",
      "status": "OPEN"
    }
  ]
}
```

### エラーレスポンス（共通 `ErrorResponse` 形式）

| HTTP ステータス | 条件 |
| :---: | :--- |
| `401 Unauthorized` | JWT 未付与・期限切れ・無効トークン |
| `403 Forbidden` | 閲覧権限のない非公開プロジェクトの `projectId` を指定した場合 |
| `404 Not Found` | 存在しない `projectId` を指定した場合 |
| `400 Bad Request` | 数値パラメータの型変換エラー等 |

### マイルストーン抽出ルール

- `dueDate` が設定されているバージョンのみを対象とする（`dueDate == null` は除外）。
- `projectId` 指定時：当該プロジェクトのバージョン（`versionId` も指定されていればその 1 件のみ）。
- `projectId` 未指定時：描画対象 `items` に含まれるプロジェクト ID 群のバージョン（`versionId` 指定時はその 1 件のみ、かつ利用者が閲覧可能なプロジェクトに属する場合のみ）。
- 並び順：`dueDate` 昇順 → `id` 昇順。
