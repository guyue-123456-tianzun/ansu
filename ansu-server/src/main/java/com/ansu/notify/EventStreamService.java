package com.ansu.notify;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;

import com.ansu.common.TimeUtil;

/**
 * 站内「事件流」：读 action_log，供宿管/管理端查看全局处置动态。
 * 与个人收件箱（notification 表）互补——notification 是发给某个人的，事件流是全局的。
 */
@Service
public class EventStreamService {

    private static final int MAX_LIMIT = 50;

    private final JdbcTemplate jdbc;

    public EventStreamService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 历史报修工单未写事件日志，这里按真实创建时间幂等补齐（INSERT IGNORE + 唯一幂等键）。
     * 只补「创建」事件，不改写任何业务数据。
     */
    @PostConstruct
    public void backfillTicketEvents() {
        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, actor_id, ts, detail_json, request_id, idempotency_key)
                SELECT 'ticket', rt.id, 'ticket_created', 'student', rt.user_id, rt.created_at, '{}',
                       CONCAT('ticket-', rt.id, '-ticket_created'),
                       CONCAT('ticket:', rt.id, ':ticket_created:', rt.user_id)
                FROM repair_ticket rt
                WHERE NOT EXISTS (
                    SELECT 1 FROM action_log al
                    WHERE al.subject_type = 'ticket' AND al.subject_id = rt.id AND al.action = 'ticket_created'
                )
                """);
    }

    public Map<String, Object> list(int limit, String type, Long beforeId, Long userId) {
        ensureWatermark(userId);
        int size = Math.max(1, Math.min(limit, MAX_LIMIT));

        StringBuilder sql = new StringBuilder("""
                SELECT a.id, a.subject_type, a.subject_id, a.action, a.actor_type, a.ts,
                       (er.user_id IS NOT NULL) AS is_read,
                       COALESCE(d.room_no, ad.room_no, pd.room_no, td.room_no, ld.room_no) AS room_no,
                       al.alert_type, al.trigger_value, al.level AS alert_level,
                       rt.category AS ticket_category, rt.description AS ticket_desc
                FROM action_log a
                LEFT JOIN dorm d ON d.id = a.subject_id
                LEFT JOIN alert_log al ON al.id = a.subject_id AND a.subject_type = 'alert'
                LEFT JOIN dorm ad ON ad.id = al.dorm_id
                LEFT JOIN appeal ap ON ap.id = a.subject_id AND a.subject_type = 'appeal'
                LEFT JOIN dorm pd ON pd.id = ap.dorm_id
                LEFT JOIN repair_ticket rt ON rt.id = a.subject_id AND a.subject_type = 'ticket'
                LEFT JOIN dorm td ON td.id = rt.dorm_id
                LEFT JOIN learning_record lr ON lr.id = a.subject_id AND a.subject_type = 'learning'
                LEFT JOIN dorm ld ON ld.id = lr.dorm_id
                LEFT JOIN event_read er ON er.event_id = a.id AND er.user_id = ?
                WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();
        args.add(userId == null ? -1L : userId);

