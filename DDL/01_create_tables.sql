-- =============================================================================
-- prj-mgr 初期テーブル定義 (PostgreSQL 18)
-- 対象: プロジェクト管理・チケット管理・工数管理・ユーザー/ロール基盤
-- =============================================================================

-- -----------------------------------------------------------------------------
-- 1. ユーザー・グループ・ロール
-- -----------------------------------------------------------------------------

CREATE TABLE users (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  username VARCHAR(64) NOT NULL UNIQUE,
  email VARCHAR(255) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  display_name VARCHAR(128) NOT NULL,
  language VARCHAR(16) NOT NULL DEFAULT 'ja',
  is_admin BOOLEAN NOT NULL DEFAULT FALSE,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE users IS 'ユーザー情報';

CREATE TABLE user_groups (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name VARCHAR(128) NOT NULL UNIQUE,
  description TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE user_groups IS 'ユーザーグループ';

CREATE TABLE user_group_members (
  group_id BIGINT NOT NULL REFERENCES user_groups (id) ON DELETE CASCADE,
  user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (group_id, user_id)
);

COMMENT ON TABLE user_group_members IS 'グループ所属メンバー';

CREATE INDEX idx_user_group_members_user_id ON user_group_members (user_id);

CREATE TABLE roles (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name VARCHAR(64) NOT NULL UNIQUE,
  description TEXT,
  permissions JSONB NOT NULL DEFAULT '[]'::jsonb,
  display_order INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE roles IS 'ロール定義';

-- -----------------------------------------------------------------------------
-- 2. プロジェクト・メンバー・バージョン
-- -----------------------------------------------------------------------------

CREATE TABLE projects (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  parent_id BIGINT REFERENCES projects (id) ON DELETE SET NULL,
  identifier VARCHAR(64) NOT NULL UNIQUE,
  name VARCHAR(255) NOT NULL,
  description TEXT,
  status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
  is_public BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE projects IS 'プロジェクト';

CREATE INDEX idx_projects_parent_id ON projects (parent_id);

CREATE TABLE project_members (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  project_id BIGINT NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
  user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE (project_id, user_id)
);

COMMENT ON TABLE project_members IS 'プロジェクトメンバー';

CREATE INDEX idx_project_members_user_id ON project_members (user_id);

CREATE TABLE project_member_roles (
  project_member_id BIGINT NOT NULL REFERENCES project_members (id) ON DELETE CASCADE,
  role_id BIGINT NOT NULL REFERENCES roles (id) ON DELETE CASCADE,
  PRIMARY KEY (project_member_id, role_id)
);

COMMENT ON TABLE project_member_roles IS 'プロジェクトメンバーのロール割り当て';

CREATE TABLE versions (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  project_id BIGINT NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
  name VARCHAR(128) NOT NULL,
  description TEXT,
  due_date DATE,
  status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE (project_id, name)
);

COMMENT ON TABLE versions IS 'バージョン（マイルストーン）';

-- -----------------------------------------------------------------------------
-- 3. マスタ（トラッカー・ステータス・優先度）
-- -----------------------------------------------------------------------------

CREATE TABLE trackers (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name VARCHAR(64) NOT NULL UNIQUE,
  description TEXT,
  display_order INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE trackers IS 'チケット種別（Feature, Issue 等）';

CREATE TABLE issue_statuses (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name VARCHAR(64) NOT NULL UNIQUE,
  is_closed BOOLEAN NOT NULL DEFAULT FALSE,
  display_order INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE issue_statuses IS 'チケットステータス';

CREATE TABLE priorities (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name VARCHAR(64) NOT NULL UNIQUE,
  is_default BOOLEAN NOT NULL DEFAULT FALSE,
  display_order INTEGER NOT NULL DEFAULT 0
);

COMMENT ON TABLE priorities IS 'チケット優先度';

-- -----------------------------------------------------------------------------
-- 4. チケット・関連・ウォッチャー・履歴
-- -----------------------------------------------------------------------------

CREATE TABLE issues (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  project_id BIGINT NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
  tracker_id BIGINT NOT NULL REFERENCES trackers (id),
  status_id BIGINT NOT NULL REFERENCES issue_statuses (id),
  priority_id BIGINT NOT NULL REFERENCES priorities (id),
  parent_id BIGINT REFERENCES issues (id) ON DELETE SET NULL,
  version_id BIGINT REFERENCES versions (id) ON DELETE SET NULL,
  subject VARCHAR(255) NOT NULL,
  description TEXT,
  author_id BIGINT NOT NULL REFERENCES users (id),
  assignee_id BIGINT REFERENCES users (id) ON DELETE SET NULL,
  assignee_group_id BIGINT REFERENCES user_groups (id) ON DELETE SET NULL,
  start_date DATE,
  due_date DATE,
  actual_start_date DATE,
  actual_end_date DATE,
  estimated_hours NUMERIC(8, 2) CHECK (estimated_hours >= 0),
  done_ratio SMALLINT NOT NULL DEFAULT 0 CHECK (done_ratio BETWEEN 0 AND 100),
  version INTEGER NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_issues_assignee_exclusive CHECK (
    NOT (assignee_id IS NOT NULL AND assignee_group_id IS NOT NULL)
  )
);

COMMENT ON TABLE issues IS 'チケット';

CREATE INDEX idx_issues_project_id ON issues (project_id);
CREATE INDEX idx_issues_status_id ON issues (status_id);
CREATE INDEX idx_issues_assignee_id ON issues (assignee_id);
CREATE INDEX idx_issues_assignee_group_id ON issues (assignee_group_id);
CREATE INDEX idx_issues_parent_id ON issues (parent_id);
CREATE INDEX idx_issues_project_created_at_desc ON issues (project_id, created_at DESC);
CREATE INDEX idx_issues_updated_at_desc ON issues (updated_at DESC);
CREATE INDEX idx_issues_version_id ON issues (version_id);
CREATE INDEX idx_issues_start_date ON issues (start_date);
CREATE INDEX idx_issues_due_date ON issues (due_date);

CREATE TABLE issue_relations (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  issue_from_id BIGINT NOT NULL REFERENCES issues (id) ON DELETE CASCADE,
  issue_to_id BIGINT NOT NULL REFERENCES issues (id) ON DELETE CASCADE,
  relation_type VARCHAR(32) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE (issue_from_id, issue_to_id, relation_type)
);

COMMENT ON TABLE issue_relations IS '関連チケット';

CREATE TABLE issue_watchers (
  issue_id BIGINT NOT NULL REFERENCES issues (id) ON DELETE CASCADE,
  user_id BIGINT NOT NULL REFERENCES users (id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (issue_id, user_id)
);

COMMENT ON TABLE issue_watchers IS 'チケットウォッチャー';

CREATE INDEX idx_issue_watchers_user_id ON issue_watchers (user_id);

CREATE TABLE issue_journals (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  issue_id BIGINT NOT NULL REFERENCES issues (id) ON DELETE CASCADE,
  user_id BIGINT NOT NULL REFERENCES users (id),
  notes TEXT,
  details JSONB NOT NULL DEFAULT '[]'::jsonb,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ
);

COMMENT ON TABLE issue_journals IS 'チケット変更履歴・コメント';

CREATE INDEX idx_issue_journals_issue_id ON issue_journals (issue_id);
CREATE INDEX idx_issue_journals_created_at_desc ON issue_journals (created_at DESC);

-- -----------------------------------------------------------------------------
-- 5. 工数管理
-- -----------------------------------------------------------------------------

CREATE TABLE time_entries (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  project_id BIGINT NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
  issue_id BIGINT REFERENCES issues (id) ON DELETE SET NULL,
  user_id BIGINT NOT NULL REFERENCES users (id),
  activity_name VARCHAR(64) NOT NULL,
  spent_on DATE NOT NULL,
  hours NUMERIC(8, 2) NOT NULL CHECK (hours >= 0),
  comments VARCHAR(512),
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE time_entries IS '作業時間（工数）記録';

CREATE INDEX idx_time_entries_project_id ON time_entries (project_id);
CREATE INDEX idx_time_entries_issue_id ON time_entries (issue_id);
CREATE INDEX idx_time_entries_user_id ON time_entries (user_id);
CREATE INDEX idx_time_entries_project_spent_on ON time_entries (project_id, spent_on);
CREATE INDEX idx_time_entries_created_at_desc ON time_entries (created_at DESC);

-- チケットテンプレート
CREATE TABLE issue_templates (
  id          BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  project_id  BIGINT       REFERENCES projects (id) ON DELETE CASCADE,
  name        VARCHAR(255) NOT NULL,
  description TEXT,
  is_active   BOOLEAN      NOT NULL DEFAULT TRUE,
  created_by  BIGINT       NOT NULL REFERENCES users (id),
  created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
  updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_issue_templates_project_id ON issue_templates (project_id);

-- チケットテンプレート明細
CREATE TABLE issue_template_items (
  id              BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
  template_id     BIGINT       NOT NULL REFERENCES issue_templates (id) ON DELETE CASCADE,
  display_order   INTEGER      NOT NULL DEFAULT 1,
  tracker_id      BIGINT       NOT NULL REFERENCES trackers (id),
  status_id       BIGINT       NOT NULL REFERENCES issue_statuses (id),
  priority_id     BIGINT       NOT NULL REFERENCES priorities (id),
  subject         VARCHAR(255) NOT NULL,
  description     TEXT,
  estimated_hours NUMERIC(8,2) CHECK (estimated_hours >= 0)
);

CREATE INDEX idx_issue_template_items_template_id ON issue_template_items (template_id);

-- -----------------------------------------------------------------------------
-- 6. GitHub リポジトリ連携
-- -----------------------------------------------------------------------------

CREATE TABLE project_repositories (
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

CREATE TABLE repository_commits (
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

CREATE INDEX idx_repository_commits_repo_committed
  ON repository_commits (repository_id, committed_at DESC, id DESC);

CREATE TABLE issue_commits (
  issue_id BIGINT NOT NULL REFERENCES issues (id) ON DELETE CASCADE,
  commit_id BIGINT NOT NULL REFERENCES repository_commits (id) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (issue_id, commit_id)
);

COMMENT ON TABLE issue_commits IS 'チケット・コミット紐付け';

CREATE INDEX idx_issue_commits_commit_id ON issue_commits (commit_id);

-- -----------------------------------------------------------------------------
-- 7. 祝日・休日マスタ
-- -----------------------------------------------------------------------------

CREATE TABLE holidays (
  id           BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  holiday_date DATE         NOT NULL UNIQUE,
  name         VARCHAR(128) NOT NULL,
  holiday_type VARCHAR(32)  NOT NULL DEFAULT 'NATIONAL'
    CHECK (holiday_type IN ('NATIONAL', 'COMPANY', 'OTHER')),
  created_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE holidays IS '祝日・休日マスタ（ガントチャート休日表示用）';


-- チケット添付ファイル（画像・資料のバイナリ保存）
CREATE TABLE issue_attachments (
  id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  issue_id BIGINT NOT NULL REFERENCES issues (id) ON DELETE CASCADE,
  uploader_id BIGINT NOT NULL REFERENCES users (id),
  file_name VARCHAR(255) NOT NULL,
  content_type VARCHAR(128) NOT NULL,
  file_size BIGINT NOT NULL CHECK (file_size > 0),
  description VARCHAR(500),
  content BYTEA NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE issue_attachments IS 'チケット添付ファイル';
CREATE INDEX idx_issue_attachments_issue_id ON issue_attachments (issue_id, created_at, id);

-- -----------------------------------------------------------------------------
-- 8. Wiki（ドキュメント・議事録管理）
-- -----------------------------------------------------------------------------

CREATE TABLE wiki_pages (
  id            BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  project_id    BIGINT       NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
  parent_id     BIGINT       REFERENCES wiki_pages (id) ON DELETE SET NULL,
  title         VARCHAR(200) NOT NULL,
  content       TEXT         NOT NULL DEFAULT '',
  version       INTEGER      NOT NULL DEFAULT 1 CHECK (version >= 1),
  author_id     BIGINT       NOT NULL REFERENCES users (id),
  updated_by_id BIGINT       NOT NULL REFERENCES users (id),
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at    TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE (project_id, title)
);

COMMENT ON TABLE wiki_pages IS 'プロジェクト Wiki ページ';

CREATE INDEX idx_wiki_pages_project_id ON wiki_pages (project_id);
CREATE INDEX idx_wiki_pages_parent_id ON wiki_pages (parent_id);

CREATE TABLE wiki_page_revisions (
  id             BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  wiki_page_id   BIGINT       NOT NULL REFERENCES wiki_pages (id) ON DELETE CASCADE,
  version        INTEGER      NOT NULL CHECK (version >= 1),
  title          VARCHAR(200) NOT NULL,
  content        TEXT         NOT NULL DEFAULT '',
  change_comment VARCHAR(255),
  author_id      BIGINT       NOT NULL REFERENCES users (id),
  created_at     TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE (wiki_page_id, version)
);

COMMENT ON TABLE wiki_page_revisions IS 'プロジェクト Wiki ページ版履歴';

CREATE INDEX idx_wiki_page_revisions_page_id ON wiki_page_revisions (wiki_page_id);
CREATE INDEX idx_wiki_page_revisions_created_at ON wiki_page_revisions (created_at);

-- -----------------------------------------------------------------------------
-- 16. ニュース（お知らせ）・コメント
-- -----------------------------------------------------------------------------

CREATE TABLE news (
  id          BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  project_id  BIGINT       REFERENCES projects (id) ON DELETE CASCADE,
  title       VARCHAR(200) NOT NULL,
  summary     VARCHAR(500),
  content     TEXT,
  pinned      BOOLEAN      NOT NULL DEFAULT FALSE,
  author_id   BIGINT       NOT NULL REFERENCES users (id),
  created_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE news IS 'ニュース（お知らせ：project_id が NULL の場合はシステム全体のお知らせ）';

CREATE INDEX idx_news_project_id ON news (project_id);
CREATE INDEX idx_news_pinned_created_at ON news (pinned DESC, created_at DESC, id DESC);
CREATE INDEX idx_news_created_at ON news (created_at DESC);

CREATE TABLE news_comments (
  id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  news_id    BIGINT      NOT NULL REFERENCES news (id) ON DELETE CASCADE,
  user_id    BIGINT      NOT NULL REFERENCES users (id),
  content    TEXT        NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ
);

COMMENT ON TABLE news_comments IS 'ニュースコメント';

CREATE INDEX idx_news_comments_news_id_created_at
  ON news_comments (news_id, created_at ASC, id ASC);
