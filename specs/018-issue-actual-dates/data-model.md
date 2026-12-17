# Data Model: チケット日付項目の名称変更および開始日・完了日の追加と自動入力

**Feature**: `018-issue-actual-dates` | **Date**: 2026-12-17

## 1. エンティティ変更: `issues`（`Issue`）

### 既存・追加カラム一覧（日付関連）

| 論理名（画面・履歴表示名） | DB カラム名 | Java フィールド名 | 型 | NULL 許可 | 既定値 | 変更区分 | 説明 |
| -------------------------- | ----------- | ----------------- | -- | --------- | ------ | -------- | ---- |
| 開始予定日 | `start_date` | `startDate` | `DATE` / `LocalDate` | YES | `NULL` | 名称変更（論理名のみ） | 旧「開始日」。既存データをそのまま保持 |
| 期日 | `due_date` | `dueDate` | `DATE` / `LocalDate` | YES | `NULL` | 変更なし | 完了予定日（期日） |
| 開始日 | `actual_start_date` | `actualStartDate` | `DATE` / `LocalDate` | YES | `NULL` | **新規追加** | 実績の開始日。ステータス遷移で自動入力 |
| 完了日 | `actual_end_date` | `actualEndDate` | `DATE` / `LocalDate` | YES | `NULL` | **新規追加** | 実績の完了日。ステータス「完了」遷移で自動入力 |

### マイグレーション SQL（冪等）

- `DDL/01_create_tables.sql`: `issues` テーブル定義の `due_date DATE,` の直後に `actual_start_date DATE,` および `actual_end_date DATE,` を追加。
- `DDL/05_add_issue_actual_dates.sql`（新規作成）:

  ```sql
  ALTER TABLE issues ADD COLUMN IF NOT EXISTS actual_start_date DATE;
  ALTER TABLE issues ADD COLUMN IF NOT EXISTS actual_end_date DATE;
  ```

## 2. バリデーションルール

1. **日付形式**: 4 項目すべて ISO-8601 日付形式（`YYYY-MM-DD`）または未設定（`null`）。
2. **実績日付の未来日正規化**: `actualStartDate > today` または `actualEndDate > today`（`today = LocalDate.now(ZoneId.of("Asia/Tokyo"))`）が指定・保持されている場合は、入力ミスとして未入力（`null`）と同等に正規化してから自動入力ルールを適用する（自動入力条件を満たせば `today` が設定され、満たさなければ `null` となる）。
3. **予定日付の前後関係**: `startDate != null && dueDate != null` の場合、`startDate <= dueDate` を満たすこと（違反時はエラー）。
4. **実績日付の前後関係**: `actualStartDate != null && actualEndDate != null` の場合、`actualStartDate <= actualEndDate` を満たすこと（違反時はエラー）。
5. **予定と実績の関係**: `startDate` と `actualStartDate`、`dueDate` と `actualEndDate` の間には前後制約を設けない。

## 3. ステータス遷移と自動入力ステートマシン

基準日付: `today = LocalDate.now(ZoneId.of("Asia/Tokyo"))`

### `actualStartDate`（開始日）の決定ルール

| 条件 | 結果 |
| ---- | ---- |
| 新ステータス ∈ {`新規`, `却下`} | 自動入力・自動クリアなし（リクエスト値／既存値を維持） |
| 新ステータス ∉ {`新規`, `却下`} かつ 入力後の `actualStartDate` が `null` | `today` を自動設定 |
| 新ステータス ∉ {`新規`, `却下`} かつ 入力後の `actualStartDate` が非 `null` | その値（既存値または手動指定値）を保持 |

### `actualEndDate`（完了日）の決定ルール

| 遷移パターン | 手動で完了日を明示指定 | 結果 |
| ------------ | ---------------------- | ---- |
| 新規作成でステータス = `完了` | あり（非 `null`） | 手動指定値を採用 |
| 新規作成でステータス = `完了` | なし（`null`） | `today` を自動設定 |
| 更新で `旧ステータス != 完了` → `新ステータス == 完了` | あり（非 `null` かつ旧値と異なる／一括・CSV で明示指定） | 手動指定値を採用 |
| 更新で `旧ステータス != 完了` → `新ステータス == 完了` | なし（`null` または旧値のまま） | `today` を自動設定／上書き |
| 更新で `旧ステータス == 完了` → `新ステータス == 完了` | 任意 | 既存値を維持（手動変更・クリアはそのまま反映） |
| 更新で `旧ステータス == 完了` → `新ステータス != 完了` | 任意 | 自動クリアせず既存値を維持（手動変更・クリアはそのまま反映） |

## 4. 変更履歴（`issue_journals.details`）

| 内部キー (`field`) | 日本語表示ラベル | 値フォーマット |
| ------------------ | ---------------- | -------------- |
| `startDate` | `開始予定日`（旧: `開始日`） | `YYYY-MM-DD` / 未設定時は `未設定` |
| `dueDate` | `期日` | `YYYY-MM-DD` / 未設定時は `未設定` |
| `actualStartDate` | `開始日`（新規） | `YYYY-MM-DD` / 未設定時は `未設定` |
| `actualEndDate` | `完了日`（新規） | `YYYY-MM-DD` / 未設定時は `未設定` |

- 単体更新・一括編集・CSV 更新・親チケット自動反映のいずれの経路でも、`actualStartDate` または `actualEndDate` が変更前と異なる値になった場合（自動入力を含む）は差分エントリを記録する。
