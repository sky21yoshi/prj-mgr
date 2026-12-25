# Data Model: チケット一覧画面の担当グループ絞り込みフィルター

**Feature**: `001-issue-group-filter`
**Date**: 2026-12-03

本機能では既存のデータベーススキーマ（`issues.assignee_group_id` および `user_groups` テーブル）をそのまま利用するため、DDL の新規追加・変更は不要である。

## 1. 既存エンティティと関連

### Issue（チケット）
- **物理テーブル**: `issues`
- **関連フィールド**:
  - `assigneeGroup` (`UserGroup`, `@ManyToOne(fetch = FetchType.LAZY)`, カラム `assignee_group_id` nullable)
  - 既存インデックス: `idx_issues_assignee_group_id` ON `issues (assignee_group_id)`
- **絞り込みルール**:
  - 特定グループ指定時（`unassignedGroup != true` かつ `assigneeGroupId != null`）: `issues.assignee_group_id = :assigneeGroupId`
  - 未設定指定時（`unassignedGroup == true`）: `issues.assignee_group_id IS NULL`
  - すべて指定時（両方未指定）: 担当グループによる絞り込み条件を付与しない

### UserGroup（ユーザーグループ）
- **物理テーブル**: `user_groups`
- **利用フィールド**:
  - `id` (`Long`): 一覧フィルターの選択値
  - `name` (`String`): ドロップダウン選択肢および一覧テーブル上のバッジ表示名

## 2. 検索条件モデル（画面・API 間）

| 項目 | 画面入力値 (`GET /issues`) | バックエンド API (`GET /api/issues`) | 意味 |
| :--- | :--- | :--- | :--- |
| すべて（既定値） | `assigneeGroupId` 未指定または `""` | `assigneeGroupId=null`, `unassignedGroup=false` | 担当グループで絞り込まない |
| 未設定 | `assigneeGroupId="unassigned"` | `assigneeGroupId=null`, `unassignedGroup=true` | `assigneeGroup IS NULL` のチケットのみ抽出 |
| 特定グループ | `assigneeGroupId="<数値>"` | `assigneeGroupId=<Long>`, `unassignedGroup=false` | 指定グループ ID のチケットのみ抽出 |
| 不正文字列 | 数値変換不可の文字列 | 安全なフォールバック（0 件表示） | 例外で画面停止させない |
