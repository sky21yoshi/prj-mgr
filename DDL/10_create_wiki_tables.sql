-- =============================================================================
-- 既存データベースへのマイグレーション: Wiki（ドキュメント・議事録管理）テーブル作成
-- 実行前提: DDL/01_create_tables.sql が適用済みであること
-- 再実行しても安全（冪等）です。
-- =============================================================================

CREATE TABLE IF NOT EXISTS wiki_pages (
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

CREATE INDEX IF NOT EXISTS idx_wiki_pages_project_id ON wiki_pages (project_id);
CREATE INDEX IF NOT EXISTS idx_wiki_pages_parent_id ON wiki_pages (parent_id);

CREATE TABLE IF NOT EXISTS wiki_page_revisions (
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

CREATE INDEX IF NOT EXISTS idx_wiki_page_revisions_page_id ON wiki_page_revisions (wiki_page_id);
CREATE INDEX IF NOT EXISTS idx_wiki_page_revisions_created_at
  ON wiki_page_revisions (created_at);
