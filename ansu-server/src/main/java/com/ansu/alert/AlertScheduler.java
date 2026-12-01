package com.ansu.alert;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.ansu.common.TimeUtil;
import com.ansu.dorm.DormLockService;
import com.ansu.notify.NotificationOutbox;
import com.ansu.safety.ThresholdService;

@Component
public class AlertScheduler {

    private final JdbcTemplate jdbc;
    private final DormLockService lockService;
    private final ThresholdService thresholds;
    private final NotificationOutbox outbox;

    public AlertScheduler(JdbcTemplate jdbc, DormLockService lockService, ThresholdService thresholds,
                          NotificationOutbox outbox) {
        this.jdbc = jdbc;
        this.lockService = lockService;
        this.thresholds = thresholds;
        this.outbox = outbox;
    }

    @Scheduled(fixedDelay = 5000)
    public void expireLocks() {
        lockService.expireLocks(LocalDateTime.now(TimeUtil.ZONE));
    }

    @Scheduled(fixedDelay = 500)
    public void cutUnremoved() {
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        LocalDateTime deadline = now.minusSeconds(5);

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, dorm_id FROM alert_log
                WHERE alert_type = 'resistive' AND status = 'notified' AND tier = 'severe' AND created_at <= ?
                ORDER BY id LIMIT 10
                """, deadline);

        for (Map<String, Object> row : rows) {
            long alertId = ((Number) row.get("id")).longValue();
            long dormId = ((Number) row.get("dorm_id")).longValue();

            Integer warns = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM dorm
                    WHERE id = ? AND status = 'warned' AND active_alert_id = ?
                    """, Integer.class, dormId, alertId);
            if (warns == null || warns == 0) {
                continue;
            }

            // 24h 滚动窗口计分；第 3 次起转 locked 并写 lock_until（扣分与锁定都在这里）
            DormLockService.ViolationResult result = lockService.applyViolation(dormId, alertId, now);

            jdbc.update("UPDATE alert_log SET status = 'resolved', resolved_at = ? WHERE id = ?",
                    now, alertId);

            jdbc.update("""
                    INSERT IGNORE INTO action_log
                    (subject_type, subject_id, action, actor_type, ts, detail_json, request_id, idempotency_key)
                    VALUES ('alert', ?, 'cut_off', 'system', ?, '{}', ?, ?)
                    """, alertId, now, "cut-" + alertId, "cut:" + alertId);

            if (!result.locked()) {
                List<Long> users = jdbc.query(
                        "SELECT id FROM user_account WHERE dorm_id = ? AND role = 'student' LIMIT 1",
                        (rs, rowNum) -> rs.getLong(1), dormId);
                if (!users.isEmpty()) {
                    long userId = users.get(0);
                    outbox.enqueue(userId, "alert", "已模拟分闸",
                            dormId + " 宿舍未在 5 秒内撤除，已模拟分闸。",
                            "alert", alertId, "notify:" + userId + ":alert:" + alertId + ":cut");
                }
            }
        }
    }

    @Scheduled(fixedDelay = 1000)
    public void recoverCutOff() {
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT d.id, d.active_alert_id, d.restore_mode,
                       (SELECT MAX(al.ts) FROM action_log al
                        WHERE al.subject_type = 'alert' AND al.subject_id = d.active_alert_id
                          AND al.action = 'student_removed') AS removed_at
                FROM dorm d
                WHERE d.status = 'cut_off' AND d.active_alert_id IS NOT NULL
                  AND d.restore_mode IS NULL
                """);
        for (Map<String, Object> row : rows) {
            long dormId = ((Number) row.get("id")).longValue();
            long alertId = ((Number) row.get("active_alert_id")).longValue();
            // 学生已撤除：从撤除那一刻起等满 restore_s 才恢复，前端倒计时与这里一致
            LocalDateTime removedAt = TimeUtil.toLocal(row.get("removed_at"));
            if (removedAt != null) {
                LocalDateTime deadline = removedAt.plusSeconds(thresholds.intValue("resistive.restore_s", 30));
                if (now.isBefore(deadline)) {
                    // 等待期内模拟“设备已拔掉、功率维持 32W”，否则 30 秒前的记录滚出窗口后
                    // “最近 30 秒均为低功率”永远不成立，宿舍会卡在 cut_off。
                    jdbc.update("""
                            INSERT IGNORE INTO load_record
                            (dorm_id, ts, p_active_kw, pf, leakage_ma, temp_c, source, demo_run_id)
                            SELECT ?, ?, 0.032, 0.98, 5, 28.0, 'mock_event', d.active_run_id
                            FROM dorm d WHERE d.id = ?
                            """, dormId, now, dormId);
                    continue;
                }
            }
            List<Double> powers = jdbc.query("""
                    SELECT p_active_kw FROM load_record
                    WHERE dorm_id = ? AND ts >= ?
                    ORDER BY ts DESC LIMIT 30
                    """, (rs, rowNum) -> rs.getDouble(1), dormId, now.minusSeconds(30));
            if (powers.size() < 25 || powers.stream().anyMatch(p -> p >= 0.05)) {
                continue;
            }
            jdbc.update("""
                    UPDATE dorm SET status = 'normal', active_alert_id = NULL, updated_at = ?
                    WHERE id = ? AND status = 'cut_off'
                    """, now, dormId);
            jdbc.update("UPDATE alert_log SET status = 'resolved', resolved_at = COALESCE(resolved_at, ?) WHERE id = ?",
                    now, alertId);
            jdbc.update("""
                    INSERT IGNORE INTO action_log
                    (subject_type, subject_id, action, actor_type, ts, detail_json, request_id, idempotency_key)
                    VALUES ('alert', ?, 'auto_recover', 'system', ?, '{}', ?, ?)
                    """, alertId, now, "recover-" + alertId, "auto_recover:" + alertId);
        }
    }
}
