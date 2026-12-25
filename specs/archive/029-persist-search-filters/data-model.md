# Data Model: 検索条件の保存と作業完了後の自動復元 (`029-persist-search-filters`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md)

## 1. 永続化エンティティ（DB 変更なし）

データベーススキーマ変更（DDL / マイグレーション）および Backend エンティティ変更は発生しない。

## 2. HTTP セッション内データ構造

### セッション属性: `PRJ_MGR_SAVED_SEARCH_FILTERS`

- **型**: `Map<String, Map<String, List<String>>>`（`ConcurrentHashMap` または同期化された `LinkedHashMap`、セッション単位で独立）
- **構造**:
  - 外側キー: `screenKey`（画面識別子）
  - 内側マップ: `paramName` → 正規化済み値リスト（単一値は 1 要素リスト、複数選択 `types` は複数要素リスト、空値・未指定は格納しない）

### 対象 9 画面と保存対象パラメータ一覧

| 画面名 | `screenKey` | URL | 保存対象パラメータ | リセット URL |
| :--- | :--- | :--- | :--- | :--- |
| チケット一覧 | `issues` | `/issues` | `projectId`, `statusId`, `trackerId`, `priorityId`, `assignee`, `keyword`, `page`, `size` | `/issues?reset=1` |
| ガントチャート | `gantt` | `/gantt` | `projectId`, `statusId`, `trackerId`, `priorityId`, `assignee`, `versionId`, `keyword`, `limit` | `/gantt?reset=1` |
| カレンダー | `calendar` | `/calendar` | `view`, `year`, `month`, `date`, `projectId`, `statusId`, `trackerId`, `priorityId`, `assignee`, `versionId`, `keyword` | `/calendar?reset=1` |
| カンバンボード | `kanban` | `/kanban` | `projectId`, `trackerId`, `priorityId`, `assignee`, `versionId`, `keyword`, `includeClosed` | `/kanban?reset=1` |
| 活動（アクティビティ） | `activities` | `/activities` | `projectId`, `types`, `from`, `to` | `/activities?reset=1` |
| 工数管理 | `time-entries` | `/time-entries` | `projectId`, `from`, `to`, `page` | `/time-entries?reset=1` |
| チケットテンプレート一覧 | `issue-templates` | `/issue-templates` | `projectId` | `/issue-templates?reset=1` |
| 祝日・休日管理 | `admin-holidays` | `/admin/holidays` | `year` | `/admin/holidays?reset=1` |
| ロードマップ | `roadmap:{projectId}` | `/projects/{projectId}/roadmap` | `includeClosed`, `trackerId` | `/projects/{projectId}/roadmap?reset=1` |

## 3. 状態遷移・バリデーションルール

1. **リセット判定**: クエリに `reset` パラメータが存在する（`request.getParameter("reset") != null`）場合、対象 `screenKey` のエントリを削除し、対象画面のベース URL へリダイレクト。
2. **明示指定判定**: リクエストに当該画面の保存対象パラメータ名のいずれかがクエリキーとして存在する（`request.getParameterMap().containsKey(name)`）場合は、リクエスト値を採用する（保存条件は復元しない）。
   - 例外: `/issues` の後方互換パラメータ `assigneeGroupId` や `unassignedGroup` 等が来た場合も明示指定とみなす。
3. **復元判定**: `reset` がなく、かつ保存対象パラメータ名がリクエストに 1 つも存在しない場合、`load(session, screenKey)` から保存済み条件を復元する。
4. **保存判定**:
   - バリデーションエラー（`invalidFilter == true`）時は保存しない。
   - API 取得成功時は正規化済み条件を `save(session, screenKey, params)` で保存する。
   - API 取得失敗（`BackendApiException`）時は、保存済み条件からの復元実行中（または 403/404 発生時）に `clear(session, screenKey)` で自動クリアする。
5. **セッション破棄**: `SessionAuthHelper.clear(session)` 実行時（ログアウト・401 切れ時）に `PRJ_MGR_SAVED_SEARCH_FILTERS` 属性を削除する。
