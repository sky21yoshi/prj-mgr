# Data Model: 活動（アクティビティ）タイムラインの追加

**Feature**: `025-activity-timeline`  
**Date**: 2026-12-23

> **DB スキーマ変更**: なし。既存の `issues`、`issue_journals`、`time_entries`、`repository_commits`、`projects` テーブルの読み取りのみを行う。

---

## 1. イベント種別（`ActivityType`）

| 値 | 日本語表示ラベル | データソース | 発生日時カラム | 遷移先（Frontend） |
| :--- | :--- | :--- | :--- | :--- |
| `ISSUE_CREATED` | チケット起票 | `issues` | `created_at` | `/issues/{targetId}` |
| `ISSUE_UPDATED` | 更新・コメント | `issue_journals` | `created_at` | `/issues/{targetId}` |
| `TIME_ENTRY` | 工数記録 | `time_entries` | `created_at` | `targetId != null` 時は `/issues/{targetId}`、`null` 時は `/time-entries?projectId={projectId}` |
| `COMMIT` | コミット | `repository_commits` | `committed_at` | `/projects/{projectId}/repository`（明確化 Q2: A） |

---

## 2. DTO 定義

### 2.1 `ActivityItem`（活動イベント行 DTO）

| フィールド | 型 | 説明・算出ルール |
| :--- | :--- | :--- |
| `eventType` | `String` | `ISSUE_CREATED` / `ISSUE_UPDATED` / `TIME_ENTRY` / `COMMIT` |
| `eventTypeLabel` | `String` | 日本語ラベル（`チケット起票` / `更新・コメント` / `工数記録` / `コミット`） |
| `sourceId` | `Long` | 元レコード ID（安定ソート用） |
| `occurredAt` | `OffsetDateTime` | 発生日時 |
| `occurredDate` | `LocalDate` | JST 変換後の発生日（日付グルーピング用） |
| `projectId` | `Long` | 対象プロジェクト ID |
| `projectName` | `String` | 対象プロジェクト名 |
| `targetId` | `Long` (nullable) | チケット ID（`ISSUE_CREATED` / `ISSUE_UPDATED` / チケット紐付き `TIME_ENTRY` の場合。`COMMIT` やチケット未紐付け `TIME_ENTRY` は `null`） |
| `title` | `String` | 概要タイトル（例：`#12 題名`、`作業時間 2.50h (開発)`、`a1b2c3d コミット1行目`） |
| `summary` | `String` (nullable) | 詳細抜粋（コメント・変更内容・工数コメント・コミットメッセージ等、最大 120 文字で省略） |
| `actorName` | `String` | 実行者表示名（チケット起票者・履歴作成者・工数記録者・コミット作成者） |

### 2.2 `ActivityResponse`（活動タイムライン集約レスポンス DTO）

| フィールド | 型 | 説明・算出ルール |
| :--- | :--- | :--- |
| `today` | `LocalDate` | 基準日（JST `Asia/Tokyo`） |
| `fromDate` | `LocalDate` | 集計開始日（既定 `today - 29日`） |
| `toDate` | `LocalDate` | 集計終了日（既定 `today`） |
| `projectId` | `Long` (nullable) | 絞り込みプロジェクト ID（全体表示時は `null`） |
| `selectedTypes` | `List<String>` | 適用されたイベント種別一覧（未指定・空時は全 4 種別） |
| `limit` | `int` | 取得上限（既定 `100`、許容範囲 `1`〜`200`） |
| `truncated` | `boolean` | 条件に一致するイベントが `limit` を超えたか |
| `items` | `List<ActivityItem>` | 発生日時降順（安定ソート済み）の活動イベント一覧 |

---

## 3. 業務ルール

1. **種別未指定・全解除フォールバック**: `types` パラメータが空または未指定時は全 4 種別（`ISSUE_CREATED`, `ISSUE_UPDATED`, `TIME_ENTRY`, `COMMIT`）を対象とする（明確化 Q1: A）。
2. **期間逆転補正**: `from > to` が指定された場合は安全に `from` と `to` を入れ替えて集計する。
3. **上限クリップ**: `limit` は `1`〜`200`（既定 `100`）に正規化する。
4. **要約省略**: `summary` は改行を空白に正規化し、120 文字を超える場合は先頭 120 文字＋`"..."` に切り詰める。
5. **非公開プロジェクト除外**: 閲覧権限のない非公開プロジェクトのイベントは一切含めず、直接指定時は `403 Forbidden` を返却する。
