-- 软件侧事件签名：不依赖波形硬件，只用现有电表标量
CREATE TABLE IF NOT EXISTS event_signature (
  id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  dorm_id BIGINT UNSIGNED NOT NULL,
  alert_id BIGINT UNSIGNED NULL,
  started_at DATETIME(3) NOT NULL,
  delta_p_w INT NOT NULL,
  steady_p_w INT NOT NULL,
  pf DECIMAL(5,4) NOT NULL,
  duration_s DECIMAL(6,2) NOT NULL,
  signature VARCHAR(24) NOT NULL,
  confidence DECIMAL(4,3) NOT NULL,
  cumulative_w INT NOT NULL DEFAULT 0,
  decision VARCHAR(24) NOT NULL DEFAULT 'none',
  features_json JSON NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_event_signature_dorm_ts (dorm_id, started_at),
  KEY idx_event_signature_alert (alert_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
