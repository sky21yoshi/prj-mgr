# Research: チケットテンプレート登録およびテンプレート一括チケット登録

**Feature**: `004-issue-template-bulk-create`
**Date**: 2026-12-03

## 1. テンプレートと明細のテーブル・エンティティ設計

- **Decision**:
  - `issue_templates`（親テーブル：`id`, `project_id` nullable, `name`, `description`, `is_active`, `created_by`, `created_at`, `updated_at`）と `issue_template_items`（子テーブル：`id`, `template_id`, `display_order`, `tracker_id`, `status_id`, `priority_id`, `subject`, `description`, `estimated_hours`）の 1対多構造を採用する。
  - `DDL/01_create_tables.sql` への定義追加と、既存環境向けの冪等マイグレーション SQL `DDL/03_create_issue_templates.sql`（`CREATE TABLE IF NOT EXISTS` / `CREATE INDEX IF NOT EXISTS`）の双方を作成する。
- **Rationale**:
  - 1 テンプレート内に複数の定型チケット明細（表示順付き）を持たせる要件（`FR-003`）と、グローバル（`project_id IS NULL`）およびプロジェクト専用（`project_id IS NOT NULL`）の双方を扱う要件（`FR-002`）を正規化されたリレーショナル構造で表現できる。
  - `ON DELETE CASCADE`（`template_id` → `issue_templates(id)`）によりテンプレート削除時の整合性を DB レベルで保証でき、プロジェクト削除時は `ON DELETE CASCADE`（`project_id` → `projects(id)`）で孤立レコードを防ぐ。
- **Alternatives considered**:
  - 明細配列を JSONB カラムに格納する案 → トラッカー・ステータス・優先度への外部キー制約（参照整合性）や JPA/H2 テスト互換性が損なわれるため不採用。

## 2. 一括登録の原子性と既存ロジック再利用（`FR-004`, `FR-005`）

- **Decision**:
  - バックエンドの `IssueTemplateService#bulkCreateIssues` メソッドを単一の `@Transactional` 境界として実装し、認可チェック・テンプレート適用可否（有効状態・プロジェクト整合性）・共通条件（バージョン／親チケット／担当者／担当グループ）の事前検証を行った上で、既存の `IssueService#createIssue`（または同等の作成処理）を全明細に対して順次呼び出す。
- **Rationale**:
  - 単一トランザクション内で実行することで、途中の明細でバリデーションエラーや制約違反が発生した場合に Spring のトランザクションロールバックにより 1 件も残らずロールバックされる（`FR-005` / `SC-003`）。
  - `IssueService` の既存フィールド適用・権限・親チケット/バージョン検証を再利用できるため、重複ロジックを避けられる（憲法 原則 V）。
- **Alternatives considered**:
  - フロントエンドから `POST /api/issues` を明細数分ループ呼び出しする案 → 途中失敗時に前半のチケットが永続化されてしまい原子性（`FR-005`）を満たせないため不採用。

## 3. 権限モデルとアクセス境界（`FR-002`, `FR-006`）

- **Decision**:
  - グローバルテンプレート（`projectId == null`）の作成・編集・削除は `AuthorizationService#requireSystemAdmin` でシステム管理者のみ許可する。
  - プロジェクト専用テンプレート（`projectId != null`）の作成・編集・削除は `AuthorizationService#requireProjectPermission(projectId, userId, "PROJECT_MANAGE")`（システム管理者は自動バイパス）で許可する。編集でスコープ（プロジェクト）を変更する場合は変更前・変更後の双方で権限を検証する。
  - 一覧取得（`GET /api/issue-templates`）は、`projectId` 指定時は閲覧権限確認後に「グローバル＋当該プロジェクト専用」を返却し、`projectId` 未指定時はシステム管理者は全件・一般ユーザーは「グローバル＋所属/公開プロジェクト分」を返却する。一括登録時は対象プロジェクトの `ISSUE_CREATE` 権限、テンプレートの `active == true`、および「グローバルまたは対象プロジェクト一致」を必須検証する。
- **Rationale**:
  - 既存の `AuthorizationService` のメソッド群をそのまま活用でき、他プロジェクト専用テンプレートの不正流用や権限外操作を完全に防止できる。
- **Alternatives considered**:
  - 一般メンバーでもグローバルテンプレートを作成可能にする案 → 全プロジェクトへ影響するため管理統制上リスクが高く、不採用。

## 4. 一括登録画面の UI・共通条件連携

- **Decision**:
  - テンプレート管理画面（`/issue-templates`, `/issue-templates/new`, `/issue-templates/{id}/edit`）と一括登録画面（`/issues/bulk-new`）を Thymeleaf 画面として新設し、共通ヘッダーに「テンプレート」メニュー、チケット一覧画面に「テンプレート一括起票」導線を追加する。
  - 一括登録画面では対象プロジェクト・テンプレート（有効なもののみ）を選択でき、対象バージョン（選択中プロジェクトに応じてクライアントまたはサーバ側で更新）、担当者ユーザー、担当グループ、親チケット番号（既存の `/issues/{id}/summary` を利用した題名プレビュー付き）を任意指定できるようにする。
  - 二重送信防止のため PRG パターンで結果画面/アラートへリダイレクトし、作成件数と作成チケットへのリンク一覧（`/issues/{id}`）を表示する。
- **Rationale**:
  - 既存の親チケットプレビュー API（`/issues/{id}/summary`）やチケットフォームの UI パターンを再利用でき、一貫した操作感を提供できる。
- **Alternatives considered**:
  - チケット起票画面（`/issues/new`）に一括起票を同居させる案 → 単発入力フォームと複数明細一括生成の概念が混在し画面が煩雑になるため、専用画面 `/issues/bulk-new` に分離。
