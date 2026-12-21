-- 回答反馈：赞/踩与点踩原因；一条提问每人一条，可改可撤（rating 为 up / down）。
CREATE TABLE qa_feedback (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  request_id  VARCHAR(64) NOT NULL,
  qa_log_id   BIGINT UNSIGNED NOT NULL,
  user_id     BIGINT UNSIGNED NOT NULL,
  dorm_id     BIGINT UNSIGNED NULL,
  rating      VARCHAR(8) NOT NULL,
  reasons     VARCHAR(120) NULL,
  created_at  DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  updated_at  DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_feedback_request_user (request_id, user_id),
  KEY idx_feedback_rating (rating, created_at),
  KEY idx_feedback_qa (qa_log_id),
  CONSTRAINT ck_feedback_rating CHECK (rating IN ('up','down')),
  CONSTRAINT fk_feedback_qa FOREIGN KEY (qa_log_id) REFERENCES qa_log(id) ON DELETE CASCADE,
  CONSTRAINT fk_feedback_user FOREIGN KEY (user_id) REFERENCES user_account(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 反馈按 request_id 反查提问记录，补一个索引避免全表扫描。
ALTER TABLE qa_log ADD KEY idx_qa_request (request_id);