# Data Model: ガントチャート描画機能

**Feature**: `020-gantt-chart`  
**Date**: 2026-12-21  
**Spec**: [spec.md](spec.md)

本機能では新規の永続化テーブルやカラム追加は行わず、既存のエンティティ（`issues`, `versions`, `projects`, `trackers`, `issue_statuses`, `priorities`, `users`, `user_groups`）を参照して、ガントチャート描画用の読み取り専用 DTO を組み立てる。

---

## 1. 参照する既存エンティティ

| エンティティ | テーブル | 本機能で利用する主な属性 |
| :--- | :--- | :--- |
| `Issue` | `issues` | `id`, `project`, `tracker`, `status`, `priority`, `parent`, `version`, `subject`, `assignee`, `assigneeGroup`, `startDate`, `dueDate`, `actualStartDate`, `actualEndDate`, `doneRatio` |
| `Version` | `versions` | `id`, `project`, `name`, `dueDate`, `status` |
| `Project` | `projects` | `id`, `name`, `identifier`, `publicProject` |
| `IssueStatus` | `issue_statuses` | `id`, `name`, `closed` |
| `Tracker` | `trackers` | `id`, `name` |
| `Priority` | `priorities` | `id`, `name` |
| `User` | `users` | `id`, `displayName` |
| `UserGroup` | `user_groups` | `id`, `name` |

---

## 2. バックエンド レスポンス DTO モデル

### 2.1 `GanttResponse`（ルートレスポンス）

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `today` | `LocalDate` | YES | 基準日（JST 当日、`YYYY-MM-DD`） |
| `rangeStart` | `LocalDate` | YES | 初期表示期間の開始日（余白込み、`YYYY-MM-DD`） |
| `rangeEnd` | `LocalDate` | YES | 初期表示期間の終了日（余白込み、`YYYY-MM-DD`） |
| `totalCount` | `int` | YES | フィルタ条件に一致した全チケット件数（上限切り詰め前） |
| `maxItems` | `int` | YES | 1 回の描画上限件数（固定値 `500`） |
| `truncated` | `boolean` | YES | `totalCount > maxItems` の場合 `true` |
| `items` | `List<GanttIssueItem>` | YES | 階層・開始予定日順に並べ替えられた描画対象チケット一覧（最大 500 件） |
| `milestones` | `List<GanttMilestoneItem>` | YES | タイムライン上に表示するバージョン（マイルストーン）一覧（`dueDate` 昇順） |

### 2.2 `GanttIssueItem`（ガントチャート行・バー単位）

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `id` | `Long` | YES | チケット ID |
| `projectId` | `Long` | YES | 所属プロジェクト ID |
| `projectName` | `String` | YES | 所属プロジェクト名 |
| `parentId` | `Long` | NO | 親チケット ID（未設定時は `null`） |
| `displayParentId` | `Long` | NO | 描画ツリー上の親チケット ID（フィルタで親が除外されルート昇格した場合は `null`） |
| `depth` | `int` | YES | 表示階層深さ（`0` 以上、ルートは `0`） |
| `hasChildren` | `boolean` | YES | 描画対象 `items` 内にこのチケットを親とする子チケットが 1 件以上存在する場合 `true` |
| `trackerName` | `String` | YES | トラッカー名 |
| `statusName` | `String` | YES | ステータス名 |
| `closed` | `boolean` | YES | 完了扱いステータスフラグ（`issue_statuses.is_closed`） |
| `priorityName` | `String` | YES | 優先度名 |
| `versionId` | `Long` | NO | 対象バージョン ID |
| `versionName` | `String` | NO | 対象バージョン名 |
| `subject` | `String` | YES | チケット題名 |
| `assigneeName` | `String` | NO | 担当者表示名（個人ユーザー） |
| `assigneeGroupName` | `String` | NO | 担当グループ名 |
| `startDate` | `LocalDate` | NO | 開始予定日 |
| `dueDate` | `LocalDate` | NO | 期日 |
| `actualStartDate` | `LocalDate` | NO | 開始日（実績） |
| `actualEndDate` | `LocalDate` | NO | 完了日（実績） |
| `doneRatio` | `short` | YES | 進捗率（`0`〜`100`） |
| `delayed` | `boolean` | YES | 遅延フラグ（`!closed && dueDate != null && dueDate.isBefore(today)`） |

