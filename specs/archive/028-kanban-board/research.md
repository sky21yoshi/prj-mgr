# Research: カンバンボードの追加 (`028-kanban-board`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md)

## 1. バックエンド API 設計（ボード取得・ステータス移動）

- **Decision**:
  - ボード描画用 API `GET /api/kanban` と、カード移動用ステータス更新 API `PATCH /api/kanban/issues/{issueId}/status` を `KanbanController` + `KanbanService` に新設する。
  - ステータス更新処理の実体は既存の `IssueService.updateIssue(...)` を再利用する。
- **Rationale**:
  - ボード表示にはステータス列一覧・各列のカード（`hasChildren`・`editable`・`movable`・`overdue` 含む）・上限 500 件の `truncated` 判定が必要であり、専用集約 API（`GanttController` / `CalendarController` と同一構成）が最も自然で高速。
  - ステータス更新に `IssueService.updateIssue(...)` を再利用することで、変更履歴（`issue_journals`）、開始日／完了日（実績）の JST 当日自動入力・再完了上書き、親・祖先チケット自動集計（`IssueRollupService`）、および子持ち親チケット保護ルールが既存個別編集と 100% 同一になる。
  - 同一ステータスへの移動（`currentStatusId.equals(newStatusId)`）は早期リターン（`changed = false`）とすることで、無駄な DB 更新や空の変更履歴を防ぐ。
- **Alternatives considered**:
  - Frontend から直接 `PUT /api/issues/{id}` 相当の既存全項目更新フォームを組み立てて送る方式 → クライアント側が全フィールド（説明文・予定工数・進捗率等）を保持・再送する必要があり、画面データ膨張や古い値での上書きリスクが高いため不採用。

## 2. 子チケット有無判定・編集権限判定の N+1 防止

- **Decision**:
  - 表示対象チケット ID 集合に対して、`IssueRepository` に `findParentIdsWithChildren(Collection<Long> parentIds)`（`SELECT DISTINCT i.parent.id FROM Issue i WHERE i.parent.id IN :parentIds`）を 1 メソッド追加し、1 クエリで一括判定する。
  - ユーザーの `ISSUE_EDIT` 権限保持プロジェクト一覧は `AuthorizationService`（システム管理者なら全件、一般ユーザーは `projectMemberRepository.findByUserId(userId)` のロール権限から抽出）で 1 回だけ算出し、各カードの `editable` / `movable` を O(1) で判定する。
- **Rationale**: 最大 500 件のカードに対して 1 件ずつ `existsByParentId` や `requireProjectPermission` を呼ぶ N+1 クエリを防ぎ、ボード表示の 3 秒以内目標（SC-001）を余裕を持って達成できる。

## 3. フロントエンド操作方式（HTML5 Drag & Drop + 代替セレクト）

- **Decision**:
  - 外部ライブラリを導入せず、標準の HTML5 Drag & Drop API と Vanilla JS でドラッグ＆ドロップ移動を実装する。
  - 加えて、移動可能カード（`movable == true`）にはキーボード・タッチ端末でも操作可能なコンパクトなステータス移動セレクトを併設し、共通の Ajax エンドポイント `POST /kanban/issues/{issueId}/status`（CSRF トークンヘッダ付き）へ送信する。
  - 親を持つ子チケット（`parentRefreshRequired == true`）の移動成功時は現在の URL（絞り込み条件・クローズ列トグル維持）を自動リロードし、通常チケットは DOM 移動＋件数バッジ更新で即時反映する。
- **Rationale**: 本リポジトリの「Spring Boot + Thymeleaf + 素の CSS/JS」方針を維持しながら、ドラッグ＆ドロップの直感性とアクセシビリティ・親自動集計の完全同期を両立できる。

## 4. データベーススキーマへの影響

- **Decision**: 新規テーブル・カラム追加および DDL/DML 変更は **不要**。
- **Rationale**: 既存の `issues`, `issue_statuses`, `priorities`, `projects`, `project_members`, `versions`, `issue_journals` のみで全要件を満たせる。
