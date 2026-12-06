-- 事件流首次查看水位：每个用户第一次打开通知中心时，把当时已有的事件全部视为已读，
-- 之后新产生的事件才算未读，避免角标出现几百条历史未读。
CREATE TABLE IF NOT EXISTS event_read_watermark (
  user_id    BIGINT UNSIGNED NOT NULL,
  max_event_id BIGINT UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
