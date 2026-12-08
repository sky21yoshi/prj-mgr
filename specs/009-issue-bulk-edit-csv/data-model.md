# Data Model: チケット一括編集・CSVエクスポート／インポート機能

**Feature**: `009-issue-bulk-edit-csv` | **Date**: 2026-12-08

## 1. データベーススキーマへの影響

既存テーブル構造（`issues`, `issue_journals`, `projects`, `trackers`, `issue_statuses`, `priorities`, `versions`, `users`, `user_groups`）の変更は **なし**（DDL 追加・マイグレーション不要）。

既存の以下の制約を活用する：

- `projects.identifier` (`UNIQUE`)
- `trackers.name` (`UNIQUE`)
- `issue_statuses.name` (`UNIQUE`)
- `priorities.name` (`UNIQUE`)
- `users.username` (`UNIQUE`)
- `user_groups.name` (`UNIQUE`)
- `versions(project_id, name)` (`UNIQUE`)
- `issues.done_ratio` (`CHECK 0..100`)

---

## 2. バックエンド DTO モデル

### 2.1 一括編集リクエスト (`IssueBulkEditRequest`)

選択された複数チケットに対して「変更しない / 値設定 / クリア」を明確に区別する DTO。

| フィールド | 型 | 必須 | 説明・バリデーション |
| :--- | :--- | :---: | :--- |
| `issueIds` | `List<Long>` | 必須 | 対象チケット ID 一覧（1 件以上、重複排除・上限 100 件） |
| `trackerId` | `Long` | 任意 | 非 null 時に指定トラッカーへ更新 |
| `statusId` | `Long` | 任意 | 非 null 時に指定ステータスへ更新 |
| `priorityId` | `Long` | 任意 | 非 null 時に指定優先度へ更新 |
| `assigneeId` | `Long` | 任意 | 非 null 時に指定担当者へ更新（`clearAssignee=true` と併用不可） |
| `clearAssignee` | `boolean` | 任意 | `true` 時に担当者を `null` へクリア |
| `assigneeGroupId` | `Long` | 任意 | 非 null 時に指定担当グループへ更新（`clearAssigneeGroup=true` と併用不可） |
| `clearAssigneeGroup` | `boolean` | 任意 | `true` 時に担当グループを `null` へクリア |
| `versionId` | `Long` | 任意 | 非 null 時に指定バージョンへ更新（対象全チケットが同バージョンのプロジェクトに所属すること） |
| `clearVersion` | `boolean` | 任意 | `true` 時にバージョンを `null` へクリア |
| `startDate` | `LocalDate` | 任意 | 非 null 時に指定開始日へ更新 |
| `clearStartDate` | `boolean` | 任意 | `true` 時に開始日を `null` へクリア |
| `dueDate` | `LocalDate` | 任意 | 非 null 時に指定期日へ更新 |
| `clearDueDate` | `boolean` | 任意 | `true` 時に期日を `null` へクリア |
| `estimatedHours` | `BigDecimal` | 任意 | 非 null 時に予定工数へ更新（0 以上） |
| `clearEstimatedHours` | `boolean` | 任意 | `true` 時に予定工数を `null` へクリア |
| `doneRatio` | `Short` | 任意 | 非 null 時に進捗率へ更新（`0`〜`100`） |
| `notes` | `String` | 任意 | 各チケットの履歴に記録する共通更新コメント |

**不変条件・検証ルール**:

- 1 つ以上の変更項目または `notes` が指定されていること。
- 各チケットについて存在確認および `ISSUE_EDIT` 権限を検証すること。
- 適用後の `startDate != null && dueDate != null && startDate.isAfter(dueDate)` の場合はエラー。
- 1 件でもエラーがあれば全件ロールバック（All-or-Nothing）。

### 2.2 一括編集レスポンス (`IssueBulkEditResponse`)

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `updatedCount` | `int` | 更新されたチケット件数 |
| `issues` | `List<IssueResponse>` | 更新後のチケット情報一覧 |

### 2.3 CSV エクスポートリクエスト／レスポンス

- **リクエスト (`IssueExportRequest`)**:
  - `issueIds`: `List<Long>`（必須、1 件以上、上限 500 件）
- **レスポンス (`List<IssueExportRowResponse>`)**:
  - `id` (`Long`)
  - `projectIdentifier` (`String`)
  - `projectName` (`String`)
  - `trackerName` (`String`)
  - `statusName` (`String`)
  - `priorityName` (`String`)
  - `subject` (`String`)
  - `description` (`String`)
  - `assigneeUsername` (`String`)
  - `assigneeGroupName` (`String`)
  - `versionName` (`String`)
  - `parentId` (`Long`)
  - `startDate` (`LocalDate`)
  - `dueDate` (`LocalDate`)
  - `estimatedHours` (`BigDecimal`)
  - `doneRatio` (`short`)
  - `authorUsername` (`String`)
  - `createdAt` (`OffsetDateTime`)
  - `updatedAt` (`OffsetDateTime`)

### 2.4 CSV インポートリクエスト (`IssueCsvImportRequest`)

フロントエンドが CSV をパースし、列の存在情報と行データを JSON 化して送信する DTO。

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :---: | :--- |
| `mode` | `String` (`CREATE_ONLY` / `UPSERT`) | 必須 | 取り込みモード（デフォルト `CREATE_ONLY`） |
| `defaultProjectId` | `Long` | 任意 | 行の `projectIdentifier` が空欄のときに適用する既定プロジェクト ID |
| `presentColumns` | `Set<String>` | 必須 | CSV ヘッダーに存在した正規化列名集合（`UPSERT` 時の「列あり空欄＝クリア」vs「列なし＝維持」の判定に使用） |
| `rows` | `List<IssueCsvImportRow>` | 必須 | 取り込み対象行（1〜500 行） |

