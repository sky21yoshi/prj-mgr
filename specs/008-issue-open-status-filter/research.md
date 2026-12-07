# Research: チケット一覧フィルタへの「未クローズ」オプション追加とデフォルト設定

**Date**: 2026-12-07  
**Feature**: `008-issue-open-status-filter`

## 1. バックエンド検索 API のクエリパラメータ設計（後方互換維持）

- **Decision**: `GET /api/issues` に任意の boolean クエリパラメータ `openOnly`（デフォルト `null`）を追加し、`Boolean.TRUE.equals(openOnly)` の場合のみ JPA Specification に `cb.isFalse(root.get("status").get("closed"))` を追加する。
- **Rationale**:
  - 既存の担当グループ未設定フィルタ（`Boolean unassignedGroup`、`001-issue-group-filter` で導入済み）と完全に同じ API 設計パターンを踏襲でき、コードベース全体の一貫性が高い（憲法 V）。
  - `openOnly` が未指定（`null`）または `false` の場合はクローズ状態による絞り込みを行わないため、ダッシュボードの「最近のチケット」（`HomeController`）および外部 REST クライアントの後方互換性を 100% 維持できる（FR-010）。
  - ステータス名称（"完了" / "却下" 等）をハードコードせず、`issue_statuses.is_closed`（エンティティ属性 `IssueStatus.closed`）を動的に評価するため、将来クローズ扱いステータスが追加されても自動対応できる（FR-005）。
  - `statusId` と `openOnly=true` が同時に渡された場合もそれぞれ独立した AND 条件として評価するため、論理的に矛盾が生じない。
- **Alternatives considered**:
  - **`GET /api/issues` の `statusId` を文字列化して `"open"` を受け付ける案**: 既存 REST API の型（`Long`）への破壊的変更となり、Spring の型変換や既存クライアント仕様との整合性が低下するため不採用。
  - **バックエンド側で `openOnly` のデフォルトを `true` にする案**: FR-010（基盤検索 API の後方互換維持）に反するため不採用。

## 2. フロントエンド画面のステータスフィルタ値とデフォルト・不正値処理

- **Decision**: `frontend` の `GET /issues`（`IssueController.list`）で `@RequestParam(required = false) String statusId` を受け取り、既存の `assigneeGroupId` フィルタと同じ文字列パース方式を採用する。
  - `null` または空白のみ（初回アクセス・プロジェクト詳細/チケット詳細からの遷移・「リセット」ボタン）→ デフォルト `"open"`（`openOnly = true`, `statusIdFilter = null`）
  - `"open"` → `openOnly = true`, `statusIdFilter = null`
  - `"all"` → `openOnly = null`, `statusIdFilter = null`
  - 正の整数文字列（`> 0`）→ `openOnly = null`, `statusIdFilter = Long.valueOf(trimmed)`
  - その他（0 以下・非数値文字列などの不正値）→ `invalidStatusFilter = true` とし、バックエンドを呼び出さず空ページ（0 件）を返却（FR-009）
- **Rationale**:
  - 既存の `assigneeGroupId`（`""` / `"unassigned"` / グループ ID、不正値は空ページ）と完全に対称な実装となり、学習コスト・保守コストが最小限になる。
  - テンプレート（`issues/list.html`）のページングリンクは既に `statusId=${statusId}` を引き継いでいるため、`"open"` / `"all"` / 個別ステータス ID がページ遷移後もそのまま維持される（FR-007）。
  - 「リセット」リンク（`@{/issues}`）はパラメータなしで遷移するため、自動的にデフォルトの `"open"`（未クローズ）へ戻る（FR-002）。
- **Alternatives considered**:
  - **別の隠しパラメータやチェックボックス（例：`includeClosed`）を新設する案**: ステータスセレクトボックス内で「未クローズ」「すべて」「個別ステータス」を排他選択できる方が Redmine 等の定番 UI に合致し、「未クローズ」と「完了」を同時選択してしまう矛盾も防げるため、単一セレクト方式を採用。

## 3. データベース・既存エンティティへの影響

- **Decision**: PostgreSQL テーブル定義（`DDL/`）および `IssueStatus` エンティティの変更は行わない。
- **Rationale**: `issue_statuses.is_closed`（`IssueStatus.closed`）は既に存在し、`NOT NULL` 制約付きで定義されているため、追加マイグレーション不要でそのまま利用できる（憲法 IV）。
