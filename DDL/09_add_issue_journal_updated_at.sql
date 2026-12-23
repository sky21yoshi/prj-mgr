-- =============================================================================
-- 既存データベースへのマイグレーション: issue_journals テーブルへの updated_at カラム追加
-- 実行前提: DDL/01_create_tables.sql が適用済みであること
-- 再実行しても安全（冪等）です。
-- =============================================================================

ALTER TABLE issue_journals
  ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ;

COMMENT ON COLUMN issue_journals.updated_at IS 'コメント最終編集日時（未編集時は NULL）';
