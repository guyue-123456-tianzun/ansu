package com.ansu.alert;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ansu.dorm.DormLockService;
import com.ansu.notify.NotificationOutbox;
import com.ansu.safety.Decision;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class AlertService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final NotificationOutbox outbox;
    private final DormLockService lockService;

    public AlertService(JdbcTemplate jdbc, ObjectMapper json, NotificationOutbox outbox,
                        DormLockService lockService) {
        this.jdbc = jdbc;
        this.json = json;
        this.outbox = outbox;
        this.lockService = lockService;
    }

    @Transactional
    public long createResistiveAlert(long dormId, String runId, Decision decision,
                                     List<Map<String, Object>> points, LocalDateTime eventTime) {
        return createAlert(dormId, runId, decision, points, eventTime, "resistive");
    }

    /**
     * 创建告警。alertType 用于锁定中仍要放行的 urgent 漏电/温度（安全覆盖）。
     */
    @Transactional
    public long createAlert(long dormId, String runId, Decision decision,
                            List<Map<String, Object>> points, LocalDateTime eventTime,
                            String alertType) {
        String idem = "alert:" + runId + ":" + dormId + ":" + alertType + ":" + eventTime;
        List<Long> existing = jdbc.query("SELECT id FROM alert_log WHERE idempotency_key = ?",
                (rs, rowNum) -> rs.getLong(1), idem);
        if (!existing.isEmpty()) {
            return existing.get(0);
        }

        Map<String, Object> window = new LinkedHashMap<>();
        window.put("before_s", 300);
        window.put("after_s", 300);
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("window", window);
        snapshot.put("points", points);

        String snapshotJson;
        try {
            snapshotJson = json.writeValueAsString(snapshot);
        } catch (Exception e) {
            throw new IllegalStateException("证据快照序列化失败", e);
        }

        jdbc.update("""
                INSERT INTO alert_log
                (dorm_id, ts, level, alert_type, tier, trigger_value, threshold, snapshot_json,
                 status, rule_version, demo_run_id, idempotency_key, notified_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'notified', ?, ?, ?, ?)
                """,
                dormId, eventTime, decision.level(), alertType, tier(decision),
                decision.steadyW(), decision.thresholdW(),
                snapshotJson, decision.thresholdVersion(), runId, idem, eventTime);

        Long alertId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        String tier = tier(decision);

        jdbc.update("""
                UPDATE dorm
                SET status = CASE WHEN status = 'locked' THEN 'locked' ELSE 'warned' END,
                    active_alert_id = ?, active_run_id = ?, updated_at = ?
                WHERE id = ?
                """, alertId, runId, eventTime, dormId);

        List<Long> users = jdbc.query(
                "SELECT id FROM user_account WHERE dorm_id = ? AND role = 'student' AND status = 'active' LIMIT 1",
                (rs, rowNum) -> rs.getLong(1), dormId);

        if ("warning".equals(tier)) {
            lockService.applyWarning(dormId, alertId, eventTime);
        } else if ("severe".equals(tier)) {
            lockService.applySevere(dormId, alertId, eventTime);
        } else if (!users.isEmpty()) {
            long userId = users.get(0);
            outbox.enqueue(userId, "alert",
                    "疑似" + alertTypeCn(alertType) + "负载 " + decision.steadyW() + "W",
                    "motor".equals(alertType)
                            ? dormId + " 宿舍检测到疑似电机类负载（待复核），请查看告警详情。"
                            : dormId + " 宿舍检测到异常，请查看告警详情。",
                    "alert", alertId, "notify:" + userId + ":alert:" + alertId + ":alert");
        }

        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, ts, detail_json, request_id, idempotency_key)
                VALUES ('alert', ?, 'alert_created', 'system', ?, '{}', ?, ?)
                """, alertId, eventTime, "alert-" + alertId, "create:" + alertId);

        return alertId;
    }

    private String tier(Decision decision) {
        return switch (decision.action()) {
            case "WARN_LEARN" -> "warning";
            case "CUT_NOW" -> "severe";
            default -> "notice";
        };
    }

    private static String alertTypeCn(String alertType) {
        return switch (alertType == null ? "" : alertType) {
            case "resistive" -> "阻性";
            case "overload" -> "过载";
            case "motor" -> "电机类";
            case "leakage" -> "漏电";
            case "temp" -> "温度";
            default -> alertType;
        };
    }
}
