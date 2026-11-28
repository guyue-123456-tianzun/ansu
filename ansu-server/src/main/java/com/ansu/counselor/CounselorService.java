package com.ansu.counselor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** 辅导员视角：重点宿舍、待处理申诉、学习通过情况；只读。 */
@Service
public class CounselorService {

    private final JdbcTemplate jdbc;

    public CounselorService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> overview() {
        List<Map<String, Object>> focus = jdbc.queryForList("""
                SELECT d.room_no, d.credit_score, d.violation_count, d.lock_until,
                       (SELECT COUNT(*) FROM alert_log a
                         WHERE a.dorm_id = d.id AND a.status = 'open') AS open_alerts,
                       (SELECT COUNT(*) FROM repair_ticket r
                         WHERE r.dorm_id = d.id AND r.status IN ('open', 'accepted', 'processing')) AS open_repairs
                FROM dorm d
                WHERE d.credit_score < 80 OR d.violation_count > 0
                ORDER BY d.credit_score ASC, d.violation_count DESC
                LIMIT 12
                """);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("focus_dorms", focus.size());
        stats.put("open_alerts", count("SELECT COUNT(*) FROM alert_log WHERE status = 'open'"));
        stats.put("pending_appeals", count("SELECT COUNT(*) FROM appeal WHERE status = 'pending'"));
        stats.put("locked_dorms", count("SELECT COUNT(*) FROM dorm WHERE lock_until IS NOT NULL"));
        stats.put("learning_passed", count("""
                SELECT COUNT(*) FROM learning_record WHERE score >= 80
                """));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("stats", stats);
        data.put("focus_dorms", focus);
        return data;
    }

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }
}
