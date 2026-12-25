# Data Model: カレンダー表示の追加 (`027-calendar-view`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md)

## 1. 永続化エンティティ（変更なし・既存再利用）

本機能は読み取り専用ビューであり、データベーススキーマ変更（DDL / マイグレーション）は発生しない。以下の既存エンティティを参照する。

- `Issue` (`issues`): `id`, `subject`, `startDate`, `dueDate`, `project`, `tracker`, `status` (`isClosed`), `priority`, `assignee`, `assigneeGroup`, `version`
- `Version` (`versions`): `id`, `name`, `dueDate`, `status`, `project`
- `Holiday` (`holidays`): `id`, `holidayDate`, `name`, `holidayType`
- `Project` (`projects`): `id`, `name`, `identifier`, `publicProject`

## 2. Backend レスポンス DTO

### `CalendarResponse`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `view` | `String` | 正規化後の表示モード（`"month"` または `"week"`） |
| `today` | `LocalDate` | 基準当日（JST） |
| `baseDate` | `LocalDate` | 表示基準日（月表示は対象月の 1 日、週表示は対象週の日曜日） |
| `year` | `int` | 表示年（`baseDate.getYear()`） |
| `month` | `int` | 表示月（1〜12、`baseDate.getMonthValue()`） |
| `periodStart` | `LocalDate` | 対象期間の開始日（月表示: 月初日、週表示: 日曜日） |
| `periodEnd` | `LocalDate` | 対象期間の終了日（月表示: 月末日、週表示: 土曜日） |
| `gridStart` | `LocalDate` | カレンダーグリッド左上の日曜日 |
| `gridEnd` | `LocalDate` | カレンダーグリッド右下の土曜日 |
| `totalCount` | `int` | 条件一致かつグリッド範囲内に日付を持つチケット総件数 |
| `limit` | `int` | 適用された表示上限件数（既定 500、最大 500） |
| `truncated` | `boolean` | `totalCount > limit` の場合 `true` |
| `items` | `List<CalendarIssueItem>` | 表示対象チケット一覧（上限適用済み） |
| `milestones` | `List<CalendarMilestoneItem>` | グリッド範囲内に期日を持つ閲覧可能バージョン一覧 |
| `holidays` | `List<CalendarHolidayItem>` | グリッド範囲内の祝日・休日一覧 |

### `CalendarIssueItem`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `id` | `Long` | チケット ID |
| `projectId` | `Long` | 所属プロジェクト ID |
| `projectName` | `String` | 所属プロジェクト名 |
| `trackerName` | `String` | トラッカー名 |
| `statusName` | `String` | ステータス名 |
| `closed` | `boolean` | クローズ済みステータスフラグ |
| `priorityName` | `String` | 優先度名 |
| `subject` | `String` | 題名 |
| `assigneeName` | `String` | 担当者表示名（個人またはグループ名＋`（グループ）`、未割り当ては `null`） |
| `startDate` | `LocalDate` | 開始予定日（未設定時 `null`） |
| `dueDate` | `LocalDate` | 期日（未設定時 `null`） |
| `overdue` | `boolean` | `!closed && dueDate != null && dueDate.isBefore(today)` |

### `CalendarMilestoneItem`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `id` | `Long` | バージョン ID |
| `projectId` | `Long` | 所属プロジェクト ID |
| `projectName` | `String` | 所属プロジェクト名 |
| `name` | `String` | バージョン名 |
| `dueDate` | `LocalDate` | マイルストーン期日（必須） |
| `status` | `String` | バージョン状態（`OPEN` / `LOCKED` / `CLOSED`） |

### `CalendarHolidayItem`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `id` | `Long` | 祝日 ID |
| `holidayDate` | `LocalDate` | 祝日・休日日付 |
| `name` | `String` | 休日名称 |
| `holidayType` | `String` | 区分（`NATIONAL` / `COMPANY` / `OTHER`） |

## 3. Frontend ビューモデル（グリッド構築用）

Frontend の `CalendarController`（または専用ヘルパー）は `CalendarResponseDto` を受け取り、Thymeleaf で直接描画できる週行・日セル構造を構築する。

### `CalendarDayCell`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `date` | `LocalDate` | セルの日付 |
| `inCurrentMonth` | `boolean` | 月表示時に当月内かどうか（週表示時は常に `true`） |
| `today` | `boolean` | `date.equals(today)` |
| `sunday` | `boolean` | 日曜日フラグ |
| `saturday` | `boolean` | 土曜日フラグ |
| `holidays` | `List<CalendarHolidayItemDto>` | 当日の祝日・休日一覧（複数登録時も全件保持） |
| `entries` | `List<CalendarCellEntry>` | 当日の全表示項目（マイルストーン＋チケットマーカー、ソート済み） |
| `visibleEntries` | `List<CalendarCellEntry>` | セル内に直接表示する項目（月表示は最大 4 件、週表示は全件） |
| `overflowCount` | `int` | 折りたたまれた残件数（`Math.max(0, entries.size() - visibleEntries.size())`） |

### `CalendarCellEntry`

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `entryType` | `String` | `"MILESTONE"` / `"SINGLE"` / `"DUE"` / `"START"` |
| `label` | `String` | 種別ラベル（`"マイルストーン"` / `"単日"` / `"期日"` / `"開始"`） |
| `title` | `String` | 表示テキスト（チケット: `#ID 題名`、マイルストーン: `バージョン名`） |
| `url` | `String` | 遷移先 URL（チケット: `/issues/{id}`、マイルストーン: `/projects/{projectId}/roadmap`） |
| `overdue` | `boolean` | 期限超過強調フラグ（`DUE` または `SINGLE` かつ `issue.overdue == true` のとき `true`） |
| `closed` | `boolean` | クローズ済みチケットフラグ |
| `projectName` | `String` | プロジェクト名（ツールチップ・モーダル表示用） |
| `statusName` | `String` | ステータス名（モーダル表示用） |
| `assigneeName` | `String` | 担当者名（モーダル表示用） |

## 4. バリデーション・正規化ルール

- `view`: `"week"`（大小文字無視）以外はすべて `"month"` に正規化。
- `year` / `month`: `year` は 1900〜2100、`month` は 1〜12 の範囲内のみ有効。不正または欠損時は JST 当月の年月へフォールバック。
- `date` (`YYYY-MM-DD`): 週表示の基準日（月表示でも指定可）。パース失敗または 1900〜2100 年範囲外は JST 当日へフォールバック。
- `limit`: 未指定・1 未満は既定値 `500`、500 超は `500` に正規化。
- `statusId`: 未指定・空文字は `"open"`（未クローズのみ）。`"all"` は全ステータス。正の整数は個別ステータス ID。それ以外は不正フィルタとしてエラーメッセージ表示。
- `assignee`: `""` / `"unassigned"` / `"user:{id}"` / `"group:{id}"` を解析（`GanttController` と同一ルール）。
- `versionId`: `projectId != null` のときのみ有効。