### 2.3 `GanttMilestoneItem`（マイルストーン目印単位）

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `id` | `Long` | YES | バージョン ID |
| `projectId` | `Long` | YES | 所属プロジェクト ID |
| `projectName` | `String` | YES | 所属プロジェクト名 |
| `name` | `String` | YES | バージョン名 |
| `dueDate` | `LocalDate` | YES | マイルストーン期日（`due_date` が NULL のバージョンは対象外） |
| `status` | `String` | YES | バージョンステータス（`OPEN` / `CLOSED` 等） |

---

## 3. 業務ルール・導出ロジック

1. **同一階層内の並び順**:
   - `startDate` 昇順（`null` は末尾）
   - `dueDate` 昇順（`null` は末尾）
   - `id` 昇順
2. **親子階層構築とルート昇格**:
   - フィルタ一致集合 `matchedIds` に `parentId` が含まれない場合（または自己参照の場合）、`displayParentId = null`, `depth = 0` のルート行として配置する。
   - 反復 DFS で親直下に子・孫を再帰出力し、循環参照がある場合も重複・欠落なく全件を 1 回ずつ出力する。
   - `hasChildren` は上限 500 件トリミング後の `items` 内で子が存在するかどうかで確定する（折りたたみボタン押下時に子が存在しない空トグルを防ぐため）。
3. **予定バー／マーカーの描画種別（クライアント導出）**:
   - `startDate != null && dueDate != null`（かつ `startDate <= dueDate`）：予定期間バー（幅 = `dueDate - startDate + 1` 日）＋進捗率（`doneRatio`%）塗りつぶし
   - `startDate != null && dueDate == null`：開始予定日当日の単日マーカー（開始点）
   - `startDate == null && dueDate != null`：期日当日の単日マーカー（締切点）
   - `startDate == null && dueDate == null`：予定バー描画なし
4. **実績バーの描画種別（クライアント導出、実績表示 ON 時）**:
   - `actualStartDate != null && actualEndDate != null`（かつ `actualStartDate <= actualEndDate`）：確定実績バー（`actualStartDate`〜`actualEndDate`）
   - `actualStartDate != null && actualEndDate == null && !closed`：進行中実績バー（`actualStartDate`〜`max(actualStartDate, today)`）
   - `actualStartDate != null && actualEndDate == null && closed`：開始日単日マーカー（完了日未記録）
   - `actualStartDate == null && actualEndDate != null`：完了日単日マーカー（開始日未記録）
   - 両方 `null`：実績バー描画なし
5. **初期表示期間（`rangeStart`〜`rangeEnd`）**:
   - 描画対象 `items`（最大 500 件）の `startDate`, `dueDate`, `actualStartDate`, `actualEndDate`（進行中実績の場合は `today` も候補に含める）および `milestones` の `dueDate` から最小日 `minDate` と最大日 `maxDate` を算出する。
   - 候補日付が 1 件以上ある場合：`rangeStart = minDate.minusDays(7)`, `rangeEnd = maxDate.plusDays(14)`。
   - 候補日付が 0 件の場合：`rangeStart = today.minusMonths(1)`, `rangeEnd = today.plusMonths(1)`。
6. **フロントエンドの一時表示状態（クライアントメモリのみ、永続化なし）**:
   - `scale`: `"day"`（デフォルト） | `"week"` | `"month"`
   - `viewStart` / `viewEnd`: 現在のタイムライン表示期間（初期値は `rangeStart` / `rangeEnd`、前後シフトで更新）
   - `showActual`: `true`（デフォルト） | `false`
   - `collapsedIds`: `Set<Long>`（折りたたまれている親チケット ID 集合）
