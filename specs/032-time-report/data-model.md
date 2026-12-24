# Data Model: 工数集計・予実レポートの実装 (`032-time-report`)

**Date**: 2026-12-24
**Feature**: [spec.md](spec.md)

## 1. データベース変更

- **DDL 変更なし**: 既存の `time_entries`, `issues`, `projects`, `users`, `trackers`, `versions` テーブルを読み取り専用で集計する。

## 2. Backend レスポンス DTO

### 2.1 多軸集計・期間推移レスポンス（`TimeReportSummaryResponse`）

| フィールド | 型 | 制約 / 説明 |
| :--- | :--- | :--- |
| `fromDate` | `LocalDate` | 集計開始日（未指定時は JST 当月 1 日、逆転時は自動補正済み） |
| `toDate` | `LocalDate` | 集計終了日（未指定時は JST 当月末日、逆転時は自動補正済み） |
| `groupBy` | `String` | 集計軸（`"PROJECT"` / `"USER"` / `"ACTIVITY"` / `"TRACKER"`、既定 `"PROJECT"`） |
| `granularity` | `String` | 期間粒度（`"MONTHLY"` / `"WEEKLY"` / `"DAILY"`、既定 `"MONTHLY"`） |
| `totalHours` | `BigDecimal` | 絞り込み条件に一致する総実績工数（小数第 2 位 `HALF_UP`） |
| `totalEntries` | `long` | 総記録件数 |
| `breakdowns` | `List<TimeReportBreakdownRow>` | 集計軸別内訳行（工数降順・項目名昇順） |
| `periods` | `List<TimeReportPeriodRow>` | 期間粒度別推移行（期間昇順） |

- `TimeReportBreakdownRow`: `key` (`String`), `label` (`String`), `hours` (`BigDecimal`), `entryCount` (`long`), `ratioPercent` (`BigDecimal`, 小数第 1 位 `HALF_UP`)
- `TimeReportPeriodRow`: `periodKey` (`String`), `periodLabel` (`String`), `hours` (`BigDecimal`), `entryCount` (`long`)

### 2.2 予実比較レスポンス（`TimeBudgetReportResponse`）

| フィールド | 型 | 制約 / 説明 |
| :--- | :--- | :--- |
| `totalEstimatedHours` | `BigDecimal` | 予定工数合計（親子二重計上を除外したリーフ基準、小数第 2 位） |
| `totalActualHours` | `BigDecimal` | 累計実績工数合計（チケット紐付き＋未紐付け工数、小数第 2 位） |
| `unassignedIssueActualHours` | `BigDecimal` | チケット未紐付けの累計実績工数合計（小数第 2 位） |
| `totalVarianceHours` | `BigDecimal` | 差異（`totalActualHours - totalEstimatedHours`） |
| `totalConsumptionRate` | `BigDecimal` | 全体消化率（%、予定工数 `<= 0` 時は `null`、小数第 1 位） |
| `overrunIssueCount` | `int` | 予定工数超過チケット件数 |
| `projects` | `List<TimeBudgetProjectRow>` | プロジェクト別予実サマリー |
| `issues` | `List<TimeBudgetIssueRow>` | チケット別予実明細（超過優先・差異降順） |

- `TimeBudgetProjectRow`: `projectId`, `projectName`, `estimatedHours`, `actualHours`, `unassignedIssueActualHours`, `varianceHours`, `consumptionRate` (`BigDecimal` / `null`), `overrun` (`boolean`)
- `TimeBudgetIssueRow`: `issueId`, `projectId`, `projectName`, `trackerName`, `statusName`, `versionName`, `subject`, `estimatedHours` (`BigDecimal` / `null`), `actualHours` (`BigDecimal`), `varianceHours` (`BigDecimal` / `null`), `consumptionRate` (`BigDecimal` / `null`), `overrun` (`boolean`), `hasChildren` (`boolean`)

## 3. 計算・バリデーションルール

1. **超過判定 (`overrun`)**: `estimatedHours != null && estimatedHours > 0 && actualHours > estimatedHours` のとき `true`。
2. **消化率 (`consumptionRate`)**: `estimatedHours == null || estimatedHours <= 0` のときは `null`（画面表示 `-`）。それ以外は `actualHours * 100 / estimatedHours`（小数第 1 位 `HALF_UP`）。
3. **差異 (`varianceHours`)**: `estimatedHours == null` のときは `null`（チケット明細）、サマリーは `actualHours - estimatedHours`。
4. **トラッカー別未紐付け工数**: `entry.issue == null` の工数は `key = "UNASSIGNED"`, `label = "チケット未指定"` として集計する。
5. **不正な `groupBy` / `granularity`**: 未知の値は既定値（`"PROJECT"` / `"MONTHLY"`）へ安全にフォールバックする。
