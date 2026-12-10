-- =============================================================================
-- 既存 DB 向けマイグレーション: issues テーブルの担当者（ユーザー／グループ）完全排他制約追加
-- 1. 既存データで個人ユーザーと担当グループの両方が設定されている場合は個人ユーザーを優先してグループを解除
-- 2. 排他 CHECK 制約 chk_issues_assignee_exclusive を未存在時のみ追加（冪等実行可能）
-- =============================================================================

UPDATE issues
   SET assignee_group_id = NULL,
       updated_at = CURRENT_TIMESTAMP
 WHERE assignee_id IS NOT NULL
   AND assignee_group_id IS NOT NULL;

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
      FROM pg_constraint
     WHERE conname = 'chk_issues_assignee_exclusive'
  ) THEN
    ALTER TABLE issues
      ADD CONSTRAINT chk_issues_assignee_exclusive
      CHECK (NOT (assignee_id IS NOT NULL AND assignee_group_id IS NOT NULL));
  END IF;
END $$;
