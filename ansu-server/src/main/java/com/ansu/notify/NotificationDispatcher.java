package com.ansu.notify;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ansu.common.TimeUtil;

/**
 * outbox 派发：每 5 秒扫一次到期的 pending 通知（SPEC 默认 30s，演示环境调快）。
 * 发送失败按 2^retry × 30s 退避，最多 3 次；达到上限置 failed。
 */
@Component
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final JdbcTemplate jdbc;
    private final NotificationSender sender;

    public NotificationDispatcher(JdbcTemplate jdbc, NotificationSender sender) {
        this.jdbc = jdbc;
        this.sender = sender;
    }

    @Scheduled(fixedDelayString = "${ansu.notify.dispatch-ms:5000}")
    public void dispatch() {
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);

        // 先清理已耗尽重试次数的记录，避免再被当成「待发送」成功投递
        jdbc.update("""
                UPDATE notification SET status = 'failed', next_retry_at = NULL
                WHERE status = 'pending' AND retry_count >= ?
                """, NotificationRetry.MAX_RETRY);

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, user_id, type, title, body, ref_type, ref_id, retry_count
                FROM notification
                WHERE status = 'pending' AND (next_retry_at IS NULL OR next_retry_at <= ?)
                ORDER BY id LIMIT 50
                """, now);

        for (Map<String, Object> row : rows) {
            long id = ((Number) row.get("id")).longValue();
            int retry = ((Number) row.get("retry_count")).intValue();
            NotificationSender.NotificationMessage message = new NotificationSender.NotificationMessage(
                    id,
                    ((Number) row.get("user_id")).longValue(),
                    String.valueOf(row.get("type")),
                    String.valueOf(row.get("title")),
                    String.valueOf(row.get("body")),
                    String.valueOf(row.get("ref_type")),
                    ((Number) row.get("ref_id")).longValue(),
                    retry);
            try {
                sender.send(message);
                jdbc.update("UPDATE notification SET status = 'sent', next_retry_at = NULL WHERE id = ?", id);
            } catch (Exception e) {
                int next = retry + 1;
                if (NotificationRetry.giveUp(next)) {
                    jdbc.update("""
                            UPDATE notification SET status = 'failed', retry_count = ?, next_retry_at = NULL
                            WHERE id = ?
                            """, next, id);
                    log.warn("通知投递失败已达上限 id={} err={}", id, e.getMessage());
                } else {
                    LocalDateTime nextAt = NotificationRetry.nextAttempt(now, next);
                    jdbc.update("""
                            UPDATE notification SET retry_count = ?, next_retry_at = ? WHERE id = ?
                            """, next, nextAt, id);
                    log.warn("通知投递失败 id={} 第 {} 次，{} 秒后重试", id, next, NotificationRetry.delaySeconds(next));
                }
            }
        }
    }
}
