# Research: チケット・チケットテンプレートの担当者欄と担当グループ欄の統合

**Feature**: `010-unify-issue-assignee` | **Date**: 2026-12-10

## 1. データベースにおける排他担当者の表現方式

- **Decision**: `issues` テーブルの既存 2 カラム（`assignee_id REFERENCES users(id)`, `assignee_group_id REFERENCES user_groups(id)`）を維持したうえで、排他 CHECK 制約 `chk_issues_assignee_exclusive CHECK (NOT (assignee_id IS NOT NULL AND assignee_group_id IS NOT NULL))` を追加する。既存 DB 向けには、両方設定済みの行を個人ユーザー優先で整理（`UPDATE issues SET assignee_group_id = NULL WHERE assignee_id IS NOT NULL AND assignee_group_id IS NOT NULL`）した後に冪等に制約を追加する `DDL/04_enforce_exclusive_issue_assignee.sql` を作成する。
- **Rationale**:
  - PostgreSQL の外部キー制約（`ON DELETE SET NULL`）をユーザー・グループそれぞれに維持したまま、データベースレベルで完全排他（同時設定不可）を保証できる。
  - 既存 REST API の JSON フィールド（`assigneeId`, `assigneeName`, `assigneeGroupId`, `assigneeGroupName`）および CSV の 2 列互換（`担当者`, `担当グループ`）との親和性が高く、変更範囲を最小化できる（Constitution Principles IV, V）。
- **Alternatives considered**:
  - ポリモーフィックカラム（`assignee_type` + `assignee_target_id`）へテーブル構造を置換する案：PostgreSQL の外部キー制約が効かなくなり、全 API・Entity・テスト・既存クエリへの破壊的影響が大きいため不採用。

## 2. フロントエンド統合「担当者」セレクトの値エンコード方式

- **Decision**: HTML `<select>` の `<optgroup label="ユーザー">` と `<optgroup label="グループ">` を使い、送信値に型プレフィックス付きの統一フォーマットを採用する。
  - `user:<id>`（個人ユーザー）
  - `group:<id>`（グループ）
  - 画面固有の特殊値：
    - チケット起票・編集・テンプレート一括起票（共通）: `""`（未割り当て）
    - テンプレート一括起票（明細個別）: `""`（共通設定に従う）、`"unassigned"`（未割り当て）
    - チケット一括編集: `""`（変更しない）、`"__CLEAR__"`（クリア：未設定にする）
    - チケット一覧フィルタ: `""`（すべて）、`"unassigned"`（未割り当て）
- **Rationale**:
  - ユーザー ID とグループ ID は別テーブルの連番で数値が重複するため、`user:` / `group:` プレフィックスで衝突を完全に防止できる。
  - 同名のユーザーとグループが存在しても ID＋種別で一意に識別できる（FR-002）。
  - HTML 標準の `<optgroup>` により追加 JS や外部 UI ライブラリなしで視認性の高い 1 欄選択を実現できる。
- **Alternatives considered**:
  - 2 つの hidden input を JavaScript で同期する案：JS 無効時やフォーム再表示時の不整合リスクがあるため、サーバー側で単一パラメータを解析する方が堅牢。

## 3. チケット一覧検索 API における統合「未割り当て」フィルタ

- **Decision**: `GET /api/issues` に任意クエリパラメータ `Boolean unassigned` を追加し、`unassigned=true` のときは `assignee IS NULL AND assigneeGroup IS NULL` を抽出する。既存の `assigneeId`, `assigneeGroupId`, `unassignedGroup` パラメータは後方互換のため維持する。
- **Rationale**:
  - 既存の `unassignedGroup=true` は `assigneeGroup IS NULL` のみを判定するため、個人ユーザーが割り当てられたチケットも含まれてしまう。新設の `unassigned=true` により、統合担当者モデルの「未割り当て（個人・グループともに未設定）」を正確に抽出でき、既存 API クライアントの後方互換も壊さない。

## 4. 一括編集・CSV 部分更新・テンプレート個別上書きにおける排他自動切替

- **Decision**:
  - **一括編集 (`POST /api/issues/bulk-edit`)**: `assigneeId` と `assigneeGroupId` の同時指定は 400 エラー。`assigneeId` 指定時は既存チケットの `assigneeGroup` を自動クリアし、`assigneeGroupId` 指定時は既存チケットの `assignee` を自動クリアし、双方の差分を `IssueJournal` に記録する。
  - **CSV インポート (`POST /api/issues/import`)**: 1 行内で `assigneeUsername` と `assigneeGroupName` の両方に値がある場合は行エラー（All-or-Nothing ロールバック）。`UPSERT` モードで片方の列のみ含む部分更新 CSV により新しい担当が指定された場合は反対側の既存担当を自動クリアし、変更履歴に記録する（Clarification 1）。
  - **テンプレート一括起票 (`POST /api/issue-templates/{id}/bulk-create`)**: `BulkIssueItemOverride` に `Long assigneeGroupId` と `Boolean clearAssignee` を追加（既存 5 引数コンストラクタは後方互換維持）。明細単位で「共通設定に従う」「未割り当て」「個人」「グループ」を排他解決する。
- **Rationale**:
  - どの経路（単発・一括編集・テンプレート一括起票・CSV）から更新しても「個人ユーザーとグループの完全排他」と「変更履歴の正確性」が 100% 保証される。
