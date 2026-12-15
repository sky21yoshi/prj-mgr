# Data Model: 親チケットへの子チケットのステータス・工数・進捗率自動反映

**Feature**: `014-parent-issue-rollup` | **Date**: 2026-12-15

## 1. データベーススキーマへの影響

- **変更なし（DDL 追加・変更なし）**
- 既存の `issues` テーブル（`parent_id`, `status_id`, `estimated_hours`, `done_ratio`, `updated_at`）および `issue_journals` テーブルをそのまま利用する。

## 2. 論理エンティティおよび DTO 変更

### 2.1 Backend: `IssueResponse`（変更）

既存 `org.parfait.prjmgr.backend.dto.IssueResponse` の末尾に `boolean hasChildren` を追加する。

| フィールド名 | 型 | 説明 | デフォルト / 制約 |
| :--- | :--- | :--- | :--- |
| *(既存 28 フィールド)* | *(変更なし)* | `id` 〜 `updatedAt`, `depth` | 変更なし |
| `hasChildren` | `boolean` | 当該チケットに 1 件以上の子チケットが存在するか | 既定 `false`（詳細取得・更新時は実 DB 判定値を設定） |

- ファクトリメソッド:
  - `IssueResponse.from(Issue issue)` → `from(issue, 0, false)`（既存呼び出し完全互換）
  - `IssueResponse.from(Issue issue, int depth)` → `from(issue, depth, false)`
  - `IssueResponse.from(Issue issue, int depth, boolean hasChildren)` → `hasChildren` を明示設定

### 2.2 Frontend: `ApiDtos.IssueDto`（変更）

既存 `org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto` の末尾に `boolean hasChildren` を追加する。

| フィールド名 | 型 | 説明 | 備考 |
| :--- | :--- | :--- | :--- |
| *(既存 28 フィールド)* | *(変更なし)* | `id` 〜 `updatedAt`, `depth` | 変更なし |
| `hasChildren` | `boolean` | 子チケット有無（編集画面の読み取り専用制御に使用） | JSON 未指定時は `false`。既存 27 引数・28 引数互換コンストラクタを維持し `hasChildren = false` へ委譲 |

## 3. 自動集計の不変条件

1. **有効子集合**: `activeChildren = { c ∈ children(parent) | c.status.name != "却下" }`
2. **予定工数（`estimatedHours`）**:
   - `activeChildren` が空 → 変更なし（現状維持）
   - `activeChildren` の全要素が `estimatedHours == null` → `null`
   - それ以外 → $\sum_{c \in \text{activeChildren}} \text{coalesce}(c.\text{estimatedHours}, 0)$（小数 2 桁 `HALF_UP`）
3. **進捗率（`doneRatio`）**:
   - `activeChildren` が空 → 変更なし（現状維持）
   - 合計工数 $H > 0$ → $\text{round}_{\text{HALF\_UP}}\left(\frac{\sum_{c \in \text{activeChildren}} \text{coalesce}(c.\text{estimatedHours}, 0) \times c.\text{doneRatio}}{H}\right)$（0〜100 整数）
   - 合計工数 $H = 0$ → $\text{round}_{\text{HALF\_UP}}\left(\frac{\sum_{c \in \text{activeChildren}} c.\text{doneRatio}}{|\text{activeChildren}|}\right)$（0〜100 整数）
4. **ステータス（`status`）**:
   - `activeChildren` が空 → 変更なし（現状維持）
   - 全員 `"新規"` → `"新規"`
   - 全員 `"完了"` → `"完了"`
   - それ以外 → `"進行中"`
5. **履歴記録**: `statusId`, `estimatedHours`（`compareTo` 比較）, `doneRatio` のうち 1 項目以上変化した場合のみ `issue_journals` へ差分レコードを 1 件追加する。
