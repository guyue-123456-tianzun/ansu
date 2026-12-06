package com.ansu.repair;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ansu.common.TimeUtil;
import com.ansu.notify.NotificationOutbox;

/**
 * 自动派单：按工单类别匹配技能，再按当前在手单量最少、最久没接单排序。
 *
 * 规则：
 * 1. 候选人是 active 的维修工（无技能标签视为全能）；
 * 2. 技能匹配 category（FIND_IN_SET）；
 * 3. 排序：在手单量 asc → 从未接单优先 → 最久没接单 → id；
 * 4. 无技能匹配时退回全部维修工，避免工单卡住；
 * 5. 只对 status='open' 的工单生效，重复调用返回 empty。
 */
@Service
public class DispatchService {

    private static final Logger log = LoggerFactory.getLogger(DispatchService.class);

    private static final String CANDIDATE_SQL = """
            SELECT u.id, u.display_name,
                   (SELECT COUNT(*) FROM repair_ticket t
                     WHERE t.assignee_id = u.id AND t.status IN ('accepted', 'processing')) AS open_load,
                   (SELECT MAX(t.accepted_at) FROM repair_ticket t WHERE t.assignee_id = u.id) AS last_at
            FROM user_account u
            WHERE u.status = 'active' AND u.role = ?
            """;

    private static final String ORDER_LIMIT = """
             ORDER BY open_load ASC, last_at IS NOT NULL, last_at ASC, u.id ASC
             LIMIT 1
            """;

    private final JdbcTemplate jdbc;
    private final NotificationOutbox outbox;

    public DispatchService(JdbcTemplate jdbc, NotificationOutbox outbox) {
        this.jdbc = jdbc;
        this.outbox = outbox;
    }

    /** 返回被派单的维修工信息；工单不存在、已非 open、或没有候选时返回 empty。 */
    @Transactional
    public Optional<Map<String, Object>> dispatch(long ticketId) {
        List<Map<String, Object>> tickets = jdbc.queryForList("""
                SELECT t.id, t.dorm_id, t.user_id, t.category, t.description, t.status, d.room_no
                FROM repair_ticket t JOIN dorm d ON d.id = t.dorm_id
                WHERE t.id = ?
                """, ticketId);
        if (tickets.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> ticket = tickets.get(0);
        if (!"open".equals(String.valueOf(ticket.get("status")))) {
            return Optional.empty();
        }
        String category = String.valueOf(ticket.get("category"));

        List<Map<String, Object>> matched = jdbc.queryForList(
                CANDIDATE_SQL + " AND (u.skills IS NULL OR u.skills = '' OR FIND_IN_SET(?, u.skills) > 0)"
                        + ORDER_LIMIT, "repair", category);
        List<Map<String, Object>> candidates = matched;
        if (candidates.isEmpty()) {
            // 技能都不匹配时退回任意维修工
            candidates = jdbc.queryForList(CANDIDATE_SQL + ORDER_LIMIT, "repair");
        }
        if (candidates.isEmpty()) {
            // 没有维修工才退回宿管，避免工单卡住
            candidates = jdbc.queryForList(CANDIDATE_SQL + ORDER_LIMIT, "manager");
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }

        Map<String, Object> assignee = candidates.get(0);
        long assigneeId = ((Number) assignee.get("id")).longValue();
        String assigneeName = String.valueOf(assignee.get("display_name"));
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);

        int updated = jdbc.update("""
                UPDATE repair_ticket
                SET status = 'accepted', assignee_id = ?, accepted_at = ?, updated_at = ?
                WHERE id = ? AND status = 'open'
                """, assigneeId, now, now, ticketId);
        if (updated == 0) {
            return Optional.empty();
        }

        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, actor_id, ts, detail_json, request_id, idempotency_key)
                VALUES ('ticket', ?, 'ticket_dispatched', 'system', ?, ?, '{}', ?, ?)
                """, ticketId, assigneeId, now, "ticket-" + ticketId + "-dispatch",
                "ticket:" + ticketId + ":dispatch:" + assigneeId);

        String room = String.valueOf(ticket.get("room_no"));
        String desc = String.valueOf(ticket.get("description"));
        outbox.enqueue(assigneeId, "repair", "新的报修工单",
                room + " 宿舍（" + categoryLabel(category) + "）：" + shorten(desc),
                "repair", ticketId, "notify:" + assigneeId + ":repair:" + ticketId + ":dispatch");

        Long studentUserId = ((Number) ticket.get("user_id")).longValue();
        outbox.enqueue(studentUserId, "repair", "报修已派单",
                assigneeName + " 已接单，会尽快上门。",
                "repair", ticketId, "notify:" + studentUserId + ":repair:" + ticketId + ":accepted");

        log.info("工单 {}（{}）自动派给 {}，当前在手 {} 单", ticketId, category, assigneeName,
                assignee.get("open_load"));
        return Optional.of(Map.of("assignee_id", assigneeId, "assignee", assigneeName,
                "load", assignee.get("open_load")));
    }

    private static String categoryLabel(String category) {
        return switch (category) {
            case "socket" -> "插座";
            case "trip" -> "跳闸";
            case "heat" -> "发热";
            default -> "其他";
        };
    }

    private static String shorten(String text) {
        return text.length() <= 40 ? text : text.substring(0, 40) + "…";
    }
}
