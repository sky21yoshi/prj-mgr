# Contract: マイページ集約 REST API

**Feature**: `022-mypage-dashboard`  
**Date**: 2026-12-22  
**Endpoint**: `GET /api/mypage`

---

## `GET /api/mypage`

認証済みログインユーザー向けのマイページサマリー件数および 3 つのチケット一覧（担当・期限超過/期限間近・ウォッチ中、各最大 10 件）を一括返却する。

### 認証・認可

- **認証**: 必須（`Authorization: Bearer <JWT>`、未認証は `401 Unauthorized`）
- **認可**:
  - ログインユーザー本人（`principal.getId()`）のデータのみを返却。
  - 現在閲覧権限を持たない非公開プロジェクトのチケットは、過去に担当者やウォッチャーに登録されていたとしてもすべての集計・一覧から完全に除外する。

### レスポンス (`200 OK`, `application/json;charset=UTF-8`)

```json
{
  "today": "2026-12-22",
  "dueSoonDays": 7,
  "sectionLimit": 10,
  "assignedTotalCount": 12,
  "overdueTotalCount": 2,
  "dueSoonTotalCount": 3,
  "watchedTotalCount": 4,
  "assignedIssues": [
    {
      "id": 15,
      "projectId": 1,
      "projectName": "サンプルPJ",
      "trackerName": "Feature",
      "statusName": "進行中",
      "priorityName": "高",
      "subject": "マイページ設計",
      "assigneeName": null,
      "assigneeGroupName": "開発チーム",
      "dueDate": "2026-12-20",
      "doneRatio": 60,
      "updatedAt": "2026-12-21T15:00:00+09:00",
      "dueStatus": "OVERDUE",
      "daysRemaining": -2
    }
  ],
  "dueIssues": [
    {
      "id": 15,
      "projectId": 1,
      "projectName": "サンプルPJ",
      "trackerName": "Feature",
      "statusName": "進行中",
      "priorityName": "高",
      "subject": "マイページ設計",
      "assigneeName": null,
      "assigneeGroupName": "開発チーム",
      "dueDate": "2026-12-20",
      "doneRatio": 60,
      "updatedAt": "2026-12-21T15:00:00+09:00",
      "dueStatus": "OVERDUE",
      "daysRemaining": -2
    }
  ],
  "watchedIssues": []
}
```
