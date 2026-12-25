# Technical Research: マイページの充実（担当・ウォッチ・期限間近チケット）

**Feature**: `022-mypage-dashboard`  
**Date**: 2026-12-22  
**Spec**: [spec.md](spec.md)

## 1. バックエンド API 設計方針（専用集約エンドポイント `GET /api/mypage`）

- **Decision**: 新規の専用 REST API エンドポイント `GET /api/mypage`（`MyPageController` + `MyPageService`）を追加し、ログインユーザー向けのサマリー件数（担当・期限超過・期限間近・ウォッチ中）と 3 つのチケット一覧（担当・期限間近/超過・ウォッチ中、各最大 10 件）を 1 回のリクエストで一括返却する。
- **Rationale**:
  - 既存の `GET /api/issues` は「個人担当または所属グループ担当の OR 条件」や「ウォッチャー登録済みチケット絞り込み」「担当 ∪ ウォッチ中の重複排除集計」をサポートしておらず、フロントエンドから複数回リクエストしてクライアント側で結合・重複排除すると通信コスト増加・総件数不整合が起きる。
  - 専用エンドポイントに集約することで、フロントエンドから 1 往復で正確なサマリー件数と 3 セクション分のデータを取得でき、2 秒以内の初期表示目標（SC-004）を容易に満たせる。
  - `AuthorizationService` による閲覧権限フィルタを全セクションへ統一適用できるため、非公開プロジェクト除外後の情報漏洩（SC-003）を構造的に防止できる。
- **Alternatives considered**:
  - `GET /api/issues` に `watchedByMe` や `assignedOrGroupOfMe` 等の特殊クエリを追加してフロントエンドから 3〜4 回呼び出す案：HTTP 往復が増え、担当×ウォッチ重複排除後の正確な期限超過・期限間近総件数が算出困難なため不採用。

## 2. 期限判定と JST 基準日の一貫性

- **Decision**: `MyPageService` に `Clock` を注入可能とし（デフォルトは `ZoneId.of("Asia/Tokyo")`）、JST 当日 `today` を基準に以下をサーバー側で一貫判定して DTO に含める：
  - `OVERDUE`: `dueDate < today`
  - `DUE_TODAY`: `dueDate == today`
  - `DUE_SOON`: `today < dueDate <= today + 7日`
  - `NORMAL`: `dueDate > today + 7日`
  - `NONE`: `dueDate == null`
- **Rationale**:
  - 既存の `IssueActualDateService` や `GanttService` と完全に同一の JST `Clock` パターンを採用することで、システム全体で日付境界が 100% 一致し、単体テストでも任意日付を固定した決定論的テストが可能になる。
- **Alternatives considered**:
  - Thymeleaf テンプレート側で `#temporals.createToday()` を使って日付比較する案：コンテナのデフォルトタイムゾーン設定に依存し、サマリー件数とのズレが生じる恐れがあるため不採用。

## 3. データベース・スキーマ影響

- **Decision**: データベーススキーマおよび DDL/DML の変更は不要（新規テーブル・カラム追加なし）。
- **Rationale**: 既存の `issues`（`assignee_id`, `assignee_group_id`, `due_date`, `status_id`, `done_ratio`, `updated_at`）、`issue_watchers`（`issue_id`, `user_id`）、`user_group_members`（`group_id`, `user_id`）、`projects`（`is_public`）、`project_members` の既存テーブルとインデックスで全要件を満たせる。
