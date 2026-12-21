-- =============================================================================
-- 既存環境向けマイグレーション: 祝日・休日マスタテーブル作成および 2026〜2028 年祝日投入
-- =============================================================================

CREATE TABLE IF NOT EXISTS holidays (
  id           BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  holiday_date DATE         NOT NULL UNIQUE,
  name         VARCHAR(128) NOT NULL,
  holiday_type VARCHAR(32)  NOT NULL DEFAULT 'NATIONAL'
    CHECK (holiday_type IN ('NATIONAL', 'COMPANY', 'OTHER')),
  created_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE holidays IS '祝日・休日マスタ（ガントチャート休日表示用）';

-- 2026年〜2028年 日本の国民の祝日（振替休日・国民の休日を含む）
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
