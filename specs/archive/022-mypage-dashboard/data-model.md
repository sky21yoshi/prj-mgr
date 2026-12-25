# Data Model: マイページの充実（担当・ウォッチ・期限間近チケット）

**Feature**: `022-mypage-dashboard`  
**Date**: 2026-12-22  
**Spec**: [spec.md](spec.md)

新規のデータベーステーブル・カラム追加は行わず、既存エンティティ（`Issue`, `IssueWatcher`, `UserGroupMember`, `Project`, `IssueStatus`, `Priority`, `Tracker`, `User`, `UserGroup`）から読み取り専用のマイページ集約 DTO を生成する。

---

## 1. 追加するリポジトリ検索メソッド

- `IssueWatcherRepository`:
  - `List<IssueWatcher> findByIdUserId(Long userId)` — 指定ユーザーがウォッチャー登録しているレコード一覧を取得
- `UserGroupMemberRepository`:
  - 既存メソッドを確認し、未存在であれば `List<UserGroupMember> findByIdUserId(Long userId)` を追加

---

## 2. バックエンド レスポンス DTO モデル

### 2.1 `MyPageResponse`（ルートレスポンス）

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `today` | `LocalDate` | YES | 基準日（JST 当日、`YYYY-MM-DD`） |
| `dueSoonDays` | `int` | YES | 期限間近判定の日数しきい値（固定値 `7`） |
| `sectionLimit` | `int` | YES | 各セクションの最大表示件数（固定値 `10`） |
| `assignedTotalCount` | `int` | YES | 担当チケット（個人＋所属グループ、未クローズ・閲覧可能）の総件数 |
| `overdueTotalCount` | `int` | YES | 期限超過チケット（関与分・重複排除済み、未クローズ・閲覧可能）の総件数 |
| `dueSoonTotalCount` | `int` | YES | 期限間近チケット（JST 当日〜7 日以内、関与分・重複排除済み、未クローズ・閲覧可能）の総件数 |
| `watchedTotalCount` | `int` | YES | ウォッチ中チケット（未クローズ・閲覧可能）の総件数 |
| `assignedIssues` | `List<MyPageIssueItem>` | YES | 担当チケット一覧（最大 10 件） |
| `dueIssues` | `List<MyPageIssueItem>` | YES | 期限超過・期限間近チケット一覧（重複なし、最大 10 件） |
| `watchedIssues` | `List<MyPageIssueItem>` | YES | ウォッチ中チケット一覧（最大 10 件） |

### 2.2 `MyPageIssueItem`（各セクションのチケット行 DTO）

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `id` | `Long` | YES | チケット ID |
| `projectId` | `Long` | YES | 所属プロジェクト ID |
| `projectName` | `String` | YES | 所属プロジェクト名 |
| `trackerName` | `String` | YES | トラッカー名 |
| `statusName` | `String` | YES | ステータス名 |
| `priorityName` | `String` | YES | 優先度名 |
| `subject` | `String` | YES | チケット題名 |
| `assigneeName` | `String` | NO | 個人担当者表示名 |
| `assigneeGroupName` | `String` | NO | 担当グループ名（グループ担当行のバッジ表示に使用） |
| `dueDate` | `LocalDate` | NO | 期日 |
| `doneRatio` | `short` | YES | 進捗率（`0`〜`100`） |
| `updatedAt` | `OffsetDateTime` | YES | 更新日時 |
| `dueStatus` | `String` | YES | 期限状態（`"OVERDUE"` / `"DUE_TODAY"` / `"DUE_SOON"` / `"NORMAL"` / `"NONE"`） |
| `daysRemaining` | `Long` | NO | JST 当日から期日までの残日数（`dueDate - today`、超過時は負数、期日未設定時は `null`） |

---

## 3. 業務ルール・導出ロジック

1. **共通母集団フィルタ**:
   - 未クローズ（`status.closed == false`）であること。
   - システム管理者でない場合、`project.publicProject == true` または `project.id IN memberProjectIds` であること（閲覧権限のない非公開プロジェクトのチケットは完全除外）。
2. **担当チケット（`assignedIssues`, `assignedTotalCount`）**:
   - 条件：`assignee.id == userId` または `assigneeGroup.id IN memberGroupIds`。
   - 並び順：`dueDate` 昇順（`null` は末尾）→ `updatedAt` 降順 → `id` 降順。
   - 上限：先頭 10 件。
3. **ウォッチ中チケット（`watchedIssues`, `watchedTotalCount`）**:
   - 条件：`id IN watchedIssueIds`。
   - 並び順：`updatedAt` 降順 → `id` 降順。
   - 上限：先頭 10 件。
4. **期限超過・期限間近チケット（`dueIssues`, `overdueTotalCount`, `dueSoonTotalCount`）**:
   - 対象集合：担当チケット集合 ∪ ウォッチ中チケット集合（チケット ID で重複排除）。
   - 条件：`dueDate != null && !dueDate.isAfter(today.plusDays(7))`。
   - `overdueTotalCount`：`dueDate.isBefore(today)` の件数。
   - `dueSoonTotalCount`：`!dueDate.isBefore(today) && !dueDate.isAfter(today.plusDays(7))` の件数（本日期日を含む）。
   - 並び順：`dueDate` 昇順 → `priority.displayOrder` 降順 → `updatedAt` 降順 → `id` 降順。
   - 上限：先頭 10 件。
