# Research: コメントの削除・編集機能の実装 (`030-comment-edit-delete`)

**Date**: 2026-12-23
**Feature**: [spec.md](spec.md)

## 1. データベース設計（`issue_journals.updated_at` 追加）

- **Decision**: `issue_journals` テーブルへ `updated_at TIMESTAMPTZ`（NULL 許可、未編集時は NULL）を追加し、`DDL/01_create_tables.sql` の更新および既存 DB 向け冪等マイグレーション `DDL/09_add_issue_journal_updated_at.sql`（`ALTER TABLE issue_journals ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;`）を作成する。
- **Rationale**:
  - 明確化セッション Q2 の確定仕様（更新日時の永続化＋「（編集済み: 日時）」表示）と、Constitution IV（既存 DB 向け冪等マイグレーション規律）を同時に満たす。
  - `updated_at IS NOT NULL` をそのまま編集済み判定として使えるため、別フラグ列が不要でデータ不整合が起きない。

## 2. 属性変更差分付き履歴のコメント削除方式

- **Decision**:
  - `details` が空（コメントのみの履歴）: `issueJournalRepository.delete(journal)` でレコードを物理削除する。
  - `details` が 1 件以上存在（属性変更差分＋コメント併用履歴）: `journal.setNotes(null); journal.setUpdatedAt(null);` として保存し、属性変更差分（監査証跡）をそのまま保持しつつコメント本文のみを消去する。
  - すでに `notes` が null または空白のみの履歴に対する編集・削除リクエストは `400 Bad Request` で拒否する。
- **Rationale**: 属性変更履歴とコメントが同一 `issue_journals` レコードに格納される既存データ構造において、監査証跡を破壊せず安全にコメント削除を実現できる。また、コメント本文が消去されたレコードは自動的に活動タイムラインでも属性変更のみとして整合し、コメントのみの削除済みレコードは一覧・活動双方から消える。

## 3. 権限判定の一元化（Backend `editable` フラグ付与）

- **Decision**:
  - `IssueJournalResponse` に `boolean editable` フィールドを追加し、履歴一覧取得時（`IssueService.findJournals`）に Backend 側で「コメント本文あり &&（システム管理者 || 対象プロジェクト `PROJECT_MANAGE` || 投稿者本人）」を判定して返却する。
  - 編集 API（`PUT`）・削除 API（`DELETE`）でも同一の認可メソッド `requireJournalEditOrDelete(issue, journal, userId)` で厳格に再検証する。
- **Rationale**: Frontend 側でプロジェクト管理者ロール判定を重複実装する必要がなくなり、画面ボタンの表示可否と API の実権限判定が 100% 一致する。

## 4. インライン編集 UI とマークダウンプレビュー再利用

- **Decision**: `detail.html` の各編集可能コメント内に `hidden` 属性付きのインラインフォーム（`data-markdown-editor` を内包）を配置し、既存の `static/js/markdown-preview.js` をそのまま適用する。「編集」「キャンセル」ボタンの開閉のみ軽量なインライン JS（約 15 行）で制御する。
- **Rationale**: `markdown-preview.js` はページ内の全 `[data-markdown-editor]` を自動初期化する設計のため、追加のプレビュー実装なしで新規投稿と完全に同一の編集／プレビュー UX・XSS サニタイズを提供できる。
