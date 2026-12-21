-- 合成波形片段（演示用，不参与告警判定）：供告警详情页「波形 / V-I（合成演示）」面板展示。
-- 注入场景时先写入 alert_id 为空的待绑定记录，LoadEvaluator 生成告警后挂到该告警上。
CREATE TABLE waveform_snippet (
  id                 BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  alert_id           BIGINT UNSIGNED NULL,
  dorm_id            BIGINT UNSIGNED NOT NULL,
  scenario           VARCHAR(32)  NULL,
  source             VARCHAR(32)  NOT NULL DEFAULT 'synthetic',
  sample_rate_hz     INT          NOT NULL DEFAULT 10000,
  features_json      TEXT         NULL,
  vi_trajectory_json MEDIUMTEXT   NULL,
  created_at         DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  KEY idx_waveform_alert (alert_id),
  KEY idx_waveform_dorm (dorm_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;