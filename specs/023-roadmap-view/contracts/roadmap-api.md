# Contract: ロードマップ集約 REST API

**Feature**: `023-roadmap-view`  
**Date**: 2026-12-22  
**Endpoint**: `GET /api/projects/{projectId}/roadmap`

---

## `GET /api/projects/{projectId}/roadmap`

指定プロジェクトのバージョン別進捗・達成状況・工数合計・配下チケット一覧、およびバージョン未設定の未完了チケット情報を返却する。

### 認証・認可

- **認証**: 必須（`Authorization: Bearer <JWT>`、未認証は `401 Unauthorized`）
- **認可**:
  - 対象プロジェクトが存在しない場合は `404 Not Found`（共通 `ErrorResponse`）。
  - 対象プロジェクトが非公開かつログインユーザーがメンバーでもシステム管理者でもない場合は `403 Forbidden`（共通 `ErrorResponse`）。

### クエリパラメータ

| パラメータ | 型 | 必須 | 既定値 | 説明 |
| :--- | :--- | :---: | :---: | :--- |
| `includeClosed` | `boolean` | 任意 | `false` | `true` の場合、`CLOSED` ステータスのバージョンも含める |
| `trackerId` | `Long` | 任意 | なし | 指定時は当該トラッカーのチケットのみで一覧および各バージョン集計・未設定件数を算出する |

### レスポンス (`200 OK`, `application/json;charset=UTF-8`)

```json
{
  "projectId": 1,
  "projectIdentifier": "sample-prj",
  "projectName": "サンプルプロジェクト",
  "today": "2026-12-22",
  "includeClosed": false,
  "trackerId": null,
  "versions": [
    {
      "id": 3,
      "name": "v1.0",
      "description": "初回リリース",
      "dueDate": "2026-12-20",
      "status": "OPEN",
      "overdue": true,
      "totalIssueCount": 4,
      "closedIssueCount": 2,
      "openIssueCount": 2,
      "rejectedIssueCount": 1,
      "progressRate": 63,
      "estimatedHoursTotal": 20.00,
      "spentHoursTotal": 22.50,
      "overBudget": true,
      "issues": [
        {
          "id": 10,
          "trackerId": 1,
          "trackerName": "Feature",
          "statusName": "進行中",
          "closed": false,
          "rejected": false,
          "priorityName": "高",
          "subject": "ロードマップ実装",
          "assigneeName": "山田 太郎",
          "assigneeGroupName": null,
          "dueDate": "2026-12-20",
          "doneRatio": 50,
          "estimatedHours": 8.00,
          "spentHours": 10.00,
          "overdue": true
        }
      ]
    }
  ],
  "unassignedOpenCount": 2,
  "unassignedOpenIssues": []
}
```
