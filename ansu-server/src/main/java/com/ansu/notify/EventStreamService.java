package com.ansu.notify;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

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

    public Map<String, Object> list(int limit, String type, Long beforeId) {
        int size = Math.max(1, Math.min(limit, MAX_LIMIT));

        StringBuilder sql = new StringBuilder("""
                SELECT a.id, a.subject_type, a.subject_id, a.action, a.actor_type, a.ts,
                       COALESCE(d.room_no, ad.room_no) AS room_no,
                       al.alert_type, al.trigger_value, al.level AS alert_level
                FROM action_log a
                LEFT JOIN dorm d ON d.id = a.subject_id
                LEFT JOIN alert_log al ON al.id = a.subject_id AND a.subject_type = 'alert'
                LEFT JOIN dorm ad ON ad.id = al.dorm_id
                WHERE 1 = 1
                """);
        List<Object> args = new ArrayList<>();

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
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("ts"))));
            items.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        data.put("has_more", hasMore);
        data.put("next_cursor", hasMore && !items.isEmpty() ? items.get(items.size() - 1).get("id") : null);
        return data;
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
            case "ticket" -> room + " 报修工单动态";
            case "learning" -> room + " 完成安全学习";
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
        return switch (action) {
            case "alert_created" -> "系统自动判定并生成告警";
            case "cut_off" -> "系统执行分闸处置";
            case "appeal_submitted" -> "学生发起申诉，等待复核";
            default -> "";
        };
    }
}
