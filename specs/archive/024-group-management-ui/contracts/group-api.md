# Contract: グループ管理 REST API

**Feature**: `024-group-management-ui`  
**Date**: 2026-12-22  
**Base Path**: `/api/groups`

---

## 1. `GET /api/groups`（既存拡張・後方互換）

- **認証**: 必須（Bearer JWT）
- **レスポンス (`200 OK`)**: 名称昇順の `List<UserGroupResponse>`

```json
[
  {
    "id": 1,
    "name": "開発チーム",
    "description": "バックエンド・フロントエンド開発担当",
    "createdAt": "2026-12-22T10:00:00+09:00",
    "updatedAt": "2026-12-22T10:00:00+09:00",
    "members": [
      {
        "userId": 2,
        "username": "taro",
        "displayName": "山田 太郎",
        "active": true
      }
    ]
  }
]
```

## 2. `POST /api/groups`（既存）

- **認証・認可**: 必須・システム管理者専用（非管理者は `403 Forbidden`）
- **リクエスト**: `{"name": "QAチーム", "description": "品質保証"}`
- **レスポンス**: `201 Created`（`UserGroupResponse`）、名称重複時は `409 Conflict`

## 3. `PUT /api/groups/{groupId}`（新規）

- **認証・認可**: 必須・システム管理者専用（非管理者は `403 Forbidden`）
- **リクエスト**: `{"name": "QA・テストチーム", "description": "結合テスト担当"}`
- **レスポンス**: `200 OK`（更新後の `UserGroupResponse`）、不在時は `404 Not Found`、他グループと名称重複時は `409 Conflict`

## 4. `DELETE /api/groups/{groupId}`（新規）

- **認証・認可**: 必須・システム管理者専用（非管理者は `403 Forbidden`）
- **処理**: 当該グループを参照するチケットの担当グループを `null` へ解除し、メンバー紐付けとグループを削除
- **レスポンス**: `204 No Content`、不在時は `404 Not Found`

## 5. `POST /api/groups/{groupId}/members/{userId}`（既存・無効ユーザー検証追加）

- **認証・認可**: 必須・システム管理者専用（非管理者は `403 Forbidden`）
- **レスポンス**: `201 Created`、不在時は `404 Not Found`、無効ユーザーは `400 Bad Request`、重複所属は `409 Conflict`

## 6. `DELETE /api/groups/{groupId}/members/{userId}`（新規）

- **認証・認可**: 必須・システム管理者専用（非管理者は `403 Forbidden`）
- **レスポンス**: `204 No Content`、グループまたは所属関係が存在しない場合は `404 Not Found`