**`IssueCsvImportRow` フィールド**:

- `rowNumber` (`int`): CSV ファイル上の行番号（ヘッダーを 1 行目とし、データ行は 2 始まり）
- `id` (`String`): チケット ID 文字列（`UPSERT` 時のみ解釈、数値検証）
- `projectIdentifier` (`String`): プロジェクト識別子
- `trackerName` (`String`): トラッカー名
- `statusName` (`String`): ステータス名
- `priorityName` (`String`): 優先度名
- `subject` (`String`): 題名
- `description` (`String`): 説明
- `assigneeUsername` (`String`): 担当者ユーザー名
- `assigneeGroupName` (`String`): 担当グループ名
- `versionName` (`String`): 対象バージョン名
- `parentId` (`String`): 親チケット ID 文字列
- `startDate` (`String`): 開始日（`YYYY-MM-DD`）
- `dueDate` (`String`): 期日（`YYYY-MM-DD`）
- `estimatedHours` (`String`): 予定工数（数値）
- `doneRatio` (`String`): 進捗率（`0`〜`100` の整数）

### 2.5 CSV インポートレスポンス (`IssueCsvImportResponse`)

| フィールド | 型 | 説明 |
| :--- | :--- | :--- |
| `totalCount` | `int` | 処理総件数 |
| `createdCount` | `int` | 新規作成件数 |
| `updatedCount` | `int` | 既存更新件数 |
| `issues` | `List<IssueResponse>` | 作成・更新されたチケット情報一覧 |

---

## 3. CSV 列マッピング仕様（日英ヘッダー両対応）

| 正規化キー | 日本語ヘッダー（出力・テンプレート） | 許容する英語ヘッダー（大文字小文字無視） | 出力 | 新規作成 | 既存更新（`UPSERT`） |
| :--- | :--- | :--- | :---: | :---: | :--- |
| `id` | `ID` | `id`, `issue_id` | ○ | 無視 | 空欄＝新規、指定＝更新対象 ID |
| `project` | `プロジェクト` | `project`, `project_identifier` | ○ | 必須（画面デフォルト可） | 指定時は所属一致必須（変更不可） |
| `tracker` | `トラッカー` | `tracker`, `tracker_name` | ○ | 必須 | 列あり空欄＝エラー、列なし＝維持 |
| `status` | `ステータス` | `status`, `status_name` | ○ | 任意（既定：先頭未クローズ） | 列あり空欄＝エラー、列なし＝維持 |
| `priority` | `優先度` | `priority`, `priority_name` | ○ | 任意（既定：`is_default`） | 列あり空欄＝エラー、列なし＝維持 |
| `subject` | `題名` | `subject`, `title` | ○ | 必須（255文字以内） | 列あり空欄＝エラー、列なし＝維持 |
| `description` | `説明` | `description` | ○ | 任意 | 列あり空欄＝クリア、列なし＝維持 |
| `assignee` | `担当者` | `assignee`, `assignee_username` | ○ | 任意 | 列あり空欄＝クリア、列なし＝維持 |
| `assigneeGroup` | `担当グループ` | `assignee_group`, `group` | ○ | 任意 | 列あり空欄＝クリア、列なし＝維持 |
| `version` | `対象バージョン` | `version`, `version_name` | ○ | 任意（同プロジェクト内） | 列あり空欄＝クリア、列なし＝維持 |
| `parentId` | `親チケットID` | `parent_id`, `parent` | ○ | 任意（既存チケット ID） | 列あり空欄＝クリア（自己参照不可）、列なし＝維持 |
| `startDate` | `開始日` | `start_date` | ○ | 任意（`YYYY-MM-DD`） | 列あり空欄＝クリア、列なし＝維持 |
| `dueDate` | `期日` | `due_date` | ○ | 任意（`YYYY-MM-DD`） | 列あり空欄＝クリア、列なし＝維持 |
| `estimatedHours` | `予定工数` | `estimated_hours` | ○ | 任意（0 以上の数値） | 列あり空欄＝クリア、列なし＝維持 |
| `doneRatio` | `進捗率` | `done_ratio` | ○ | 任意（既定 `0`、`0`〜`100`） | 列あり空欄＝エラー（または既定維持ではなく明示検証）、列なし＝維持 |
| `author` | `作成者` | `author`, `author_username` | ○ | 読み取り専用（無視） | 読み取り専用（無視） |
| `createdAt` | `作成日時` | `created_at` | ○ | 読み取り専用（無視） | 読み取り専用（無視） |
| `updatedAt` | `更新日時` | `updated_at` | ○ | 読み取り専用（無視） | 読み取り専用（無視） |

> 補足: `doneRatio` は DB 上 `NOT NULL` 項目であるため、既存更新行で列が存在し空欄の場合は既存値を維持せずバリデーションエラー（または `0`〜`100` の整数必須）として明示的に通知する。必須項目（`tracker`, `status`, `priority`, `subject`, `doneRatio`）は空欄不可、任意項目（`description`, `assignee`, `assigneeGroup`, `version`, `parentId`, `startDate`, `dueDate`, `estimatedHours`）は列あり空欄でクリア、列なしで既存値維持とする。
