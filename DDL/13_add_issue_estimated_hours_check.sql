-- -----------------------------------------------------------------------------
-- 13. issues.estimated_hours への非負 CHECK 制約追加（冪等・BUG-M2）
-- -----------------------------------------------------------------------------

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1
    FROM pg_constraint
    WHERE conname = 'chk_issues_estimated_hours_non_negative'
      AND conrelid = 'issues'::regclass
  ) THEN
    ALTER TABLE issues
      ADD CONSTRAINT chk_issues_estimated_hours_non_negative
      CHECK (estimated_hours >= 0) NOT VALID;
  END IF;
END $$;
