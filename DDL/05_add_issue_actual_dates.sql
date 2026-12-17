-- =============================================================================
-- 既存 DB マイグレーション: チケットへ実績の開始日・完了日カラムを追加（冪等）
-- 対象: issues テーブル (actual_start_date, actual_end_date)
-- =============================================================================

ALTER TABLE issues
  ADD COLUMN IF NOT EXISTS actual_start_date DATE;

ALTER TABLE issues
  ADD COLUMN IF NOT EXISTS actual_end_date DATE;

COMMENT ON COLUMN issues.start_date IS '開始予定日';
COMMENT ON COLUMN issues.actual_start_date IS '開始日（実績）';
COMMENT ON COLUMN issues.actual_end_date IS '完了日（実績）';
