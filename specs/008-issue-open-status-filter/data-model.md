# Data Model: チケット一覧フィルタへの「未クローズ」オプション追加とデフォルト設定

**Feature**: `008-issue-open-status-filter`  
**Date**: 2026-12-07

## 1. データベーススキーマへの影響

- **変更なし**: PostgreSQL テーブル定義（`DDL/01_create_tables.sql`）および初期データ（`DML/`）への変更は不要。
- 既存の `issue_statuses.is_closed`（エンティティ: `IssueStatus.closed`、`boolean`、`NOT NULL`）をそのまま利用する。

## 2. 検索パラメータモデル

### 2.1 Backend API クエリパラメータ（`GET /api/issues`）

| パラメータ名 | 型 | 必須 | 制約・挙動 |
| --- | --- | :---: | --- |
| `statusId` | `Long` | 任意 | 指定時は `issue.status.id = statusId` で絞り込む（既存） |
| `openOnly` | `Boolean` | 任意 | `true` のとき `issue.status.closed = false` で絞り込む。`null` または `false` のときはクローズ状態による絞り込みを行わない（FR-005, FR-010） |

### 2.2 Frontend 画面クエリパラメータ・モデル属性（`GET /issues`）

| 項目名 | 型 | 許容値 | 変換後の Backend 呼び出し・表示挙動 |
| --- | --- | --- | --- |
| `statusId`（リクエスト／モデル属性） | `String` | `null` / 空白 | デフォルトとして `"open"` を設定 → `openOnly=true`, `statusId=null`（FR-002） |
| `statusId`（リクエスト／モデル属性） | `String` | `"open"` | `openOnly=true`, `statusId=null`（FR-001） |
| `statusId`（リクエスト／モデル属性） | `String` | `"all"` | `openOnly=null`, `statusId=null`（全件対象、FR-003, FR-004） |
| `statusId`（リクエスト／モデル属性） | `String` | 正の整数文字列（`> 0`） | `openOnly=null`, `statusId=<Long>`（個別ステータス、FR-003, FR-004） |
| `statusId`（リクエスト／モデル属性） | `String` | その他（0 以下・非数値等の不正値） | `invalidStatusFilter=true` → 空ページ（`0` 件）を安全に返却（FR-009） |

※ `BackendApiClient.searchIssues` には既存の 8 引数・10 引数オーバーロードを後方互換で残しつつ、`Boolean openOnly` を受け取るオーバーロードを追加する。
