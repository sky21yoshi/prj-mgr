# Data Model: ユーザー情報編集機能

**Feature**: `005-user-profile-edit`  
**Date**: 2026-12-04

本機能は既存の PostgreSQL スキーマ（`users`, `projects`, `project_members`, `project_member_roles`, `roles`）をそのまま利用するため、**新規テーブルおよび DDL 変更は不要**です。

## 1. 関連エンティティ

### 1.1 `User` (`users` テーブル)

| フィールド | DB カラム | 更新可否 | バリデーション / 制約 |
| :--- | :--- | :---: | :--- |
| `id` | `id` | 不可 | 主キー（認証プリンシパルから取得） |
| `username` | `username` | **不可** | 読み取り専用（変更リクエストに含まれても無視または受け付けない） |
| `displayName` | `display_name` | **可** | 必須、最大 128 文字 |
| `email` | `email` | **可** | 必須、メール形式、最大 255 文字、他ユーザーとの一意性チェック |
| `language` | `language` | **可** | 必須、最大 16 文字（例: `"ja"`, `"en"`） |
| `passwordHash` | `password_hash` | **可** | 現在パスワード一致確認後、新パスワード（8〜128文字）をハッシュ化して保存 |
| `admin` | `is_admin` | **降格のみ可** | `true -> true`（維持）、`false -> false`（維持）、`true -> false`（降格）は許可。`false -> true`（昇格）は拒否（`403 Forbidden`） |
| `active` | `is_active` | 不可 | 本人画面からは変更不可 |

### 1.2 `ProjectMember` (`project_members` / `project_member_roles`) & `Role` (`roles`)

- **関連**: `User` (1) — (0..*) `ProjectMember` (0..*) — (0..*) `Role`
- **ロール階層判定**:
  - `Role.displayOrder` の値が小さいほど上位権限（例: `1: 管理者`, `2: 開発者`, `3: 報告者`, `4: 閲覧者`）。
  - 対象プロジェクトにおいてユーザーが現在保持するロール集合を `R_current` とし、`minOrder = min(r.displayOrder for r in R_current)` とする。
  - 追加可能なロール条件:
    - システム管理者（`user.isAdmin() == true`）: 対象プロジェクトの全ロールを追加可能（既に付与済みのロールは冪等または画面上で付与済み表示）。
    - 一般ユーザー（`user.isAdmin() == false`）: `role.displayOrder >= minOrder` を満たすロールのみ追加可能。`role.displayOrder < minOrder` のロール追加は昇格とみなし拒否（`403 Forbidden`）。
  - **削除禁止**: `R_current` に含まれる既存ロールは削除しない（`R_new = R_current ∪ { addedRole }`）。
