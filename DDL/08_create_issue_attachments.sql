-- 既存データベース向け冪等マイグレーション: チケット添付ファイルテーブル作成
CREATE TABLE IF NOT EXISTS issue_attachments (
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
CREATE INDEX IF NOT EXISTS idx_issue_attachments_issue_id
  ON issue_attachments (issue_id, created_at, id);
