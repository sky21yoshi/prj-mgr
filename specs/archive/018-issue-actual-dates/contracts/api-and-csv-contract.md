# Interface Contracts: REST API・CSV・UI コントラクト

**Feature**: `018-issue-actual-dates` | **Date**: 2026-12-17

## 1. Backend REST API DTO 変更

### 1.1 `IssueRequest`（`POST /api/issues`, `PUT /api/issues/{id}`）

既存フィールドを維持し、以下の 2 フィールドを追加（いずれも任意、ISO-8601 `YYYY-MM-DD`）：

```json
{
  "startDate": "2026-12-01",
  "dueDate": "2026-12-20",
  "actualStartDate": "2026-12-17",
  "actualEndDate": null
}
```

- `startDate`: 開始予定日（任意）
- `dueDate`: 期日（任意、`startDate <= dueDate`）
- `actualStartDate`: 開始日（任意）
- `actualEndDate`: 完了日（任意、`actualStartDate <= actualEndDate`）

### 1.2 `IssueResponse`（`GET /api/issues`, `GET /api/issues/{id}`, `POST`, `PUT`）

既存フィールドを維持し、以下の 2 フィールドを追加：

- `actualStartDate`: `LocalDate`（`YYYY-MM-DD` または `null`）
- `actualEndDate`: `LocalDate`（`YYYY-MM-DD` または `null`）

### 1.3 `IssueBulkEditRequest`（`PATCH /api/issues/bulk`）

既存フィールドを維持し、以下の 4 フィールドを追加：

- `actualStartDate`: `LocalDate`（任意）
- `clearActualStartDate`: `boolean`（既定 `false`、`actualStartDate` との同時指定は 400 エラー）
- `actualEndDate`: `LocalDate`（任意）
- `clearActualEndDate`: `boolean`（既定 `false`、`actualEndDate` との同時指定は 400 エラー）

※ `clearActualStartDate` / `clearActualEndDate` が `true` の場合でも、同一リクエストで自動入力条件を満たすステータス変更が行われた場合は自動入力（当日補完）が優先される。

### 1.4 `IssueExportRowResponse`（`POST /api/issues/export`）

既存フィールドを維持し、以下の 2 フィールドを追加：

- `actualStartDate`: `LocalDate`
- `actualEndDate`: `LocalDate`

### 1.5 `IssueCsvImportRequest.IssueCsvImportRow`（`POST /api/issues/import`）

既存フィールドを維持し、以下の 2 フィールドを追加：

- `actualStartDate`: `String`（任意、`YYYY-MM-DD`）
- `actualEndDate`: `String`（任意、`YYYY-MM-DD`）
- `presentColumns` の正規化列名集合に `"actualStartDate"`, `"actualEndDate"` を追加。

### 1.6 `BulkIssueCreateRequest`（`POST /api/issue-templates/{id}/bulk-create`）

- 既存 `startDate` フィールドはそのまま「開始予定日」として利用（API スキーマ変更なし）。

## 2. CSV フォーマット契約

### 2.1 エクスポート CSV 列順（全 20 列、UTF-8 BOM 付き）

| 列番号 | 日本語ヘッダー | 英語別名（インポート時） | 備考 |
| ------ | -------------- | ------------------------ | ---- |
| 1〜11 | `ID`〜`親チケットID` | 既存どおり | 変更なし |
| 12 | `開始予定日` | `start_date`, `planned_start_date` | 旧「開始日」から名称変更 |
| 13 | `期日` | `due_date` | `開始予定日 <= 期日` |
| 14 | `開始日` | `actual_start_date` | **新規追加**（実績開始日） |
| 15 | `完了日` | `actual_end_date`, `completed_date` | **新規追加**（実績完了日、`開始日 <= 完了日`） |
| 16〜20 | `予定工数`〜`更新日時` | 既存どおり | 変更なし |

### 2.2 テンプレート CSV 列順（全 17 列）

`ID`〜`進捗率`（上記 1〜17 列から作成者・作成日時・更新日時を除いた列）。サンプル行の `開始予定日` は `2026-12-01`、`期日` は `2026-12-15`、`開始日`・`完了日` は空欄。

## 3. UI コントラクト（画面別変更点）

| 画面パス | 変更内容 |
| -------- | -------- |
| `/issues`（一覧） | テーブル列に `開始予定日`、`開始日`、`完了日` の 3 列を追加（`担当者`・`開始予定日`・`期日`・`開始日`・`完了日`・`進捗`）。未設定時は `-` 表示。 |
| `/issues/{id}`（詳細） | 属性テーブルの `開始日 / 期日` を `開始予定日 / 期日` に変更し、`開始日 / 完了日` 行を追加。履歴欄では `開始予定日`・`開始日`・`完了日` を日本語表示。 |
| `/issues/new`, `/issues/{id}/edit` | `開始日` ラベルを `開始予定日` へ変更し、`開始日`・`完了日` の日付入力欄を追加。ステータス変更時（およびテンプレート適用時）に JS で JST 当日日付を自動反映（`新規`/`却下` 以外で開始日未設定→当日、`完了` 遷移時→完了日を当日上書き）。 |
| `/issues/bulk-edit` | `開始日` を `開始予定日` へ変更し、`開始日`（クリア可）・`完了日`（クリア可）を追加。 |
| `/issues/bulk-new` | 共通項目 `開始日（共通・任意）` を `開始予定日（共通・任意）` へ変更。 |
| `/issues/import` | 列仕様リファレンス表の `開始日` を `開始予定日` へ更新し、`開始日`・`完了日` の 2 行を追加。 |
