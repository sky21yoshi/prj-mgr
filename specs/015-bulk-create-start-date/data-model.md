# Data Model: テンプレート一括チケット起票画面への開始日追加

**Feature**: `015-bulk-create-start-date`  
**Date**: 2026-12-15

## 1. データベーススキーマ

変更なし。既存の `issues.start_date`（`DATE`, nullable）をそのまま使用する。

## 2. Backend DTO 変更

### `BulkIssueCreateRequest` (`backend/.../dto/BulkIssueCreateRequest.java`)

| フィールド | 型 | 必須 | 説明 |
| :--- | :--- | :--- | :--- |
| `projectId` | `Long` | 必須 | 対象プロジェクト ID |
| `versionId` | `Long` | 任意 | 対象バージョン ID |
| `assigneeId` | `Long` | 任意 | 共通担当者ユーザー ID |
| `assigneeGroupId` | `Long` | 任意 | 共通担当グループ ID |
| `parentId` | `Long` | 任意 | 共通親チケット ID |
| `createParentChildSet` | `Boolean` | 任意 | 親子セット同時起票フラグ |
| `variables` | `Map<String, String>` | 任意 | プレースホルダー変数マップ |
| `items` | `List<BulkIssueItemOverride>` | 任意 | 明細単位の選択・上書きリスト |
| `startDate` *(追加)* | `LocalDate` | 任意 | 共通開始日（ISO-8601 `YYYY-MM-DD`、未指定時は `null`） |

- 後方互換コンストラクタ:
  - 5 引数コンストラクタ（既存）→ `startDate = null` へ委譲
  - 8 引数コンストラクタ（既存テスト・呼び出し元互換）→ `startDate = null` へ委譲

## 3. Frontend DTO 変更

### `ApiDtos.BulkIssueCreateRequest` (`frontend/.../dto/ApiDtos.java`)

Backend の `BulkIssueCreateRequest` と同一の 9 フィールド構成へ `LocalDate startDate` を末尾追加し、既存の 5 引数・8 引数コンストラクタ（`startDate = null` 委譲）を保持する。

## 4. バリデーションルール

- `startDate` は任意（`null` 許容）。
- 指定された場合は ISO-8601 日付形式（`YYYY-MM-DD`）であること。
- 不正な形式の場合は 1 件もチケットを作成せず（全件ロールバック）、エラーメッセージを返却・表示する。
- 親子セット同時起票（`createParentChildSet = true`）時も、1 件目の親チケットおよび 2 件目以降の子チケットのすべてに同一の `startDate` を設定する。
