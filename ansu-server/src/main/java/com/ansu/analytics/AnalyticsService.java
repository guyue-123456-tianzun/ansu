package com.ansu.analytics;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;

/** 数据分析：近 7 天问答命中率/耗时 + 各模块运营指标。 */
@Service
public class AnalyticsService {

    private static final int DEFAULT_WINDOW_DAYS = 7;
    private static final int MAX_WINDOW_DAYS = 30;

    private final JdbcTemplate jdbc;

    public AnalyticsService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Map<String, Object> overview(int days) {
        int window = days >= MAX_WINDOW_DAYS ? MAX_WINDOW_DAYS : DEFAULT_WINDOW_DAYS;
        LocalDate today = LocalDate.now(TimeUtil.ZONE);
        LocalDate from = today.minusDays(window - 1L);
        LocalDateTime start = from.atStartOfDay();

        Map<String, Object> qa = qaSection(start, from, today, window);
        Map<String, Object> ops = opsSection(start);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("window_days", window);
        data.put("qa", qa);
        data.put("ops", ops);
        return data;
    }

    private Map<String, Object> qaSection(LocalDateTime start, LocalDate from, LocalDate today, int window) {
        Map<String, Object> totals = jdbc.queryForMap("""
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN hit_source = 'rag' THEN 1 ELSE 0 END) AS rag,
                       SUM(CASE WHEN hit_source = 'fallback' THEN 1 ELSE 0 END) AS fallback,
                       SUM(CASE WHEN hit_source = 'rule' THEN 1 ELSE 0 END) AS rule_hits,
                       SUM(CASE WHEN hit_source = 'llm' THEN 1 ELSE 0 END) AS chat,
                       COALESCE(AVG(latency_ms), 0) AS avg_ms,
                       COALESCE(SUM(llm_ok), 0) AS llm
                FROM qa_log WHERE created_at >= ?
                """, start);
        int total = intOf(totals.get("total"));
        int rag = intOf(totals.get("rag"));

        List<Integer> latencies = jdbc.queryForList("""
                SELECT latency_ms FROM qa_log WHERE created_at >= ? ORDER BY latency_ms
                """, Integer.class, start);

        Map<String, Object> fb = jdbc.queryForMap("""
                SELECT COALESCE(SUM(CASE WHEN rating = 'up' THEN 1 ELSE 0 END), 0) AS up,
                       COALESCE(SUM(CASE WHEN rating = 'down' THEN 1 ELSE 0 END), 0) AS down
                FROM qa_feedback WHERE created_at >= ?
                """, start);
        Map<String, Object> feedback = new LinkedHashMap<>();
        feedback.put("up", intOf(fb.get("up")));
        feedback.put("down", intOf(fb.get("down")));

        List<Map<String, Object>> intents = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("""
                SELECT intent, COUNT(*) AS count FROM qa_log WHERE created_at >= ?
                GROUP BY intent ORDER BY count DESC
                """, start)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("intent", String.valueOf(row.get("intent")));
            item.put("count", intOf(row.get("count")));
            intents.add(item);
        }

