package com.ansu.alert;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;
import java.time.format.DateTimeFormatter;

/**
 * 宿管对告警的主动处置：标记已处置 / 直接恢复用电 / 转报修工单。
 *
 * 设计约束：
 * - 只放行 staff（manager/admin），学生不能调用。
 * - 「直接恢复用电」只改 dorm 状态，不清空扣分、不改信用分，保留违规记录可追溯。
 * - 转报修把告警置为 student_responded（处理中），同一告警只允许一个未闭环工单；学生评价关单后告警自动 resolved。
 * - 所有动作都写 action_log，操作人可追溯。
 */
@Service
public class AlertDispositionService {

    private static final DateTimeFormatter IDEM_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final JdbcTemplate jdbc;

    public AlertDispositionService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private record AlertRow(long id, long dormId, String roomNo, String status) {
    }

    private AlertRow requireAlert(long alertId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.id, a.dorm_id, d.room_no, a.status
                FROM alert_log a JOIN dorm d ON d.id = a.dorm_id
                WHERE a.id = ?
                """, alertId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "告警不存在");
        }
        Map<String, Object> row = rows.get(0);
        return new AlertRow(((Number) row.get("id")).longValue(),
                ((Number) row.get("dorm_id")).longValue(),
                String.valueOf(row.get("room_no")),
                String.valueOf(row.get("status")));
    }

    private void requireStaff(UserPrincipal principal) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        String role = principal.role();
        if (!"manager".equals(role) && !"admin".equals(role)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "只有宿管/管理员可以处置告警");
        }
    }

    private void log(long alertId, String action, UserPrincipal operator, LocalDateTime now, String detailJson) {
        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, actor_id, ts, detail_json, request_id, idempotency_key)
                VALUES ('alert', ?, ?, 'manager', ?, ?, ?, ?, ?)
                """, alertId, action, operator.id(), now, detailJson,
                "alert-" + alertId + "-" + action,
                "alert:" + alertId + ":" + action + ":" + operator.id() + ":" + now.format(IDEM_TIME));
    }

    /** 标记已处置：结束待办，不改用电与扣分。 */
    @Transactional
    public Map<String, Object> acknowledge(long alertId, UserPrincipal operator, String note) {
        requireStaff(operator);
        AlertRow alert = requireAlert(alertId);
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);

        jdbc.update("""
                UPDATE alert_log
                SET status = 'resolved', resolved_at = COALESCE(resolved_at, ?)
                WHERE id = ? AND status NOT IN ('resolved', 'closed')
                """, now, alertId);

        log(alertId, "manager_acknowledged", operator, now, noteJson(note));
        return result(alert, "resolved", operator, note);
    }

    /**
     * 直接恢复用电：解除宿舍警告/分闸状态，保留扣分与违规记录。
     * locked 状态不允许（按规格只能管理员在寝室管理页解锁）。
     */
    @Transactional
    public Map<String, Object> restore(long alertId, UserPrincipal operator, String note) {
        requireStaff(operator);
        AlertRow alert = requireAlert(alertId);
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);

        String dormStatus = jdbc.queryForObject(
                "SELECT status FROM dorm WHERE id = ?", String.class, alert.dormId());
        if ("locked".equals(dormStatus)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "宿舍已锁定，请在「寝室管理」页执行解锁");
        }

        jdbc.update("""
                UPDATE dorm
                SET status = 'normal', active_alert_id = NULL, active_run_id = NULL,
                    restore_mode = NULL, updated_at = ?
                WHERE id = ?
                """, now, alert.dormId());
        jdbc.update("""
                UPDATE alert_log
                SET status = 'resolved', resolved_at = COALESCE(resolved_at, ?)
                WHERE id = ?
                """, now, alertId);

        log(alertId, "manager_restored", operator, now, noteJson(note));
        notifyStudent(alert.dormId(), "宿管已恢复用电",
                alert.roomNo() + " 宿舍已由宿管恢复用电。扣分与违规记录保留。",
                "notify:restore:" + alertId + ":" + now.format(IDEM_TIME));
        return result(alert, "resolved", operator, note);
    }

    /** 转报修工单：不改告警状态，由维修闭环后再处置。 */
    @Transactional
    public Map<String, Object> toRepair(long alertId, UserPrincipal operator,
                                        String category, String description) {
        requireStaff(operator);
        AlertRow alert = requireAlert(alertId);
        if (category == null || category.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请选择报修类别");
        }
        if (description == null || description.trim().length() < 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请至少写 5 个字描述问题");
        }
        // 去重：同一告警若已有未闭环（status <> closed）的报修工单，不允许重复创建
        Long existing = jdbc.queryForObject("""
                SELECT COUNT(*) FROM action_log al
                JOIN repair_ticket rt ON rt.id = CAST(JSON_UNQUOTE(JSON_EXTRACT(al.detail_json, '$.ticket_id')) AS UNSIGNED)
                WHERE al.subject_type = 'alert' AND al.subject_id = ?
                  AND al.action = 'manager_converted_to_repair'
                  AND rt.status <> 'closed'
                """, Long.class, alertId);
        if (existing != null && existing > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "该告警已转报修且尚未闭环，请勿重复创建工单");
        }

        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);

        jdbc.update("""
                INSERT INTO repair_ticket
                (dorm_id, user_id, category, description, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'open', ?, ?)
                """, alert.dormId(), operator.id(), category, description.trim(), now, now);
        Long ticketId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        // 告警置为「处理中」，不再计入待处理角标；工单闭环后由 RepairService 置为 resolved
        jdbc.update("""
                UPDATE alert_log SET status = 'student_responded', responded_at = COALESCE(responded_at, ?)
                WHERE id = ? AND status NOT IN ('resolved', 'closed')
                """, now, alertId);

        log(alertId, "manager_converted_to_repair", operator, now,
                "{\"ticket_id\":" + ticketId + "}");
        Map<String, Object> data = result(alert, "student_responded", operator, null);
        data.put("ticket_id", ticketId);
        data.put("category", category);
        return data;
    }

    private String noteJson(String note) {
        String text = note == null ? "" : note.trim();
        if (text.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "处置说明最多 200 字");
        }
        return "{\"note\":\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}";
    }

    private Map<String, Object> result(AlertRow alert, String status,
                                       UserPrincipal operator, String note) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("alert_id", alert.id());
        data.put("dorm_id", alert.dormId());
        data.put("room_no", alert.roomNo());
        data.put("status", status);
        data.put("handled_by", operator.displayName());
        data.put("handled_at", TimeUtil.iso(LocalDateTime.now(TimeUtil.ZONE)));
        data.put("note", note == null ? "" : note);
        return data;
    }

    private void notifyStudent(long dormId, String title, String body, String idem) {
        List<Long> users = jdbc.query(
                "SELECT id FROM user_account WHERE dorm_id = ? AND role = 'student' AND status = 'active' LIMIT 1",
                (rs, rowNum) -> rs.getLong(1), dormId);
        if (users.isEmpty()) {
            return;
        }
        jdbc.update("""
                INSERT IGNORE INTO notification
                (user_id, type, title, body, ref_type, ref_id, status, retry_count, next_retry_at, idempotency_key)
                VALUES (?, 'system', ?, ?, 'alert', ?, 'pending', 0, ?, ?)
                """, users.get(0), title, body, 0L, LocalDateTime.now(TimeUtil.ZONE), idem);
    }
}
