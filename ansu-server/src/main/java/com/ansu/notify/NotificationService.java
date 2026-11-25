package com.ansu.notify;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;

/** 站内通知：列表、未读数、标记已读。 */
@Service
public class NotificationService {

    private static final int MAX_LIMIT = 50;

    private final JdbcTemplate jdbc;

    public NotificationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int unreadCount(long userId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM notification WHERE user_id = ? AND read_at IS NULL",
                Integer.class, userId);
        return count == null ? 0 : count;
    }

    public Map<String, Object> list(long userId, int limit, boolean onlyUnread, Long beforeId) {
        int size = Math.max(1, Math.min(limit, MAX_LIMIT));
        StringBuilder sql = new StringBuilder("""
                SELECT id, type, title, body, ref_type, ref_id, status, read_at, created_at
                FROM notification
                WHERE user_id = ?
                """);
        List<Object> args = new ArrayList<>();
        args.add(userId);
        if (onlyUnread) {
            sql.append(" AND read_at IS NULL");
        }
        if (beforeId != null && beforeId > 0) {
            sql.append(" AND id < ?");
            args.add(beforeId);
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        args.add(size + 1);

        List<Map<String, Object>> rows = jdbc.queryForList(sql.toString(), args.toArray());
        boolean hasMore = rows.size() > size;
        if (hasMore) {
            rows = new ArrayList<>(rows.subList(0, size));
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ((Number) row.get("id")).longValue());
            item.put("type", String.valueOf(row.get("type")));
            item.put("title", String.valueOf(row.get("title")));
            item.put("body", String.valueOf(row.get("body")));
            item.put("ref_type", String.valueOf(row.get("ref_type")));
            item.put("ref_id", row.get("ref_id") == null ? null : ((Number) row.get("ref_id")).longValue());
            item.put("status", String.valueOf(row.get("status")));
            item.put("read", row.get("read_at") != null);
            item.put("read_at", TimeUtil.iso(TimeUtil.toLocal(row.get("read_at"))));
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            items.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("unread_count", unreadCount(userId));
        data.put("items", items);
        data.put("has_more", hasMore);
        data.put("next_cursor", hasMore && !items.isEmpty() ? items.get(items.size() - 1).get("id") : null);
        return data;
    }

    /** 幂等：重复标记返回同一结果。 */
    public Map<String, Object> markRead(long userId, long notificationId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT id, read_at, ref_type, ref_id FROM notification WHERE id = ? AND user_id = ?",
                notificationId, userId);
        if (rows.isEmpty()) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("""
                UPDATE notification SET read_at = COALESCE(read_at, ?)
                WHERE id = ? AND user_id = ?
                """, now, notificationId, userId);

        Map<String, Object> row = jdbc.queryForMap(
                "SELECT read_at FROM notification WHERE id = ?", notificationId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", notificationId);
        data.put("read", true);
        data.put("read_at", TimeUtil.iso(TimeUtil.toLocal(row.get("read_at"))));
        data.put("unread_count", unreadCount(userId));
        return data;
    }

    public Map<String, Object> markAllRead(long userId) {
        int updated = jdbc.update("""
                UPDATE notification SET read_at = ?
                WHERE user_id = ? AND read_at IS NULL
                """, LocalDateTime.now(TimeUtil.ZONE), userId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("updated", updated);
        data.put("unread_count", unreadCount(userId));
        return data;
    }
}
