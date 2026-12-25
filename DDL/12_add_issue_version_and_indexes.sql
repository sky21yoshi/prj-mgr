-- -----------------------------------------------------------------------------
-- 12. チケット楽観ロック列追加および性能向上用インデックス追加（冪等）
-- -----------------------------------------------------------------------------

ALTER TABLE issues
  ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 0;

-- project_members: ユーザーの所属プロジェクト解決
CREATE INDEX IF NOT EXISTS idx_project_members_user_id
  ON project_members (user_id);

-- time_entries: プロジェクト別期間集計・最新活動タイムライン
CREATE INDEX IF NOT EXISTS idx_time_entries_project_spent_on
  ON time_entries (project_id, spent_on);
CREATE INDEX IF NOT EXISTS idx_time_entries_created_at_desc
  ON time_entries (created_at DESC);

-- issues: プロジェクト別作成順・更新順・バージョン別・ガント/カレンダー日付範囲
CREATE INDEX IF NOT EXISTS idx_issues_project_created_at_desc
  ON issues (project_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_issues_updated_at_desc
  ON issues (updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_issues_version_id
  ON issues (version_id);
CREATE INDEX IF NOT EXISTS idx_issues_start_date
  ON issues (start_date);
CREATE INDEX IF NOT EXISTS idx_issues_due_date
  ON issues (due_date);

-- issue_journals: 活動タイムライン・横断検索の最新順取得
CREATE INDEX IF NOT EXISTS idx_issue_journals_created_at_desc
  ON issue_journals (created_at DESC);

-- issue_watchers: マイページのウォッチ中チケット解決
CREATE INDEX IF NOT EXISTS idx_issue_watchers_user_id
  ON issue_watchers (user_id);

-- user_group_members: ユーザーの所属グループ解決
CREATE INDEX IF NOT EXISTS idx_user_group_members_user_id
  ON user_group_members (user_id);
