package com.ansu.notify;

import java.time.LocalDateTime;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;

/**
 * 通知 outbox 写入端：业务侧只负责「入队」，由 {@link NotificationDispatcher} 统一发送。
 * 与状态迁移同一事务，幂等键冲突时静默忽略。
 */
@Service
public class NotificationOutbox {

    private final JdbcTemplate jdbc;

    public NotificationOutbox(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public boolean enqueue(long userId, String type, String title, String body,
                           String refType, long refId, String idempotencyKey) {
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        int inserted = jdbc.update("""
                INSERT IGNORE INTO notification
                (user_id, type, title, body, ref_type, ref_id, status, retry_count, next_retry_at, idempotency_key)
                VALUES (?, ?, ?, ?, ?, ?, 'pending', 0, ?, ?)
                """, userId, type, title, body, refType, refId, now, idempotencyKey);
        return inserted > 0;
    }
}
