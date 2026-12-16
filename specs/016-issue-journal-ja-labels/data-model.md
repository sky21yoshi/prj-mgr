ｓｓ# Data Model: チケット更新履歴の項目名・値の日本語ラベル表示

**Feature**: `016-issue-journal-ja-labels`  
**Date**: 2026-12-16

## 1. データベーススキーマ

変更なし。既存の `issue_journals` テーブル（`details` JSONB カラム）の構造および保存形式（`{ "field": "...", "oldValue": ..., "newValue": ... }`）をそのまま維持する。

## 2. Backend DTO 変更

### `IssueJournalResponse` (`backend/.../dto/IssueJournalResponse.java`)

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | 必須 | 履歴 ID |
| `issueId` | `Long` | 必須 | チケット ID |
| `userId` | `Long` | 必須 | 更新者ユーザー ID |
| `userName` | `String` | 必須 | 更新者表示名 |
| `notes` | `String` | 任意 | コメント本文 |
| `details` | `List<Map<String, Object>>` | 任意 | 生の変更差分リスト（後方互換維持） |
| `createdAt` | `OffsetDateTime` | 必須 | 作成日時 |
| `displayDetails` *(追加)* | `List<String>` | 必須（空時 `[]`） | 日本語ラベル・名称解決済みの表示用差分行リスト |

- 後方互換コンストラクタ・ファクトリ:
  - 既存 7 引数コンストラクタ → `displayDetails = List.of()` へ委譲
  - 既存 `from(IssueJournal)` → `displayDetails = List.of()` へ委譲
  - 新規 `from(IssueJournal, List<String>)` → 整形済み `displayDetails` を設定

## 3. Frontend DTO 変更

### `ApiDtos.IssueJournalDto` (`frontend/.../dto/ApiDtos.java`)

Backend の `IssueJournalResponse` と同一の 8 フィールド構成へ `List<String> displayDetails` を末尾追加し、既存 7 引数コンストラクタ（`displayDetails = List.of()` 委譲）を保持する。

## 4. フィールド別フォーマット仕様（Canonical Display Rules）

| `field` キー | 日本語項目名 | 値の解決・整形ルール |
| :--- | :--- | :--- |
| `subject` | 題名 | 文字列（空は `未設定`） |
| `description` | 説明 | 値にかかわらず `説明を更新しました` の 1 文表示 |
| `trackerId` | トラッカー | トラッカー名（未解決時 `ID: {raw}`、空は `未設定`） |
| `statusId` | ステータス | ステータス名（未解決時 `ID: {raw}`、空は `未設定`） |
| `priorityId` | 優先度 | 優先度名（未解決時 `ID: {raw}`、空は `未設定`） |
| `assigneeId` / `assigneeGroupId` | 担当者（1 行統合） | ユーザー表示名 または `{グループ名}（グループ）`（未解決時 `ID: {raw}` / `ID: {raw}（グループ）`、両方空は `未設定`） |
| `versionId` | 対象バージョン | バージョン名（未解決時 `ID: {raw}`、空は `未設定`） |
| `parentId` | 親チケット | 存在かつ閲覧権限あり時は `#{id} {subject}`、削除済みまたは閲覧権限なし時は `#{id}`、空は `未設定` |
| `startDate` | 開始日 | `YYYY-MM-DD`（空は `未設定`） |
| `dueDate` | 期日 | `YYYY-MM-DD`（空は `未設定`） |
| `estimatedHours` | 予定工数 | 小数 2 桁 `HALF_UP` + `時間`（例：`4.00時間`、空は `未設定`） |
| `doneRatio` | 進捗率 | 整数 + `%`（例：`50%`、空は `未設定`） |
| 未知キー | `{field}` そのまま | 文字列化（空は `未設定`） |
