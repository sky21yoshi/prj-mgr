-- =============================================================================
-- 既存 DB マイグレーション: GitHub リポジトリ連携用テーブル追加（冪等）
-- 対象: project_repositories, repository_commits, issue_commits
-- =============================================================================

CREATE TABLE IF NOT EXISTS project_repositories (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  project_id BIGINT NOT NULL UNIQUE REFERENCES projects (id) ON DELETE CASCADE,
  owner VARCHAR(100) NOT NULL,
  repo_name VARCHAR(100) NOT NULL,
  target_branch VARCHAR(255) NOT NULL DEFAULT 'main',
  encrypted_access_token TEXT,
  encrypted_webhook_secret TEXT NOT NULL,
  webhook_token VARCHAR(64) NOT NULL UNIQUE,
  created_by BIGINT NOT NULL REFERENCES users (id),
  last_webhook_at TIMESTAMPTZ,
  last_webhook_status VARCHAR(64),
  last_webhook_message VARCHAR(500),
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE project_repositories IS 'プロジェクト連携 GitHub リポジトリ設定';

CREATE TABLE IF NOT EXISTS repository_commits (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  repository_id BIGINT NOT NULL REFERENCES project_repositories (id) ON DELETE CASCADE,
  commit_sha VARCHAR(64) NOT NULL,
  message TEXT NOT NULL,
  author_name VARCHAR(255) NOT NULL,
  author_email VARCHAR(255),
  committed_at TIMESTAMPTZ NOT NULL,
  html_url VARCHAR(500) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE (repository_id, commit_sha)
);

COMMENT ON TABLE repository_commits IS 'GitHub 連携コミット履歴';

CREATE INDEX IF NOT EXISTS idx_repository_commits_repo_committed
  ON repository_commits (repository_id, committed_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS issue_commits (
  issue_id BIGINT NOT NULL REFERENCES issues (id) ON DELETE CASCADE,
  commit_id BIGINT NOT NULL REFERENCES repository_commits (id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (issue_id, commit_id)
);

COMMENT ON TABLE issue_commits IS 'チケット・コミット紐付け';

CREATE INDEX IF NOT EXISTS idx_issue_commits_commit_id ON issue_commits (commit_id);
