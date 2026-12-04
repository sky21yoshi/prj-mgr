# Data Model: チケットテンプレートの改善

## 1. 永続化エンティティ（DDL変更なし）

既存の `issue_templates` および `issue_template_items` テーブルをそのまま使用する。

- **`IssueTemplate` (`issue_templates`)**
  - `id` (Long, PK)
  - `project` (Project, nullable — `null` の場合は全プロジェクト共通)
  - `name` (String, not null, max 255)
  - `description` (String, TEXT)
  - `active` (boolean)
  - `items` (`List<IssueTemplateItem>`, `displayOrder` 昇順)
- **`IssueTemplateItem` (`issue_template_items`)**
  - `id` (Long, PK)
  - `template` (IssueTemplate, FK)
  - `displayOrder` (int — 画面上の上下並び替え結果が `1..N` として保存される)
  - `tracker` (Tracker, FK)
  - `status` (IssueStatus, FK)
  - `priority` (Priority, FK)
  - `subject` (String, not null, max 255 — `{{変数名}}` プレースホルダーを含むことが可能)
  - `description` (String, TEXT — 改行を含む複数行テキストおよび `{{変数名}}` プレースホルダーを保持)
  - `estimatedHours` (BigDecimal, nullable)

## 2. 拡張・新規 DTO モデル

### `BulkIssueCreateRequest` (Backend / Frontend 共通拡張)

| フィールド | 型 | 必須 | 説明 |
|---|---|---|---|
| `projectId` | `Long` | 必須 | 対象プロジェクト ID |
| `versionId` | `Long` | 任意 | 共通の対象バージョン ID |
| `assigneeId` | `Long` | 任意 | 共通の担当者ユーザー ID（明細個別指定が優先） |
| `assigneeGroupId` | `Long` | 任意 | 共通の担当グループ ID |
| `parentId` | `Long` | 任意 | 共通の親チケット ID（`createParentChildSet=true` の場合は1件目の親になる） |
| `createParentChildSet` | `Boolean` | 任意 | `true` の場合、チェック ON の1件目を親、2件目以降をその子として作成（既定 `false`） |
| `variables` | `Map<String, String>` | 任意 | プレースホルダー変数名 → 置換値マップ（未指定キーまたは `null` は `""` に置換） |
| `items` | `List<BulkIssueItemOverride>` | 任意 | 明細単位の選択・上書き指定リスト（`null` または空時は全明細を既定値で起票） |

### `BulkIssueItemOverride` (新規 DTO)

| フィールド | 型 | 必須 | 説明 |
|---|---|---|---|
| `templateItemId` | `Long` | 必須 | 対象 `IssueTemplateItem.id` |
| `included` | `Boolean` | 任意 | `true`（または `null`）で起票対象、`false` でスキップ |
| `subject` | `String` | 任意 | 上書き後の題名（空白のみの場合はバリデーションエラーまたはテンプレート既定値使用） |
| `assigneeId` | `Long` | 任意 | 個別担当者 ID（`null` の場合は共通 `BulkIssueCreateRequest.assigneeId` を使用） |
| `estimatedHours` | `BigDecimal` | 任意 | 個別予定工数（`null` かつ未上書き時はテンプレート値、ただし明示的クリアを考慮し `estimatedHoursSpecified` または送信値そのまま適用） |

> **Note (`estimatedHours` 上書き方針)**: フォーム送信時に各有効行の `estimatedHours` 入力値をそのまま `BulkIssueItemOverride.estimatedHours` に設定し（テンプレート値から変更されていなければテンプレート値、空欄にされたら `null`）、`items` 指定時は `override.estimatedHours()` をそのまま採用する。`subject` も同様にプレビュー入力欄の値（空欄不可）を採用し、バックエンドで残存 `{{変数名}}` の置換（未入力変数は `""`）を行う。
