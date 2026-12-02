-- =============================================================================
-- 既存 DB 向けマイグレーション: issues テーブルへ担当グループ (assignee_group_id) を追加
-- =============================================================================

ALTER TABLE issues
  ADD COLUMN IF NOT EXISTS assignee_group_id BIGINT REFERENCES user_groups (id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_issues_assignee_group_id ON issues (assignee_group_id);
