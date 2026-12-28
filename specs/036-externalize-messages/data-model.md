# Data Model: プログラム内メッセージの外部ファイル化・多言語対応

**Feature**: `036-externalize-messages`  
**Date**: 2026-12-28

## 1. DB スキーマへの影響

データベーススキーマ（DDL）の変更は不要。既存の `users.language`（`VARCHAR(16) NOT NULL DEFAULT 'ja'`）および `time_entries.activity_name` 等の保存値はそのまま維持する。

## 2. メッセージカタログ構造

### 配置ファイル

| モジュール | 既定ファイル（日本語 `ja`） | 英語ファイル（`en`） | エンコーディング |
| :--- | :--- | :--- | :--- |
| Backend | `backend/src/main/resources/messages.properties` | `backend/src/main/resources/messages_en.properties` | UTF-8（BOM なし） |
| Frontend | `frontend/src/main/resources/messages.properties` | `frontend/src/main/resources/messages_en.properties` | UTF-8（BOM なし） |

### キー命名規則（FR-007）

形式: `<domain>.<category>.<detail>`（小文字・ドット区切り・camelCase 識別子）

| 構成要素 | 例 | 説明 |
| :--- | :--- | :--- |
| `domain` | `common`, `nav`, `auth`, `dashboard`, `project`, `version`, `issue`, `journal`, `relation`, `watcher`, `attachment`, `template`, `bulk`, `csv`, `timeEntry`, `timeReport`, `gantt`, `calendar`, `kanban`, `roadmap`, `activity`, `wiki`, `news`, `search`, `repository`, `holiday`, `group`, `user`, `profile`, `validation` | 機能領域 |
| `category` | `title`, `label`, `btn`, `placeholder`, `col`, `badge`, `msg`, `confirm`, `error`, `empty`, `hint`, `header`, `status`, `field` | 用途区分 |
| `detail` | `save`, `delete`, `notFound`, `conflict`, `created`, `updated` | 具体的な意味 |

### 制約・整合性ルール

- **キー一致制約**: 各モジュールにおいて `messages.properties` と `messages_en.properties` のキー集合は 100% 一致しなければならない。
- **非空制約**: すべてのエントリ値は空文字・空白のみであってはならない。
- **プレースホルダー整合制約**: `java.text.MessageFormat` 形式（`{0}`, `{1}`, ...）を使用し、同一キーの日英エントリは同一のプレースホルダー番号集合を持たなければならない。
- **エスケープ制約**: `MessageFormat` のシングルクォート（`'`）を含む英語文言（例: `Don''t`）は二重シングルクォートで正しくエスケープする。
- **フォールバック制約**: 未定義キー参照時は `use-code-as-default-message=true` によりキー文字列自体を返却し例外を送出しない。未対応ロケール時は既定（`ja`）へフォールバックする。

## 3. DB 保存区分値の表示ラベルマッピング（FR-009）

| DB 保存値（不変） | メッセージキー | 日本語表示（`ja`） | 英語表示（`en`） |
| :--- | :--- | :--- | :--- |
| `開発` | `timeEntry.activity.dev` | `開発` | `Development` |
| `設計` | `timeEntry.activity.design` | `設計` | `Design` |
| `調査` | `timeEntry.activity.research` | `調査` | `Research` |
| `レビュー` | `timeEntry.activity.review` | `レビュー` | `Review` |
| `テスト` | `timeEntry.activity.test` | `テスト` | `Testing` |
| その他任意値 | （フォールバック） | DB 保存値をそのまま表示 | DB 保存値をそのまま表示 |
