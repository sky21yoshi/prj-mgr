# Data Model: マイルストーンのステータス変更機能

**Feature**: `035-milestone-status-change`  
**Date**: 2026-12-28

## 1. エンティティ概要

本機能では新規テーブル・新規カラムの追加は不要であり、既存の `versions`・`issues`・`projects` エンティティおよびその DTO を拡張・利用する。

### Version（マイルストーン）

| 属性 | 型 | 制約 / 値域 | 備考 |
| :--- | :--- | :--- | :--- |
| `id` | `Long` | PK | バージョン ID |
| `project` | `Project` | NOT NULL, FK | 所属プロジェクト |
| `name` | `String` | NOT NULL, max 128, プロジェクト内一意 | マイルストーン名（ステータス変更時は不変） |
| `description` | `String` | 任意 | 説明（ステータス変更時は不変） |
| `dueDate` | `LocalDate` | 任意 | 期日（ステータス変更時は不変） |
| `status` | `String` | NOT NULL, 許可値: `OPEN` / `LOCKED` / `CLOSED` | ステータス（既定: `OPEN`） |
| `createdAt` | `OffsetDateTime` | NOT NULL | 作成日時 |
| `updatedAt` | `OffsetDateTime` | NOT NULL | 更新日時（ステータス変更時に自動更新） |

## 2. ステータス定義と遷移ルール

| ステータスコード | 表示ラベル | 意味 | チケット新規割当・付け替え | ロードマップ既定表示 |
| :--- | :--- | :--- | :--- | :--- |
| `OPEN` | 進行中 | 稼働中のマイルストーン | **許可** | 表示 |
| `LOCKED` | ロック | 新規割当を凍結したマイルストーン | **禁止**（既存割当の維持・解除は許可） | 表示 |
| `CLOSED` | 完了 | 終了したマイルストーン | **禁止**（既存割当の維持・解除は許可） | 非表示（`includeClosed=true` で表示） |

### 状態遷移

- `OPEN` ↔ `LOCKED` ↔ `CLOSED`（3 状態間のすべての双方向遷移、および同一ステータスへの冪等な更新を許可）。
- 定義外の値（`null`、空文字、`"INVALID"` 等）は 400 Bad Request として拒否する。

## 3. DTO 拡張

### 新設 DTO（Backend / Frontend）

- **`VersionStatusUpdateRequest`**:
  - `status` (`String`, `@NotBlank`, 許可値: `OPEN` / `LOCKED` / `CLOSED`)

### 既存 DTO 拡張（後方互換コンストラクタ維持）

- **`ProjectResponse`（Backend） / `ApiDtos.ProjectDto`（Frontend）**:
  - `boolean canManage`: 認証中ユーザーが対象プロジェクトの `PROJECT_MANAGE` 権限（またはシステム管理者権限）を持つ場合 `true`（既存コンストラクタでは `false` デフォルト）。
- **`RoadmapResponse`（Backend） / `ApiDtos.RoadmapResponseDto`（Frontend）**:
  - `boolean canManageVersions`: 認証中ユーザーが対象プロジェクトの `PROJECT_MANAGE` 権限（またはシステム管理者権限）を持つ場合 `true`（既存コンストラクタでは `false` デフォルト）。

## 4. バリデーションルール一覧

1. **ステータス値検証（FR-007）**: `OPEN` / `LOCKED` / `CLOSED` 以外は 400 Bad Request（メッセージ例: `"バージョンのステータスは OPEN / LOCKED / CLOSED のいずれかを指定してください"`）。
2. **所属・存在検証**: 指定 `versionId` が存在しない、または `projectId` に属さない場合は 404 Not Found。
3. **権限検証（FR-006）**: 対象プロジェクトの `PROJECT_MANAGE` 権限がない場合は 403 Forbidden。
4. **チケット割当検証（FR-008）**:
   - 新規チケット作成・テンプレート一括起票・CSV 新規作成：`version != null && !"OPEN".equals(version.getStatus())` なら 400 Bad Request（メッセージ例: `"ロックまたは完了状態のマイルストーンにはチケットを割り当てできません"`）。
   - 既存チケット更新・一括編集・CSV 更新：新しい `versionId` が既存の `issue.getVersion().getId()` と異なる場合に限り、対象バージョンが `OPEN` でなければ 400 Bad Request。
