# Data Model: グループ管理画面（Frontend）

**Feature**: `024-group-management-ui`  
**Date**: 2026-12-22

> **DB スキーマ変更**: なし。既存の `user_groups`、`user_group_members`、`users`、`issues` テーブルをそのまま利用する。

---

## 1. DTO 定義

### 1.1 `GroupMemberResponse`（グループ所属メンバー DTO）

| フィールド | 型 | 説明・制約 |
| :--- | :--- | :--- |
| `userId` | `Long` | ユーザー ID |
| `username` | `String` | ユーザー名 |
| `displayName` | `String` | 表示名 |
| `active` | `boolean` | ユーザー有効フラグ |

### 1.2 `UserGroupResponse`（グループ詳細レスポンス DTO）

| フィールド | 型 | 説明・制約 |
| :--- | :--- | :--- |
| `id` | `Long` | グループ ID |
| `name` | `String` | グループ名（必須・1〜128 文字・一意） |
| `description` | `String` (nullable) | 説明（任意） |
| `createdAt` | `OffsetDateTime` | 作成日時 |
| `updatedAt` | `OffsetDateTime` | 更新日時 |
| `members` | `List<GroupMemberResponse>` | 所属メンバー一覧（`displayName ASC` → `userId ASC`） |

### 1.3 `GroupUpdateRequest`（グループ更新リクエスト DTO、既存 `GroupCreateRequest` と同一制約）

| フィールド | 型 | バリデーション制約 |
| :--- | :--- | :--- |
| `name` | `String` | `@NotBlank`、`@Size(max = 128)`、前後空白トリム後に自身以外の既存グループ名と重複不可（重複時は `409 Conflict`） |
| `description` | `String` (nullable) | 任意（空白のみの場合は `null` 正規化） |

---

## 2. 業務ルール

1. **システム管理者権限**: 作成・更新・削除・メンバー追加・メンバー削除のすべてにおいて `AuthorizationService.requireSystemAdmin(operatorUserId)` を検証し、非管理者は `403 Forbidden` とする。
2. **グループ一覧並び順**: 名称昇順 → ID 昇順（`findAllByOrderByNameAscIdAsc`）。
3. **メンバー追加検証**:
   - 対象グループまたは対象ユーザーが存在しない場合は `404 Not Found`。
   - 無効化（`active == false`）されたユーザーは追加不可（`400 Bad Request`）。
   - 既に所属済みの場合は `409 Conflict`。
4. **メンバー削除検証**:
   - 対象グループまたは該当メンバー紐付けが存在しない場合は `404 Not Found`。
5. **グループ削除整合処理**:
   - 対象グループが存在しない場合は `404 Not Found`。
   - 削除時、当該グループを担当グループとする全チケットの `assigneeGroup` を `null` へ更新し、当該グループの全 `user_group_members` を削除した上で `user_groups` レコードを削除する。
6. **UI メンバー候補フィルタ**:
   - 各グループのメンバー追加ドロップダウンには `user.active() == true` かつ当該グループの `members` に含まれないユーザーのみを表示する。
