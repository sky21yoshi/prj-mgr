-- =============================================================================
-- 既存データベースへのマイグレーション: ニュース（お知らせ）・コメントテーブル作成
-- 実行前提: DDL/01_create_tables.sql が適用済みであること
-- 再実行しても安全（冪等）です。
-- =============================================================================

CREATE TABLE IF NOT EXISTS news (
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

CREATE INDEX IF NOT EXISTS idx_news_project_id ON news (project_id);
CREATE INDEX IF NOT EXISTS idx_news_pinned_created_at ON news (pinned DESC, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_news_created_at ON news (created_at DESC);

CREATE TABLE IF NOT EXISTS news_comments (
  id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  news_id    BIGINT      NOT NULL REFERENCES news (id) ON DELETE CASCADE,
  user_id    BIGINT      NOT NULL REFERENCES users (id),
  content    TEXT        NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMPTZ
);

COMMENT ON TABLE news_comments IS 'ニュースコメント';

CREATE INDEX IF NOT EXISTS idx_news_comments_news_id_created_at
  ON news_comments (news_id, created_at ASC, id ASC);
