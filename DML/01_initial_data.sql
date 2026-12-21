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

-- 祝日・休日（2026年〜2028年 日本の国民の祝日・振替休日・国民の休日）
INSERT INTO holidays (holiday_date, name, holiday_type) VALUES
  -- 2026年
  ('2026-01-01', '元日', 'NATIONAL'),
  ('2026-01-12', '成人の日', 'NATIONAL'),
  ('2026-02-11', '建国記念の日', 'NATIONAL'),
  ('2026-02-23', '天皇誕生日', 'NATIONAL'),
  ('2026-03-20', '春分の日', 'NATIONAL'),
  ('2026-04-29', '昭和の日', 'NATIONAL'),
  ('2026-05-03', '憲法記念日', 'NATIONAL'),
  ('2026-05-04', 'みどりの日', 'NATIONAL'),
  ('2026-05-05', 'こどもの日', 'NATIONAL'),
  ('2026-05-06', '振替休日', 'NATIONAL'),
  ('2026-07-20', '海の日', 'NATIONAL'),
  ('2026-08-11', '山の日', 'NATIONAL'),
  ('2026-09-21', '敬老の日', 'NATIONAL'),
  ('2026-09-22', '国民の休日', 'NATIONAL'),
  ('2026-09-23', '秋分の日', 'NATIONAL'),
  ('2026-10-12', 'スポーツの日', 'NATIONAL'),
  ('2026-11-03', '文化の日', 'NATIONAL'),
  ('2026-11-23', '勤労感謝の日', 'NATIONAL'),
  -- 2027年
  ('2027-01-01', '元日', 'NATIONAL'),
  ('2027-01-11', '成人の日', 'NATIONAL'),
  ('2027-02-11', '建国記念の日', 'NATIONAL'),
  ('2027-02-23', '天皇誕生日', 'NATIONAL'),
  ('2027-03-21', '春分の日', 'NATIONAL'),
  ('2027-03-22', '振替休日', 'NATIONAL'),
  ('2027-04-29', '昭和の日', 'NATIONAL'),
  ('2027-05-03', '憲法記念日', 'NATIONAL'),
  ('2027-05-04', 'みどりの日', 'NATIONAL'),
  ('2027-05-05', 'こどもの日', 'NATIONAL'),
  ('2027-07-19', '海の日', 'NATIONAL'),
  ('2027-08-11', '山の日', 'NATIONAL'),
  ('2027-09-20', '敬老の日', 'NATIONAL'),
  ('2027-09-23', '秋分の日', 'NATIONAL'),
  ('2027-10-11', 'スポーツの日', 'NATIONAL'),
  ('2027-11-03', '文化の日', 'NATIONAL'),
  ('2027-11-23', '勤労感謝の日', 'NATIONAL'),
  -- 2028年
  ('2028-01-01', '元日', 'NATIONAL'),
  ('2028-01-10', '成人の日', 'NATIONAL'),
  ('2028-02-11', '建国記念の日', 'NATIONAL'),
  ('2028-02-23', '天皇誕生日', 'NATIONAL'),
  ('2028-03-20', '春分の日', 'NATIONAL'),
  ('2028-04-29', '昭和の日', 'NATIONAL'),
  ('2028-05-03', '憲法記念日', 'NATIONAL'),
  ('2028-05-04', 'みどりの日', 'NATIONAL'),
  ('2028-05-05', 'こどもの日', 'NATIONAL'),
  ('2028-07-17', '海の日', 'NATIONAL'),
  ('2028-08-11', '山の日', 'NATIONAL'),
  ('2028-09-18', '敬老の日', 'NATIONAL'),
  ('2028-09-22', '秋分の日', 'NATIONAL'),
  ('2028-10-09', 'スポーツの日', 'NATIONAL'),
  ('2028-11-03', '文化の日', 'NATIONAL'),
  ('2028-11-23', '勤労感謝の日', 'NATIONAL')
ON CONFLICT (holiday_date) DO NOTHING;