        if (type != null && !type.isBlank() && !"all".equals(type)) {
            sql.append(" AND a.subject_type = ?");
            args.add(type);
        }
        if (beforeId != null && beforeId > 0) {
            sql.append(" AND a.id < ?");
            args.add(beforeId);
        }
        sql.append(" ORDER BY a.id DESC LIMIT ?");
        args.add(size + 1);

        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        boolean hasMore = rows.size() > size;
        if (hasMore) {
            rows = new ArrayList<>(rows.subList(0, size));
        }

        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            long id = ((Number) row.get("id")).longValue();
            String subjectType = String.valueOf(row.get("subject_type"));
            String action = String.valueOf(row.get("action"));
            item.put("id", id);
            item.put("type", subjectType);
            item.put("action", action);
            item.put("title", title(subjectType, action, row));
            item.put("body", body(subjectType, action, row));
            item.put("room_no", row.get("room_no"));
            item.put("ref_id", row.get("subject_id") == null ? null : ((Number) row.get("subject_id")).longValue());
            item.put("actor_type", row.get("actor_type"));
            Object readFlag = row.get("is_read");
            boolean isRead = readFlag instanceof Number num ? num.intValue() == 1
                    : Boolean.TRUE.equals(readFlag);
            item.put("is_read", isRead);
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("ts"))));
            items.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("has_more", hasMore);
        data.put("next_cursor", hasMore && !items.isEmpty() ? items.get(items.size() - 1).get("id") : null);
        return data;
    }

    /**
     * 首次查看时建立水位：把当时已有的事件全部视为已读，
     * 避免历史记录一次性变成几百条「未读」。
     */
    private void ensureWatermark(Long userId) {
        if (userId == null) return;
        Integer n = jdbc.queryForObject(
                "SELECT COUNT(*) FROM event_read_watermark WHERE user_id = ?", Integer.class, userId);
        if (n != null && n > 0) return;
        Long maxId = jdbc.queryForObject("SELECT COALESCE(MAX(id), 0) FROM action_log", Long.class);
        long water = maxId == null ? 0 : maxId;
        jdbc.update("INSERT IGNORE INTO event_read_watermark (user_id, max_event_id) VALUES (?, ?)",
                userId, water);
        jdbc.update("""
                INSERT IGNORE INTO event_read (user_id, event_id)
                SELECT ?, id FROM action_log WHERE id <= ?
                """, userId, water);
    }

    /** 标记单条事件已读（按用户）。 */
    public void markRead(Long userId, long eventId) {
        if (userId == null) return;
        jdbc.update("""
                INSERT IGNORE INTO event_read (user_id, event_id) VALUES (?, ?)
                """, userId, eventId);
    }

    /** 标记全部事件已读（按用户）。 */
    public int markAllRead(Long userId) {
        if (userId == null) return 0;
        return jdbc.update("""
                INSERT IGNORE INTO event_read (user_id, event_id)
                SELECT ?, id FROM action_log
                """, userId);
    }

    /** 当前用户的未读事件数。 */
    public long unreadCount(Long userId) {
        if (userId == null) return 0;
        ensureWatermark(userId);
        Long n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM action_log a
                LEFT JOIN event_read er ON er.event_id = a.id AND er.user_id = ?
                WHERE er.user_id IS NULL
                """, Long.class, userId);
        return n == null ? 0 : n;
    }

    /** 事件标题：动词化、可直接展示。 */
    private String title(String subjectType, String action, Map<String, Object> row) {
        String room = row.get("room_no") == null ? "某宿舍" : row.get("room_no") + " 宿舍";
        return switch (subjectType) {
            case "alert" -> switch (action) {
                case "cut_off" -> room + " 严重违规分闸";
                case "alert_created" -> room + " 检测到异常负载";
                case "alert_notified" -> room + " 告警已通知";
                default -> room + " 告警更新";
            };
            case "appeal" -> switch (action) {
                case "appeal_submitted" -> room + " 提交申诉";
                case "appeal_reviewed" -> room + " 申诉已复核";
                default -> room + " 申诉动态";
            };
            case "dorm" -> room + " 状态变更";
            case "ticket" -> switch (action) {
                case "ticket_created" -> room + " 提交报修";
                case "ticket_dispatched" -> room + " 报修已派单";
                case "ticket_accepted" -> room + " 报修已接单";
                case "ticket_processing" -> room + " 报修处理中";
                case "ticket_done" -> room + " 报修已完成";
                case "ticket_closed" -> room + " 报修已评价";
                default -> room + " 报修动态";
            };
            case "learning" -> "learning_passed".equals(action) ? room + " 通过安全学习" : room + " 学习未通过";
            case "regulation" -> "规定库更新";
            case "quiz" -> "试卷发布";
            default -> room + " 系统动态";
        };
    }

    private String body(String subjectType, String action, Map<String, Object> row) {
        Object trigger = row.get("trigger_value");
        if ("alert".equals(subjectType) && trigger != null) {
            return "触发功率 " + trigger + " W";
        }
        if ("ticket".equals(subjectType)) {
            Object cat = row.get("ticket_category");
            Object desc = row.get("ticket_desc");
            String label = categoryLabel(cat == null ? null : String.valueOf(cat));
            String text = desc == null ? "" : String.valueOf(desc);
            if (text.length() > 40) {
                text = text.substring(0, 40) + "…";
            }
            return label + (text.isEmpty() ? "" : "：" + text);
        }
        return switch (action) {
            case "alert_created" -> "系统自动判定并生成告警";
            case "cut_off" -> "系统执行分闸处置";
            case "appeal_submitted" -> "学生发起申诉，等待复核";
            case "appeal_reviewed" -> "申诉已完成复核";
            case "learning_passed" -> "学习完成，信用分已恢复";
            case "learning_failed" -> "学习未通过，等待再次学习";
            default -> "";
        };
    }

    private String categoryLabel(String category) {
        if (category == null) {
            return "报修";
        }
        return switch (category) {
            case "socket" -> "插座";
            case "trip" -> "跳闸";
            case "heat" -> "发热";
            case "other" -> "其他";
            default -> "报修";
        };
    }
}
