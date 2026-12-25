# Data Model: チケット一覧の親子チケット階層表示改善

**Feature**: `012-issue-list-hierarchy` | **Date**: 2026-12-11

## 1. データベーススキーマへの影響

- **変更なし（DDL 追加・変更なし）**
- 既存の `issues` テーブルの `parent_id BIGINT REFERENCES issues(id) ON DELETE SET NULL` カラムをそのまま使用する。

## 2. 論理エンティティおよび DTO 変更

### 2.1 Backend: `IssueResponse`（変更）

既存 `org.parfait.prjmgr.backend.dto.IssueResponse` の末尾に、一覧表示用の階層深さフィールドを追加する。

| フィールド名 | 型 | 説明 | デフォルト / 制約 |
| :--- | :--- | :--- | :--- |
| *(既存 27 フィールド)* | *(変更なし)* | `id`, `projectId`, ..., `parentId`, ..., `updatedAt` | 変更なし |
| `depth` | `int` | 一覧内での表示階層深さ（`0`: トップレベル、`1`: 子、`2`: 孫…） | `>= 0`。フラット検索・単一取得・作成・更新時は `0` |

- ファクトリメソッド:
  - `IssueResponse.from(Issue issue)` → `from(issue, 0)` へ委譲（既存呼び出しと完全互換）
  - `IssueResponse.from(Issue issue, int depth)` → 指定された `depth`（0 以上）を設定して生成

### 2.2 Frontend: `ApiDtos.IssueDto`（変更）

既存 `org.parfait.prjmgr.frontend.dto.ApiDtos.IssueDto` の末尾に `int depth` を追加する。

| フィールド名 | 型 | 説明 | 備考 |
| :--- | :--- | :--- | :--- |
| *(既存 27 フィールド)* | *(変更なし)* | `id` 〜 `updatedAt` | 変更なし |
| `depth` | `int` | バックエンドから返却される表示階層深さ | JSON 未指定時は `0`。既存 27 引数コンストラクタを維持し `depth = 0` を委譲 |

- 表示補助メソッド（`IssueDto` 内）:
  - `public int visualDepth()` — 視覚インデント上限（`5`）を適用した `Math.min(Math.max(depth, 0), 5)` を返却する（テンプレート側の計算を簡潔かつテスト可能にする）。

## 3. 階層構築ルール（状態・不変条件）

1. **対象集合 $S$**: 認証ユーザーの閲覧権限および全クエリ条件に一致したチケット集合（`updatedAt DESC, id DESC` 順）。
2. **有効な親子辺**: チケット $c \in S$ に対し、`c.parentId != null` かつ `c.parentId != c.id` かつ `c.parentId \in S` のときのみ、$c$ を親 $p$ の子として接続する。
3. **トップレベル（`depth = 0`）条件**:
   - `parentId == null`
   - 親チケットが $S$ に含まれない（フィルタ条件外・削除済み・閲覧権限外プロジェクト）
   - 自己参照（`parentId == id`）
   - 循環参照のみから成る孤立成分のうち、元のソート順で最初に現れるチケット
4. **順序不変条件**:
   - ルート同士は `updatedAt DESC, id DESC`
   - 同一親を持つ兄弟同士も `updatedAt DESC, id DESC`
   - 親の直後にその全子孫が深さ優先（DFS）で連続配置される
   - $S$ の全要素が結果リストに重複なくちょうど 1 回ずつ含まれる
