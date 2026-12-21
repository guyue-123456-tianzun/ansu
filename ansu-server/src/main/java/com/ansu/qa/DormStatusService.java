package com.ansu.qa;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;

/**
 * 本宿舍实时状态：只按 JWT 里的 dormId 查询（不接收前端传入的宿舍号），
 * 供账号状态查询模板与规定问答的上下文数据使用。模型只复述这些结构化事实。
 */
@Service
public class DormStatusService {

    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final JdbcTemplate jdbc;

    public DormStatusService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** 按房间号（如「314」）查宿舍主键；找不到返回 null。供宿管/管理员按宿舍号查询。 */
    public Long findDormIdByRoom(String roomNo) {
        if (roomNo == null || roomNo.isBlank()) {
            return null;
        }
        List<Long> ids = jdbc.query("SELECT id FROM dorm WHERE room_no = ? ORDER BY id LIMIT 1",
                (rs, rowNum) -> rs.getLong(1), roomNo.trim());
        return ids.isEmpty() ? null : ids.get(0);
    }

    /** dormId 为空或查不到时返回 null。 */
    public Map<String, Object> snapshot(Long dormId) {
        if (dormId == null) {
            return null;
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT d.id, d.room_no, d.status, d.credit_score, d.violation_count, d.lock_until,
                       d.last_violation_at, b.name AS building_name
                FROM dorm d JOIN building b ON b.id = d.building_id
                WHERE d.id = ?
                """, dormId);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);

        List<Map<String, Object>> alerts = jdbc.queryForList("""
                SELECT id, level, alert_type, status, ts, trigger_value, threshold
                FROM alert_log WHERE dorm_id = ? ORDER BY id DESC LIMIT 1
                """, dormId);
        Integer openAlerts = jdbc.queryForObject("""
                SELECT COUNT(*) FROM alert_log WHERE dorm_id = ?
                  AND status IN ('open','notified','student_responded','reviewing')
                """, Integer.class, dormId);

        List<Map<String, Object>> repairs = jdbc.queryForList("""
                SELECT id, category, status, created_at, resolved_at
                FROM repair_ticket WHERE dorm_id = ? ORDER BY id DESC LIMIT 3
                """, dormId);
        Integer openRepairs = jdbc.queryForObject("""
                SELECT COUNT(*) FROM repair_ticket WHERE dorm_id = ?
                  AND status IN ('open','accepted','processing')
                """, Integer.class, dormId);

        List<Map<String, Object>> appeals = jdbc.queryForList("""
                SELECT id, alert_id, status, submitted_at, deadline_at
                FROM appeal WHERE dorm_id = ? ORDER BY id DESC LIMIT 1
                """, dormId);

        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("dorm_id", ((Number) row.get("id")).longValue());
        snap.put("building_name", String.valueOf(row.get("building_name")));
        snap.put("room_no", String.valueOf(row.get("room_no")));
        snap.put("status", String.valueOf(row.get("status")));
        snap.put("credit_score", ((Number) row.get("credit_score")).intValue());
        snap.put("violation_count", ((Number) row.get("violation_count")).intValue());
        snap.put("lock_until", TimeUtil.toLocal(row.get("lock_until")));
        snap.put("last_violation_at", TimeUtil.toLocal(row.get("last_violation_at")));
        snap.put("latest_alert", alerts.isEmpty() ? null : alerts.get(0));
        snap.put("open_alerts", openAlerts == null ? 0 : openAlerts);
        snap.put("recent_repairs", repairs);
        snap.put("open_repairs", openRepairs == null ? 0 : openRepairs);
        snap.put("latest_appeal", appeals.isEmpty() ? null : appeals.get(0));
        return snap;
    }

    /** 传给规定问答模型的本宿舍数据（只包含复述所需字段）。 */
    public Map<String, Object> allowedData(Long dormId) {
        Map<String, Object> snap = snapshot(dormId);
        if (snap == null) {
            return Map.of();
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("room", roomLabel(snap));
        data.put("dorm_status", QaReplies.dormStatusText(String.valueOf(snap.get("status"))));
        data.put("credit_score", snap.get("credit_score"));
        data.put("violation_count", snap.get("violation_count"));
        data.put("locked", snap.get("lock_until") != null);
        Object lock = snap.get("lock_until");
        if (lock instanceof LocalDateTime lockUntil) {
            data.put("lock_until", lockUntil.format(MINUTE));
        }
        @SuppressWarnings("unchecked")
        Map<String, Object> alert = (Map<String, Object>) snap.get("latest_alert");
        if (alert != null) {
            Map<String, Object> brief = new LinkedHashMap<>();
            brief.put("time", fmt(alert.get("ts")));
            brief.put("alert_type", QaReplies.alertTypeText(String.valueOf(alert.get("alert_type"))));
            brief.put("status", QaReplies.alertStatusText(String.valueOf(alert.get("status"))));
            data.put("latest_alert", brief);
        }
        data.put("open_repairs", snap.get("open_repairs"));
        return data;
    }

    public static String roomLabel(Map<String, Object> snap) {
        return snap.get("building_name") + " " + snap.get("room_no");
    }

    private static String fmt(Object value) {
        LocalDateTime time = TimeUtil.toLocal(value);
        return time == null ? "" : time.format(MINUTE);
    }
}