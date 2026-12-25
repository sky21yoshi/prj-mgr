# Contract: 活動（アクティビティ）タイムライン REST API

**Feature**: `025-activity-timeline`  
**Date**: 2026-12-23  
**Endpoint**: `GET /api/activities`

---

## `GET /api/activities`

閲覧権限のあるプロジェクト（または指定プロジェクト）における 4 種別の活動イベントを期間・種別条件で横断集約し、発生日時降順で返却する。

### 認証・認可

- **認証**: 必須（`Authorization: Bearer <JWT>`、未認証は `401 Unauthorized`）
- **認可**:
  - `projectId` 指定時：不存在プロジェクトは `404 Not Found`、閲覧権限のない非公開プロジェクトは `403 Forbidden`。
  - `projectId` 未指定時：ログインユーザーが閲覧可能なプロジェクトのみを集計対象とする。

### クエリパラメータ

| パラメータ | 型 | 必須 | 既定値 | 説明 |
| :--- | :--- | :---: | :---: | :--- |
| `projectId` | `Long` | 任意 | なし | 指定プロジェクトのみに絞り込み |
| `types` | `List<String>` | 任意 | 全 4 種別 | `ISSUE_CREATED`, `ISSUE_UPDATED`, `TIME_ENTRY`, `COMMIT` の複数指定（未指定・空時は全 4 種別） |
| `from` | `LocalDate` (`yyyy-MM-dd`) | 任意 | `to - 29日` | 開始日（JST） |
| `to` | `LocalDate` (`yyyy-MM-dd`) | 任意 | JST 当日 | 終了日（JST） |
| `limit` | `Integer` | 任意 | `100` | 最大取得件数（1〜200） |

### レスポンス (`200 OK`, `application/json;charset=UTF-8`)

```json
{
  "today": "2026-12-23",
  "fromDate": "2026-11-24",
  "toDate": "2026-12-23",
  "projectId": null,
  "selectedTypes": ["ISSUE_CREATED", "ISSUE_UPDATED", "TIME_ENTRY", "COMMIT"],
  "limit": 100,
  "truncated": false,
  "items": [
    {
      "eventType": "ISSUE_CREATED",
      "eventTypeLabel": "チケット起票",
      "sourceId": 42,
      "occurredAt": "2026-12-23T09:30:00+09:00",
      "occurredDate": "2026-12-23",
      "projectId": 1,
      "projectName": "サンプルPJ",
      "targetId": 42,
      "title": "#42 活動タイムライン実装",
      "summary": null,
      "actorName": "山田 太郎"
    }
  ]
}
```
