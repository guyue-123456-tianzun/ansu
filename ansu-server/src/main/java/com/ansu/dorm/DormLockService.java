package com.ansu.dorm;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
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
import com.ansu.notify.NotificationOutbox;
import com.ansu.safety.ThresholdService;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 寝室锁定与违规计分。
 *
 * 规则（thresholds.yaml / 02-补充规格 §3.1）：
 * - 滚动 24h 内第 1/2/≥3 次违规分别扣 8/12/20 分；
 * - 第 3 次起锁定 lock_hours 小时，锁定中学习不能解锁，只有管理员能解锁；
 * - 锁定到期自动恢复；锁定中的普通功率违规只记录，不判、不分闸、不扣分。
 */
@Service
public class DormLockService {

    private static final DateTimeFormatter IDEM_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ThresholdService thresholds;
    private final NotificationOutbox outbox;

    public DormLockService(JdbcTemplate jdbc, ObjectMapper json, ThresholdService thresholds,
                           NotificationOutbox outbox) {
        this.jdbc = jdbc;
        this.json = json;
        this.thresholds = thresholds;
        this.outbox = outbox;
    }

    public record ViolationResult(int seq, int delta, int creditAfter, boolean locked,
                                  LocalDateTime lockUntil, String status) {
    }

    /** 滚动 24 小时窗口内已计分的违规次数（不含本次）。 */
    public int recentViolations(long dormId, LocalDateTime now) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM credit_ledger
                WHERE dorm_id = ? AND reason = 'violation' AND created_at >= ?
                """, Integer.class, dormId, now.minusHours(24));
        return count == null ? 0 : count;
    }

    public int penaltyFor(int seq) {
        return switch (Math.min(Math.max(seq, 1), 3)) {
            case 1 -> thresholds.intValue("credit.violation_delta[0]", -8);
            case 2 -> thresholds.intValue("credit.violation_delta[1]", -12);
            default -> thresholds.intValue("credit.violation_delta[2]", -20);
        };
    }

    /**
     * 警告区：只扣分、记违规，不断电；若扣完信用分低于阈值，则升级为分闸整改。
     */
    @Transactional
    public ViolationResult applyWarning(long dormId, long alertId, LocalDateTime now) {
        int seq = recentViolations(dormId, now) + 1;
        int delta = thresholds.intValue("credit.warning_delta", -5);
        Integer before = jdbc.queryForObject(
                "SELECT credit_score FROM dorm WHERE id = ?", Integer.class, dormId);
        int creditBefore = before == null ? 100 : before;
        int creditAfter = Math.max(0, Math.min(100, creditBefore + delta));
        int floor = thresholds.intValue("resistive.credit_restore_w", 60);
        boolean low = creditAfter < floor;
        String status = low ? "cut_off" : "warned";
        String restoreMode = "learning";

        jdbc.update("""
                UPDATE dorm
                SET status = ?, credit_score = ?, violation_count = violation_count + 1,
                    last_violation_at = ?, restore_mode = ?, active_alert_id = ?, updated_at = ?
                WHERE id = ?
                """, status, creditAfter, now, restoreMode, alertId, now, dormId);

        jdbc.update("""
                INSERT IGNORE INTO credit_ledger
                (dorm_id, delta, reason, ref_type, ref_id, balance_after, idempotency_key)
                VALUES (?, ?, 'violation', 'alert', ?, ?, ?)
                """, dormId, delta, alertId, creditAfter, "warning:" + alertId);

        String room = roomNo(dormId);
        if (low) {
            jdbc.update("UPDATE alert_log SET tier = 'minor' WHERE id = ?", alertId);
            notifyStudents(dormId, "信用分低于 60，已分闸", String.format(
                    "%s 宿舍信用分降至 %d 分，本次警告已升级为分闸。完成安全学习或申诉后才能恢复用电。",
                    room, creditAfter), "alert", alertId, "notify:minor:" + alertId);
            notifyAdmins("低信用分分闸", String.format(
                    "%s 宿舍信用分 %d，已分闸并进入整改，需学习或申诉恢复。",
                    room, creditAfter), dormId, "notify:minor:admin:" + alertId);
        } else {
            jdbc.update("UPDATE alert_log SET tier = 'warning' WHERE id = ?", alertId);
            notifyStudents(dormId, "用电警告", String.format(
                    "%s 宿舍检测到警告区阻性负载，本次扣 %d 分，未分闸；请完成安全学习。",
                    room, delta), "alert", alertId, "notify:warning:" + alertId);
        }
        return new ViolationResult(seq, delta, creditAfter, false, null, status);
    }

    /**
     * 严重违规：立即分闸、重扣，恢复方式标记为 learning，自动恢复任务会跳过。
     */
    @Transactional
    public ViolationResult applySevere(long dormId, long alertId, LocalDateTime now) {
        int seq = recentViolations(dormId, now) + 1;
        int delta = thresholds.intValue("credit.severe_delta", -30);
        Integer before = jdbc.queryForObject(
                "SELECT credit_score FROM dorm WHERE id = ?", Integer.class, dormId);
        int creditBefore = before == null ? 100 : before;
        int creditAfter = Math.max(0, Math.min(100, creditBefore + delta));

        jdbc.update("""
                UPDATE dorm
                SET status = 'cut_off', credit_score = ?, violation_count = violation_count + 1,
                    last_violation_at = ?, restore_mode = 'learning', active_alert_id = ?,
                    lock_until = NULL, updated_at = ?
                WHERE id = ?
                """, creditAfter, now, alertId, now, dormId);

        jdbc.update("""
                INSERT IGNORE INTO credit_ledger
                (dorm_id, delta, reason, ref_type, ref_id, balance_after, idempotency_key)
                VALUES (?, ?, 'violation', 'alert', ?, ?, ?)
                """, dormId, delta, alertId, creditAfter, "violation:" + alertId);

        jdbc.update("UPDATE alert_log SET tier = 'severe', status = 'resolved', resolved_at = ? WHERE id = ?",
                now, alertId);
        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, ts, detail_json, request_id, idempotency_key)
                VALUES ('alert', ?, 'cut_off', 'system', ?, '{}', ?, ?)
                """, alertId, now, "cut-" + alertId, "cut:" + alertId);

        String room = roomNo(dormId);
        notifyStudents(dormId, "严重违规，已分闸", String.format(
                "%s 宿舍检测到严重阻性负载，已立即分闸并扣 %d 分。完成安全学习或申诉后才能恢复用电。",
                room, Math.abs(delta)), "alert", alertId, "notify:severe:" + alertId);
        notifyAdmins("严重违规分闸", String.format(
                "%s 宿舍严重违规，已分闸，信用分 %d，需学习/申诉恢复。",
                room, creditAfter), dormId, "notify:severe:admin:" + alertId);
        return new ViolationResult(seq, delta, creditAfter, false, null, "cut_off");
    }

    /**
     * 分闸后计分：按 24h 窗口第几次违规扣分，第 3 次起转 locked 并写 lock_until。
     */
    @Transactional
    public ViolationResult applyViolation(long dormId, long alertId, LocalDateTime now) {
        int seq = recentViolations(dormId, now) + 1;
        int delta = penaltyFor(seq);
        int lockAfter = thresholds.intValue("resistive.lock_after", 3);

        Integer before = jdbc.queryForObject(
                "SELECT credit_score FROM dorm WHERE id = ?", Integer.class, dormId);
        int creditBefore = before == null ? 100 : before;
        int creditAfter = Math.max(0, Math.min(100, creditBefore + delta));

        boolean locked = seq >= lockAfter;
        LocalDateTime lockUntil = locked
                ? now.plusHours(thresholds.intValue("resistive.lock_hours", 3))
                : null;

        jdbc.update("""
                UPDATE dorm
                SET status = ?, violation_count = violation_count + 1, last_violation_at = ?,
                    credit_score = ?, lock_until = ?, updated_at = ?
                WHERE id = ?
                """, locked ? "locked" : "cut_off", now, creditAfter, lockUntil, now, dormId);

        jdbc.update("""
                INSERT IGNORE INTO credit_ledger
                (dorm_id, delta, reason, ref_type, ref_id, balance_after, idempotency_key)
                VALUES (?, ?, 'violation', 'alert', ?, ?, ?)
                """, dormId, delta, alertId, creditAfter, "violation:" + alertId);

        if (locked) {
            markLocked(dormId, alertId, seq, lockUntil, now);
        }
        return new ViolationResult(seq, delta, creditAfter, locked, lockUntil,
                locked ? "locked" : "cut_off");
    }

    private void markLocked(long dormId, long alertId, int seq, LocalDateTime lockUntil, LocalDateTime now) {
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("seq", seq);
        detail.put("lock_until", TimeUtil.iso(lockUntil));
        detail.put("alert_id", alertId);
        String detailJson;
        try {
            detailJson = json.writeValueAsString(detail);
        } catch (Exception e) {
            detailJson = "{}";
        }

        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, ts, detail_json, request_id, idempotency_key)
                VALUES ('dorm', ?, 'dorm_locked', 'system', ?, ?, ?, ?)
                """, dormId, now, detailJson, "lock-" + dormId,
                "dorm_lock:" + dormId + ":" + alertId);

        String room = roomNo(dormId);
        String until = lockUntil.format(DateTimeFormatter.ofPattern("MM-dd HH:mm"));
        notifyStudents(dormId, "宿舍已锁定", String.format(
                "%s 宿舍 24 小时内第 %d 次违规，已锁定至 %s。学习不能解锁，请联系管理员处理。",
                room, seq, until), "alert", alertId, "notify:lock:" + alertId);
        notifyAdmins("宿舍锁定待处理", String.format(
                "%s 宿舍 24 小时内第 %d 次违规，已锁定至 %s，需管理员解锁或等待到期。",
                room, seq, until), dormId, "notify:lock:admin:" + alertId);
    }

    /** 到期自动解锁，由定时任务每 5 秒扫一次。 */
    @Transactional
    public void expireLocks(LocalDateTime now) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, lock_until FROM dorm
                WHERE status = 'locked' AND lock_until IS NOT NULL AND lock_until <= ?
                """, now);
        for (Map<String, Object> row : rows) {
            long dormId = ((Number) row.get("id")).longValue();
            LocalDateTime lockUntil = TimeUtil.toLocal(row.get("lock_until"));
            int updated = jdbc.update("""
                    UPDATE dorm SET status = 'normal', lock_until = NULL, updated_at = ?
                    WHERE id = ? AND status = 'locked'
                    """, now, dormId);
            if (updated == 0) {
                continue;
            }
            String key = "lock_expire:" + dormId + ":" + lockUntil.format(IDEM_TIME);
            jdbc.update("""
                    INSERT IGNORE INTO action_log
                    (subject_type, subject_id, action, actor_type, ts, detail_json, request_id, idempotency_key)
                    VALUES ('dorm', ?, 'lock_expired', 'system', ?, '{}', ?, ?)
                    """, dormId, now, "expire-" + dormId, key);
            notifyStudents(dormId, "锁定已到期", "锁定时间已到，宿舍用电已自动恢复。请避免再次违规。",
                    "system", dormId, key + ":notify");
        }
    }

    /** 管理员解锁：仅 admin 角色，必须写明原因。 */
    @Transactional
    public Map<String, Object> unlock(long dormId, UserPrincipal admin, String reason) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, room_no, status, lock_until FROM dorm WHERE id = ?", dormId);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "寝室不存在");
        }
        Map<String, Object> dorm = rows.get(0);
        if (!"locked".equals(String.valueOf(dorm.get("status")))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "当前寝室不是锁定状态");
        }

        String note = reason == null ? "" : reason.trim();
        if (note.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "解锁原因过长（最多 200 字）");
        }

        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("""
                UPDATE dorm SET status = 'normal', lock_until = NULL, restore_mode = NULL, updated_at = ?
                WHERE id = ? AND status = 'locked'
                """, now, dormId);

        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("reason", note);
        String detailJson;
        try {
            detailJson = json.writeValueAsString(detail);
        } catch (Exception e) {
            detailJson = "{}";
        }
        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, actor_id, ts, detail_json, request_id, idempotency_key)
                VALUES ('dorm', ?, 'admin_unlock', 'admin', ?, ?, ?, ?, ?)
                """, dormId, admin.id(), now, detailJson, "unlock-" + dormId,
                "admin_unlock:" + dormId + ":" + now.format(IDEM_TIME));

        notifyStudents(dormId, "宿舍已解锁", String.format(
                "%s 宿舍已由管理员解锁，用电已恢复。%s",
                String.valueOf(dorm.get("room_no")),
                note.isBlank() ? "" : "说明：" + note), "system", dormId,
                "notify:unlock:" + dormId + ":" + now.format(IDEM_TIME));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dorm_id", dormId);
        data.put("status", "normal");
        data.put("unlocked_at", TimeUtil.iso(now));
        data.put("unlocked_by", admin.displayName());
        data.put("reason", note);
        return data;
    }

    private String roomNo(long dormId) {
        List<String> rooms = jdbc.query("SELECT room_no FROM dorm WHERE id = ?",
                (rs, rowNum) -> rs.getString(1), dormId);
        return rooms.isEmpty() ? String.valueOf(dormId) : rooms.get(0);
    }

    private void notifyStudents(long dormId, String title, String body,
                                String refType, long refId, String idemPrefix) {
        List<Long> users = jdbc.query("""
                SELECT id FROM user_account
                WHERE dorm_id = ? AND role = 'student' AND status = 'active' ORDER BY id LIMIT 1
                """, (rs, rowNum) -> rs.getLong(1), dormId);
        for (Long userId : users) {
            outbox.enqueue(userId, "system", title, body, refType, refId, idemPrefix + ":" + userId);
        }
    }

    private void notifyAdmins(String title, String body, long dormId, String idemPrefix) {
        List<Long> admins = jdbc.query("""
                SELECT id FROM user_account
                WHERE role = 'admin' AND status = 'active' ORDER BY id
                """, (rs, rowNum) -> rs.getLong(1));
        for (Long adminId : admins) {
            outbox.enqueue(adminId, "system", title, body, "dorm", dormId, idemPrefix + ":" + adminId);
        }
    }
}
