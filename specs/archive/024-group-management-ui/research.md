# Research: グループ管理画面（Frontend）

**Feature**: `024-group-management-ui`  
**Date**: 2026-12-22

## 1. グループ一覧 API のメンバー情報同梱と後方互換

- **Decision**: 既存の `GET /api/groups` のレスポンスを `UserGroupResponse`（`id`, `name`, `description`, `createdAt`, `updatedAt`, `members: List<GroupMemberResponse>`）へ拡張し、`userGroupRepository.findAllByOrderByNameAscIdAsc()` と `userGroupMemberRepository.findAll()` の 2 クエリで全グループと所属メンバーを一括組み立てる。
- **Rationale**:
  - 既存のチケット画面・ガントチャート画面の `UserGroupDto(id, name, description)` は追加フィールドを無視してそのまま動作するため 100% 後方互換を維持できる。
  - グループ管理画面では N+1 クエリ（グループごとのメンバー取得）を避け、50 グループ・100 ユーザー環境でも 1 リクエスト・数十ミリ秒で描画できる（SC-004）。
- **Alternatives considered**:
  - グループごとに `GET /api/groups/{id}/members` を個別呼び出しする案：グループ数に比例して HTTP・DB クエリ数が増大するため却下。

## 2. グループ編集・削除・メンバー削除 API の補完

- **Decision**: 既存の `UserController`（`/api/groups`）および `UserService` に以下の管理者専用エンドポイントを追加する：
  - `PUT /api/groups/{groupId}`（名称・説明更新、自身を除く名称一意チェック）
  - `DELETE /api/groups/{groupId}`（チケットの `assigneeGroup` 一括解除 → メンバー紐付け削除 → グループ削除）
  - `DELETE /api/groups/{groupId}/members/{userId}`（メンバー削除）
- **Rationale**:
  - DB DDL 上は `issues.assignee_group_id` が `ON DELETE SET NULL`、`user_group_members.group_id` が `ON DELETE CASCADE` だが、テスト用 H2 DB と本番 PostgreSQL の双方で JPA 永続化コンテキストを含めて確実に整合させるため、サービス層で明示的に `issueRepository.clearAssigneeGroupByGroupId(groupId)` と `userGroupMemberRepository.deleteByIdGroupId(groupId)` を実行してからグループを削除する。
  - 既存の `POST /api/groups`・`POST /api/groups/{groupId}/members/{userId}` と同じく、すべての変更系操作で `authorizationService.requireSystemAdmin(operatorUserId)` を適用する。

## 3. フロントエンド画面構成と管理者画面パターンの踏襲

- **Decision**: 既存の `AdminHolidayController`（`/admin/holidays`）・`AdminUserController`（`/admin/users`）と同一パターンで `AdminGroupController`（`/admin/groups`）および `templates/admin/groups.html` を新設し、`fragments/layout.html` の管理者ナビゲーションへ「グループ管理」リンクを追加する。
- **Rationale**:
  - 認証・管理者権限チェック（非管理者はフラッシュメッセージ「システム管理者権限が必要です」付きで `/` へリダイレクト）、CSRF 保護、PRG（Post-Redirect-Get）パターン、およびカードベース UI を既存管理画面と完全に統一できる。
- **Alternatives considered**:
  - ユーザー管理画面（`/admin/users`）内へタブ統合する案：画面が肥大化し、グループ単位のメンバー一覧・編集フォームの視認性が低下するため独立画面 `/admin/groups` を採用。