        Map<String, Object> qa = new LinkedHashMap<>();
        qa.put("total", total);
        qa.put("rag", rag);
        qa.put("fallback", intOf(totals.get("fallback")));
        qa.put("rule", intOf(totals.get("rule_hits")));
        qa.put("chat", intOf(totals.get("chat")));
        qa.put("hit_rate", total == 0 ? 0 : round1(rag * 100.0 / total));
        qa.put("avg_ms", Math.round(((Number) totals.get("avg_ms")).doubleValue()));
        qa.put("p95_ms", percentile(latencies, 0.95));
        qa.put("llm", intOf(totals.get("llm")));
        qa.put("feedback", feedback);
        qa.put("intents", intents);
        qa.put("daily", daily(from, today, window));
        qa.put("buckets", buckets(start));
        qa.put("recent", recent());
        return qa;
    }

    /** 知识缺口：规定问题没检索到（补同义词/补规定）、域外问题（能力边界）、点踩反馈（答案质量问题）。 */
    public Map<String, Object> knowledgeGaps(int days) {
        int window = Math.max(1, Math.min(days, 30));
        LocalDateTime start = LocalDate.now(TimeUtil.ZONE).minusDays(window - 1L).atStartOfDay();

        List<Map<String, Object>> unmatched = aggregateQuestions("""
                SELECT question, COUNT(*) AS count, MAX(created_at) AS last_at
                FROM qa_log WHERE created_at >= ? AND hit_source = 'rule'
                  AND intent = 'regulation_qa'
                GROUP BY question ORDER BY count DESC, last_at DESC LIMIT 10
                """, start);
        List<Map<String, Object>> outOfScope = aggregateQuestions("""
                SELECT question, COUNT(*) AS count, MAX(created_at) AS last_at
                FROM qa_log WHERE created_at >= ? AND intent = 'oos'
                GROUP BY question ORDER BY count DESC, last_at DESC LIMIT 10
                """, start);

        List<Map<String, Object>> downvoted = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("""
                SELECT f.request_id, f.reasons, f.created_at, q.question, q.intent
                FROM qa_feedback f JOIN qa_log q ON q.id = f.qa_log_id
                WHERE f.created_at >= ? AND f.rating = 'down'
                ORDER BY f.id DESC LIMIT 20
                """, start)) {
            Map<String, Object> item = new LinkedHashMap<>();
            String question = String.valueOf(row.get("question"));
            item.put("request_id", String.valueOf(row.get("request_id")));
            item.put("question", question.length() <= 60 ? question : question.substring(0, 58) + "…");
            item.put("reasons", row.get("reasons") == null ? "" : String.valueOf(row.get("reasons")));
            item.put("intent", String.valueOf(row.get("intent")));
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            downvoted.add(item);
        }

        List<Map<String, Object>> reasons = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("""
                SELECT reasons, COUNT(*) AS count FROM qa_feedback
                WHERE created_at >= ? AND rating = 'down' AND reasons IS NOT NULL AND reasons <> ''
                GROUP BY reasons ORDER BY count DESC LIMIT 10
                """, start)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("reasons", String.valueOf(row.get("reasons")));
            item.put("count", intOf(row.get("count")));
            reasons.add(item);
        }

        Map<String, Object> fb = jdbc.queryForMap("""
                SELECT COALESCE(SUM(CASE WHEN rating = 'up' THEN 1 ELSE 0 END), 0) AS up,
                       COALESCE(SUM(CASE WHEN rating = 'down' THEN 1 ELSE 0 END), 0) AS down
                FROM qa_feedback WHERE created_at >= ?
                """, start);
        Map<String, Object> feedback = new LinkedHashMap<>();
        feedback.put("up", intOf(fb.get("up")));
        feedback.put("down", intOf(fb.get("down")));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("window_days", window);
        data.put("unmatched", unmatched);
        data.put("oos", outOfScope);
        data.put("downvoted", downvoted);
        data.put("reasons", reasons);
        data.put("feedback", feedback);
        return data;
    }

    private List<Map<String, Object>> aggregateQuestions(String sql, LocalDateTime start) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList(sql, start)) {
            Map<String, Object> item = new LinkedHashMap<>();
            String question = String.valueOf(row.get("question"));
            item.put("question", question.length() <= 60 ? question : question.substring(0, 58) + "…");
            item.put("count", intOf(row.get("count")));
            item.put("last_at", TimeUtil.iso(TimeUtil.toLocal(row.get("last_at"))));
            items.add(item);
        }
        return items;
    }

    /** 近 7 天按天聚合，缺失日期补 0，前端不用再对齐。 */
    private List<Map<String, Object>> daily(LocalDate from, LocalDate today, int window) {
        Map<String, Map<String, Object>> byDate = new LinkedHashMap<>();
        for (int i = 0; i < window; i++) {
            LocalDate day = from.plusDays(i);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", day.toString());
            item.put("total", 0);
            item.put("rag", 0);
            item.put("hit_rate", 0.0);
            byDate.put(day.toString(), item);
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT DATE(created_at) AS d, COUNT(*) AS total,
                       SUM(CASE WHEN hit_source = 'rag' THEN 1 ELSE 0 END) AS rag
                FROM qa_log WHERE created_at >= ?
                GROUP BY DATE(created_at) ORDER BY d
                """, from.atStartOfDay());
        for (Map<String, Object> row : rows) {
            String day = String.valueOf(row.get("d"));
            Map<String, Object> item = byDate.get(day);
            if (item == null) {
                continue;
            }
            int total = intOf(row.get("total"));
            int rag = intOf(row.get("rag"));
            item.put("total", total);
            item.put("rag", rag);
            item.put("hit_rate", total == 0 ? 0.0 : round1(rag * 100.0 / total));
        }
        return new ArrayList<>(byDate.values());
    }

    private List<Map<String, Object>> buckets(LocalDateTime start) {
        int[][] ranges = {{0, 2000}, {2000, 5000}, {5000, 10000}, {10000, Integer.MAX_VALUE}};
        String[] labels = {"< 2s", "2–5s", "5–10s", "> 10s"};
        List<Integer> latencies = jdbc.queryForList("""
                SELECT latency_ms FROM qa_log WHERE created_at >= ?
                """, Integer.class, start);
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < ranges.length; i++) {
            int count = 0;
            for (Integer value : latencies) {
                int ms = value == null ? 0 : value;
                if (ms >= ranges[i][0] && ms < ranges[i][1]) {
                    count++;
                }
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", labels[i]);
            item.put("count", count);
            result.add(item);
        }
        return result;
    }

    private List<Map<String, Object>> recent() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT question, hit_source, intent, latency_ms, llm_ok, created_at,
                       COALESCE(JSON_LENGTH(citations_json), 0) AS cited
                FROM qa_log ORDER BY id DESC LIMIT 15
                """);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            String question = String.valueOf(row.get("question"));
            item.put("question", question.length() <= 42 ? question : question.substring(0, 40) + "…");
            item.put("hit_source", String.valueOf(row.get("hit_source")));
            item.put("intent", row.get("intent") == null ? "" : String.valueOf(row.get("intent")));
            item.put("latency_ms", row.get("latency_ms") == null ? 0 : ((Number) row.get("latency_ms")).intValue());
            item.put("llm_ok", intOf(row.get("llm_ok")) == 1);
            item.put("cited", intOf(row.get("cited")));
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            result.add(item);
        }
        return result;
    }

    private Map<String, Object> opsSection(LocalDateTime start) {
        Map<String, Object> alerts = jdbc.queryForMap("""
                SELECT COUNT(*) AS total, SUM(CASE WHEN resolved_at IS NOT NULL THEN 1 ELSE 0 END) AS closed
                FROM alert_log WHERE created_at >= ?
                """, start);
        Map<String, Object> appeals = jdbc.queryForMap("""
                SELECT COUNT(*) AS total, SUM(CASE WHEN status = 'approved' THEN 1 ELSE 0 END) AS approved
                FROM appeal WHERE created_at >= ?
                """, start);
        int alertTotal = intOf(alerts.get("total"));
        int alertClosed = intOf(alerts.get("closed"));
        int appealTotal = intOf(appeals.get("total"));
        int appealApproved = intOf(appeals.get("approved"));

        Map<String, Object> ops = new LinkedHashMap<>();
        ops.put("alerts", alertTotal);
        ops.put("alerts_closed", alertClosed);
        ops.put("closure_rate", alertTotal == 0 ? 100.0 : round1(alertClosed * 100.0 / alertTotal));
        ops.put("appeals", appealTotal);
        ops.put("appeals_approved", appealApproved);
        ops.put("appeal_rate", appealTotal == 0 ? 0 : round1(appealApproved * 100.0 / appealTotal));
        ops.put("papers", count("SELECT COUNT(*) FROM quiz_paper"));
        ops.put("published_papers", count("SELECT COUNT(*) FROM quiz_paper WHERE status = 'published'"));
        ops.put("briefings", count("SELECT COUNT(*) FROM briefing"));
        ops.put("repairs", count("SELECT COUNT(*) FROM repair_ticket"));
        ops.put("repairs_open", count("SELECT COUNT(*) FROM repair_ticket WHERE status IN ('open','accepted','processing')"));
        return ops;
    }

    private int count(String sql) {
        Integer value = jdbc.queryForObject(sql, Integer.class);
        return value == null ? 0 : value;
    }

    private static int percentile(List<Integer> sorted, double ratio) {
        if (sorted.isEmpty()) {
            return 0;
        }
        int index = (int) Math.ceil(sorted.size() * ratio) - 1;
        index = Math.max(0, Math.min(index, sorted.size() - 1));
        return sorted.get(index);
    }

    private static int intOf(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
