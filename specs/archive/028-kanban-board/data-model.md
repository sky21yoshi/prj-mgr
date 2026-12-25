# Data Model: カンバンボードの追加 (`028-kanban-board`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md)

## 1. 永続化エンティティ（変更なし・既存再利用）

データベーススキーマ変更（DDL / マイグレーション）は発生しない。以下の既存エンティティを参照・更新する。

- `Issue` (`issues`): `id`, `subject`, `dueDate`, `doneRatio`, `updatedAt`, `project`, `tracker`, `status`, `priority`, `parent`, `assignee`, `assigneeGroup`, `version`
- `IssueStatus` (`issue_statuses`): `id`, `name`, `closed`, `displayOrder`
- `Priority` (`priorities`): `id`, `name`, `displayOrder`
- `Project` (`projects`): `id`, `name`, `publicProject`
- `ProjectMember` (`project_members`) / `Role` (`roles`): `ISSUE_EDIT` 権限判定

## 2. Backend レスポンス／リクエスト DTO

### `KanbanResponse`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `today` | `LocalDate` | 基準当日（JST） |
| `includeClosed` | `boolean` | クローズ済みステータス列を含めるフラグ（既定 `true`） |
| `totalCount` | `int` | 条件一致チケット総件数 |
| `limit` | `int` | 適用された表示上限件数（既定 500、最大 500） |
| `truncated` | `boolean` | `totalCount > limit` の場合 `true` |
| `columns` | `List<KanbanColumn>` | ステータスマスタ表示順のカンバン列一覧 |

### `KanbanColumn`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `statusId` | `Long` | ステータス ID |
| `statusName` | `String` | ステータス名 |
| `closed` | `boolean` | クローズ済みステータスフラグ |
| `count` | `int` | この列に表示されるカード件数（`cards.size()`） |
| `cards` | `List<KanbanCardItem>` | 期日昇順（null 末尾）→ 優先度 `displayOrder` 昇順 → 更新日時降順 → ID 昇順のカード一覧 |

### `KanbanCardItem`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `id` | `Long` | チケット ID |
| `projectId` | `Long` | 所属プロジェクト ID |
| `projectName` | `String` | 所属プロジェクト名 |
| `trackerName` | `String` | トラッカー名 |
| `statusId` | `Long` | 現在ステータス ID |
| `statusName` | `String` | 現在ステータス名 |
| `closed` | `boolean` | クローズ済みステータスフラグ |
| `priorityName` | `String` | 優先度名 |
| `priorityDisplayOrder` | `int` | 優先度表示順 |
| `subject` | `String` | 題名 |
| `assigneeName` | `String` | 担当者表示名（個人またはグループ名＋`（グループ）`、未割り当ては `null`） |
| `dueDate` | `LocalDate` | 期日（未設定時 `null`） |
| `doneRatio` | `short` | 進捗率（0〜100） |
| `overdue` | `boolean` | `!closed && dueDate != null && dueDate.isBefore(today)` |
| `parentId` | `Long` | 親チケット ID（未設定時 `null`） |
| `hasChildren` | `boolean` | 子チケットを 1 件以上持つ場合 `true` |
| `editable` | `boolean` | 実行ユーザーが対象プロジェクトで `ISSUE_EDIT` 権限を持つ場合 `true` |
| `movable` | `boolean` | `editable && !hasChildren`（ボード上でステータス移動可能か） |

### `KanbanMoveRequest`

| フィールド | 型 | 制約 | 説明 |
| :--- | :--- | :--- | :--- |
| `statusId` | `Long` | `@NotNull`, 正の整数 | 移動先ステータス ID |

### `KanbanMoveResponse`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `issueId` | `Long` | 対象チケット ID |
| `statusId` | `Long` | 更新後ステータス ID |
| `statusName` | `String` | 更新後ステータス名 |
| `closed` | `boolean` | 更新後クローズ済みフラグ |
| `doneRatio` | `short` | 更新後進捗率 |
| `overdue` | `boolean` | 更新後期限超過フラグ |
| `changed` | `boolean` | 実際にステータス変更が行われた場合 `true`（同一ステータスなら `false`） |
| `parentRefreshRequired` | `boolean` | `changed && parentId != null`（親チケット自動集計の画面同期が必要な場合 `true`） |

## 3. バリデーション・正規化ルール

- `includeClosed`: 未指定時は `true`（全ステータス列表示）。`false` 指定時は未クローズステータス列のみ返却。
- `limit`: 未指定・1 未満は既定値 `500`、500 超は `500` に正規化。
- `assignee`: `""` / `"unassigned"` / `"user:{id}"` / `"group:{id}"` を解析（既存 `GanttController` / `CalendarController` と同一ルール）。
- `versionId`: `projectId != null` のときのみ有効。
- ステータス移動時:
  - 対象チケット不在 → `404 Not Found`
  - 移動先ステータス不在 → `400 Bad Request` / `404 Not Found`
  - `ISSUE_EDIT` 権限なし → `403 Forbidden`
  - `hasChildren == true`（子持ち親チケット） → `400 Bad Request`
