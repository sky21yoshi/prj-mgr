# Data Model: ロードマップ画面（バージョン別進捗・達成状況）

**Feature**: `023-roadmap-view`  
**Date**: 2026-12-22

> **DB スキーマ変更**: なし。既存の `projects` / `versions` / `issues` / `issue_statuses` / `trackers` / `priorities` / `time_entries` テーブルの読み取りのみを行う。

---

## 1. DTO 定義

### 1.1 `RoadmapIssueItem`（ロードマップ内チケット行 DTO）

| フィールド | 型 | 説明・算出ルール |
| :--- | :--- | :--- |
| `id` | `Long` | チケット ID |
| `trackerId` | `Long` | トラッカー ID |
| `trackerName` | `String` | トラッカー名 |
| `statusName` | `String` | ステータス名 |
| `closed` | `boolean` | クローズ扱いステータスか（`status.isClosed()`） |
| `rejected` | `boolean` | 却下ステータスか（`"却下".equals(status.getName())`） |
| `priorityName` | `String` | 優先度名 |
| `subject` | `String` | 題名 |
| `assigneeName` | `String` (nullable) | 個人担当者表示名 |
| `assigneeGroupName` | `String` (nullable) | 担当グループ名 |
| `dueDate` | `LocalDate` (nullable) | 期日 |
| `doneRatio` | `short` | 進捗率（0〜100） |
| `estimatedHours` | `BigDecimal` (nullable) | 予定工数 |
| `spentHours` | `BigDecimal` | 当該チケットの実績工数合計（未記録時は `0.00`） |
| `overdue` | `boolean` | 未クローズかつ `dueDate != null && dueDate.isBefore(today)` |

### 1.2 `RoadmapVersionItem`（バージョン別進捗サマリー DTO）

| フィールド | 型 | 説明・算出ルール |
| :--- | :--- | :--- |
| `id` | `Long` | バージョン ID |
| `name` | `String` | バージョン名 |
| `description` | `String` (nullable) | 説明 |
| `dueDate` | `LocalDate` (nullable) | 期日 |
| `status` | `String` | `OPEN` / `LOCKED` / `CLOSED` |
| `overdue` | `boolean` | `!"CLOSED".equals(status) && dueDate != null && dueDate.isBefore(today) && openIssueCount > 0` |
| `totalIssueCount` | `int` | 却下を除いた集計対象チケット総数（`closedIssueCount + openIssueCount`） |
| `closedIssueCount` | `int` | 却下を除いた完了済みチケット件数 |
| `openIssueCount` | `int` | 未完了チケット件数 |
| `rejectedIssueCount` | `int` | 却下チケット件数（参考表示用） |
| `progressRate` | `int` | 達成率（0〜100、整数四捨五入）。集計対象 0 件時は `0`。計算式：`round(sum(closed ? 100 : doneRatio) / totalIssueCount)` |
| `estimatedHoursTotal` | `BigDecimal` | 却下を除いた配下チケットの予定工数合計（スケール 2） |
| `spentHoursTotal` | `BigDecimal` | 却下を除いた配下チケットの実績工数合計（スケール 2） |
| `overBudget` | `boolean` | `estimatedHoursTotal > 0 && spentHoursTotal > estimatedHoursTotal` |
| `issues` | `List<RoadmapIssueItem>` | 当該バージョンに紐づくチケット一覧（却下含む、未完了→完了→却下・期日昇順・ID 昇順） |

### 1.3 `RoadmapResponse`（ロードマップ集約レスポンス DTO）

| フィールド | 型 | 説明・算出ルール |
| :--- | :--- | :--- |
| `projectId` | `Long` | 対象プロジェクト ID |
| `projectIdentifier` | `String` | プロジェクト識別子 |
| `projectName` | `String` | プロジェクト名 |
| `today` | `LocalDate` | 基準日（JST `Asia/Tokyo`） |
| `includeClosed` | `boolean` | 完了済みバージョン表示フラグ |
| `trackerId` | `Long` (nullable) | 絞り込み中トラッカー ID（未指定時は `null`） |
| `versions` | `List<RoadmapVersionItem>` | バージョン別進捗サマリー一覧（期日昇順・null 末尾 → バージョン名昇順 → ID 昇順） |
| `unassignedOpenCount` | `int` | バージョン未設定の未完了チケット総件数（`trackerId` 指定時は対象トラッカーのみ） |
| `unassignedOpenIssues` | `List<RoadmapIssueItem>` | バージョン未設定の未完了チケット一覧（最大 10 件、期日昇順・null 末尾 → 更新日時降順 → ID 降順） |

---

## 2. 業務ルール・並び順まとめ

1. **アクセス認可**: `AuthorizationService.assertCanViewProject(userId, projectId)` を必須とし、未存在は `404`、非公開プロジェクト非メンバーは `403` を返却する。
2. **バージョン表示対象**: `includeClosed == false`（既定）のときは `status != "CLOSED"` のみ返却、`true` のときは全ステータスを返却。
3. **バージョン並び順**: `dueDate ASC (nulls last)` → `name ASC` → `id ASC`。
4. **却下除外ルール**: `status.name == "却下"` のチケットは `totalIssueCount`・`closedIssueCount`・`openIssueCount`・`progressRate`・`estimatedHoursTotal`・`spentHoursTotal` から除外し、`rejectedIssueCount` に計上、配下チケット一覧 `issues` には `rejected = true` として含める。
5. **進捗率計算**: 集計対象チケット（非却下）が 0 件なら `0`。1 件以上なら各チケットの貢献値（`closed ? 100 : doneRatio`）の算術平均を四捨五入（`HALF_UP`）して `0`〜`100` の整数とする。
6. **工数超過判定**: `estimatedHoursTotal > 0` かつ `spentHoursTotal > estimatedHoursTotal` のとき `overBudget = true`。
7. **トラッカー絞り込み**: `trackerId != null` の場合、バージョン配下チケット・全集計値・バージョン未設定未完了チケットのすべてを対象トラッカーのみで算出する。
