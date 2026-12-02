-- =============================================================================
-- prj-mgr 初期マスタデータ投入 (PostgreSQL 18)
-- =============================================================================

-- トラッカー（チケット種別）
INSERT INTO trackers (name, description, display_order) VALUES
  ('Feature', '新機能・機能追加', 1),
  ('Issue', '課題・不具合対応', 2),
  ('Task', '一般作業タスク', 3),
  ('Support', 'サポート・問い合わせ', 4)
ON CONFLICT (name) DO NOTHING;

-- チケットステータス
INSERT INTO issue_statuses (name, is_closed, display_order) VALUES
  ('新規', FALSE, 1),
  ('進行中', FALSE, 2),
  ('レビュー中', FALSE, 3),
  ('完了', TRUE, 4),
  ('却下', TRUE, 5)
ON CONFLICT (name) DO NOTHING;

-- 優先度
INSERT INTO priorities (name, is_default, display_order) VALUES
  ('低', FALSE, 1),
  ('通常', TRUE, 2),
  ('高', FALSE, 3),
  ('緊急', FALSE, 4)
ON CONFLICT (name) DO NOTHING;

-- ロール
INSERT INTO roles (name, description, permissions, display_order) VALUES
  ('管理者', 'プロジェクトの全権限を持つロール', '["PROJECT_MANAGE", "ISSUE_VIEW", "ISSUE_CREATE", "ISSUE_EDIT", "ISSUE_DELETE", "TIME_LOG"]'::jsonb, 1),
  ('開発者', 'チケットの作成・編集・工数記録が可能なロール', '["ISSUE_VIEW", "ISSUE_CREATE", "ISSUE_EDIT", "TIME_LOG"]'::jsonb, 2),
  ('報告者', 'チケットの閲覧・起票が可能なロール', '["ISSUE_VIEW", "ISSUE_CREATE"]'::jsonb, 3),
  ('閲覧者', 'プロジェクト情報の閲覧のみ可能なロール', '["ISSUE_VIEW"]'::jsonb, 4)
ON CONFLICT (name) DO NOTHING;
