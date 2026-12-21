# Data Model: ガントチャート機能拡張（祝日・休日表示、表示件数選択、イナズマ線）

**Feature**: `021-gantt-chart-enhancements`  
**Date**: 2026-12-21  
**Spec**: [spec.md](spec.md)

---

## 1. 新規永続化エンティティ：`holidays`（祝日・休日マスタ）

### テーブル定義（PostgreSQL 18 / `DDL/01_create_tables.sql`, `DDL/07_create_holidays.sql`）

| カラム名 | データ型 | NULL | デフォルト | 制約・キー | 説明 |
| :--- | :--- | :---: | :--- | :--- | :--- |
| `id` | `BIGINT` | NO | IDENTITY | PK (`GENERATED ALWAYS`) | 祝日 ID |
| `holiday_date` | `DATE` | NO | - | UNIQUE (`uq_holidays_date`) | 祝日・休日の日付（`YYYY-MM-DD`） |
| `name` | `VARCHAR(128)` | NO | - | - | 祝日・休日名（例：「元日」「年末休業」） |
| `holiday_type` | `VARCHAR(32)` | NO | `'NATIONAL'` | CHECK (`holiday_type IN ('NATIONAL', 'COMPANY', 'OTHER')`) | 休日区分（`NATIONAL`: 国民の祝日、`COMPANY`: 会社休日、`OTHER`: その他） |
| `created_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 作成日時 |
| `updated_at` | `TIMESTAMPTZ` | NO | `CURRENT_TIMESTAMP` | - | 更新日時 |

### JPA エンティティ：`Holiday`

- `id` (`Long`)
- `holidayDate` (`LocalDate`, `nullable = false`, `unique = true`)
- `name` (`String`, `nullable = false`, `length = 128`)
- `holidayType` (`String`, `nullable = false`, `length = 32`, デフォルト `"NATIONAL"`)
- `createdAt` (`OffsetDateTime`, `nullable = false`)
- `updatedAt` (`OffsetDateTime`, `nullable = false`)

### 初期データ（2026〜2028 年 日本の国民の祝日・振替休日・国民の休日）

- `DML/01_initial_data.sql` および `DDL/07_create_holidays.sql` に `INSERT INTO holidays (holiday_date, name, holiday_type) VALUES ... ON CONFLICT (holiday_date) DO NOTHING;` として冪等に投入する。
- 対象年：2026 年（16 日、9/22 国民の休日を含む）、2027 年（16 日、3/22 振替休日を含む）、2028 年（17 日、1/2・5/6 等ではなく 2028 年の正確な曜日・振替休日を検証して投入）。

---

## 2. バックエンド DTO モデル

### 2.1 `HolidayRequest`（登録・更新リクエスト）

| フィールド | 型 | 必須 | 制約・バリデーション |
| :--- | :--- | :---: | :--- |
| `holidayDate` | `LocalDate` | YES | `@NotNull`、既存レコードと重複不可（重複時は `409 Conflict`） |
| `name` | `String` | YES | `@NotBlank`, `@Size(max = 128)` |
| `holidayType` | `String` | NO | 未指定時は `"NATIONAL"`。許容値：`"NATIONAL"` / `"COMPANY"` / `"OTHER"` |

### 2.2 `HolidayResponse`（祝日マスタ管理レスポンス）

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `id` | `Long` | YES | 祝日 ID |
| `holidayDate` | `LocalDate` | YES | 日付（`YYYY-MM-DD`） |
| `name` | `String` | YES | 祝日・休日名 |
| `holidayType` | `String` | YES | 区分（`NATIONAL` / `COMPANY` / `OTHER`） |
| `createdAt` | `OffsetDateTime` | YES | 作成日時 |
| `updatedAt` | `OffsetDateTime` | YES | 更新日時 |

### 2.3 `GanttHolidayItem`（ガントチャート埋め込み用軽量祝日 DTO）

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `date` | `LocalDate` | YES | 祝日・休日の日付（`YYYY-MM-DD`） |
| `name` | `String` | YES | 祝日・休日名 |
| `holidayType` | `String` | YES | 区分（`NATIONAL` / `COMPANY` / `OTHER`） |

### 2.4 `GanttResponse`（既存 DTO の後方互換拡張）

既存フィールド（`today`, `rangeStart`, `rangeEnd`, `totalCount`, `maxItems`, `truncated`, `items`, `milestones`）に以下を追加する：

| 追加フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `holidays` | `List<GanttHolidayItem>` | YES | 登録済み祝日・休日一覧（日付昇順） |

- `maxItems` は既存の固定値 `500` から「今回適用された表示件数上限（`20` / `50` / `100` / `200` / `500`、既定 `100`）」へ拡張する。

---

## 3. 業務ルール・導出ロジック

1. **表示件数上限の正規化**:
   - フロントエンド許容選択肢：`[20, 50, 100, 200, 500]`。
   - ガントチャート既定値：`100`（未指定または許容外時は `100` へ補正）。
   - チケット一覧既定値：`20`（未指定または許容外時は `20` へ補正）。
   - バックエンド `GET /api/gantt` の `limit` パラメータは未指定時 `100`、1 未満は `100`、500 超は `500` へ安全補正する。
2. **イナズマ線（進捗線）の通過 X 座標算出（クライアント導出）**:
   - 基準日 `baseDate`：入力欄の日付（空・不正時は `today` へフォールバック）。
   - 基準 X 座標：`baseX = (diffDays(viewStart, baseDate) + 0.5) * dayWidth`。
   - 各表示中チケット行 `rowIdx`（中心 Y 座標 `y = (rowIdx + 0.5) * rowHeight`）の通過 X 座標：
     - `startDate == null || dueDate == null || startDate > dueDate` → `baseX`
     - 完了済み（`(doneRatio >= 100 || closed) && dueDate <= baseDate`）→ `baseX`
     - 着手予定前（`doneRatio <= 0 && !closed && startDate > baseDate`）→ `baseX`
     - 上記以外 → `barLeft + barWidth * (clamp(doneRatio, 0, 100) / 100)`（ここで `barLeft = diffDays(viewStart, startDate) * dayWidth`, `barWidth = (diffDays(startDate, dueDate) + 1) * dayWidth`）
   - 折れ線頂点列：`(baseX, 0)` → 各表示行の `(x_i, y_i)` → `(baseX, visibleRows.length * rowHeight)`。
   - 折りたたまれている非表示の子チケット行は `visibleRows` に含めないため、自動的に結線対象から除外される。
