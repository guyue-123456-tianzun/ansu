-- 数据分析页：qa_log 时间索引 + AI 洞察缓存表
CREATE INDEX idx_qa_created ON qa_log (created_at);
CREATE INDEX idx_qa_created_intent_source ON qa_log (created_at, intent, hit_source);

CREATE TABLE qa_insight_cache (
  id            BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  window_days   INT NOT NULL,
  stat_date     DATE NOT NULL,
  status        VARCHAR(16) NOT NULL,
  content       TEXT NULL,
  gen_by        VARCHAR(16) NULL,
  model         VARCHAR(64) NULL,
  guard_json    JSON NULL,
  ai_attempts   INT NOT NULL DEFAULT 0,
  generated_at  DATETIME(3) NULL,
  created_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_insight_window_date (window_days, stat_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;