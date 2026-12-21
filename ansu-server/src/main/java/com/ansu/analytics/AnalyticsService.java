package com.ansu.analytics;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;

/** 数据分析：问答质量与运营指标；口径集中在 SQL，页面只做展示。 */
@Service
public class AnalyticsService {

    private static final int MAX_WINDOW_DAYS = 30;
    private static final String REG_INTENTS = "('regulation_qa','regulation')";
    private static final String CITED = "(citations_json IS NOT NULL AND JSON_TYPE(citations_json) = 'ARRAY' AND JSON_LENGTH(citations_json) > 0)";
    private static final String[] BUCKET_LABELS = {"< 2s", "2–5s", "5–10s", "> 10s"};

    private final JdbcTemplate jdbc;
    private final double hitRateTarget;
    private final long p95TargetMs;

    public AnalyticsService(JdbcTemplate jdbc,
                            @Value("${ansu.analytics.hit-rate-target:70}") double hitRateTarget,
                            @Value("${ansu.analytics.p95-target-ms:5000}") long p95TargetMs) {
        this.jdbc = jdbc;
        this.hitRateTarget = hitRateTarget;
        this.p95TargetMs = p95TargetMs;
    }

    /** 时间窗口只支持近 7 天 / 近 30 天两档。 */
    public static int normalizeWindow(int days) {
        return days >= MAX_WINDOW_DAYS ? MAX_WINDOW_DAYS : 7;
    }

    private record Totals(int total, int rag, int ruleCited, int ruleMiss, int fallback, int llm, int llmOk,
                          int regTotal, int regHit, int regUnanswered, int latencyKnown, int latencyUnknown,
                          Long avgMs) {
    }

    public Map<String, Object> overview(int days) {
        int window = normalizeWindow(days);
        LocalDate today = LocalDate.now(TimeUtil.ZONE);
        LocalDate from = today.minusDays(window - 1L);
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();
        LocalDateTime prevStart = from.minusDays(window).atStartOfDay();

        Totals cur = totals(start, end);
        Totals prev = totals(prevStart, start);
        Integer p95 = p95(start, end);
        Integer prevP95 = p95(prevStart, start);

        Map<String, Object> qa = new LinkedHashMap<>();
        qa.put("total", cur.total());
        qa.put("rag", cur.rag());
        qa.put("rule_cited", cur.ruleCited());
        qa.put("rule_miss", cur.ruleMiss());
        qa.put("fallback", cur.fallback());
        // chat = hit_source='llm' 的条数；llm = llm_ok 成功次数（兼容旧字段语义）
        qa.put("chat", cur.llm());
        qa.put("rule", cur.ruleCited() + cur.ruleMiss());
        qa.put("hit_rate", AnalyticsMath.pct(cur.rag(), cur.total()));
        qa.put("regulation_total", cur.regTotal());
        qa.put("regulation_hit_rate", AnalyticsMath.pct(cur.regHit(), cur.regTotal()));
        qa.put("avg_ms", cur.avgMs());
        qa.put("p95_ms", p95);
        qa.put("latency_unknown", cur.latencyUnknown());
        qa.put("llm", cur.llmOk());
        qa.put("feedback", feedback(start, end));
        qa.put("intents", intents(start, end));
        qa.put("daily", daily(from, today, start, end));
        qa.put("buckets", buckets(start, end));
        qa.put("bucket_unknown", cur.latencyUnknown());

        Map<String, Object> prevMap = new LinkedHashMap<>();
        prevMap.put("total", prev.total());
        prevMap.put("hit_rate", AnalyticsMath.pct(prev.rag(), prev.total()));
        prevMap.put("regulation_hit_rate", AnalyticsMath.pct(prev.regHit(), prev.regTotal()));
        prevMap.put("avg_ms", prev.avgMs());
        prevMap.put("p95_ms", prevP95);
        qa.put("prev", prevMap);

        Map<String, Object> targets = new LinkedHashMap<>();
        targets.put("hit_rate_target", hitRateTarget);
        targets.put("p95_target_ms", p95TargetMs);
        qa.put("targets", targets);
        qa.put("recent", recent());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("window_days", window);
        data.put("qa", qa);
        data.put("ops", opsSection(start, end));
        return data;
    }

    /** 知识缺口：规定问题未命中（无引用）、域外问题、点踩反馈；可补同义词/补规定/补模板。 */
    public Map<String, Object> knowledgeGaps(int days) {
        int window = normalizeWindow(days);
        LocalDate today = LocalDate.now(TimeUtil.ZONE);
        LocalDateTime start = today.minusDays(window - 1L).atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();

        String unmatchedCond = "hit_source = 'rule' AND intent IN " + REG_INTENTS + " AND NOT " + CITED;
        List<Map<String, Object>> unmatched = aggregateQuestions(unmatchedCond, start, end);
        List<Map<String, Object>> outOfScope = aggregateQuestions("intent = 'oos'", start, end);

        List<Map<String, Object>> downvoted = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("""
                SELECT f.request_id, f.reasons, f.created_at, q.question, q.intent
                FROM qa_feedback f JOIN qa_log q ON q.id = f.qa_log_id
                WHERE f.created_at >= ? AND f.created_at < ? AND f.rating = 'down'
                ORDER BY f.id DESC LIMIT 20
                """, start, end)) {
            String question = String.valueOf(row.get("question"));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("request_id", String.valueOf(row.get("request_id")));
            item.put("question", truncate(question, 60));
            item.put("match_key", question);
            item.put("reasons", row.get("reasons") == null ? "" : String.valueOf(row.get("reasons")));
            item.put("intent", String.valueOf(row.get("intent")));
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            downvoted.add(item);
        }

        List<Map<String, Object>> reasons = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("""
                SELECT reasons, COUNT(*) AS count FROM qa_feedback
                WHERE created_at >= ? AND created_at < ? AND rating = 'down' AND reasons IS NOT NULL AND reasons <> ''
                GROUP BY reasons ORDER BY count DESC LIMIT 10
                """, start, end)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("reasons", String.valueOf(row.get("reasons")));
            item.put("count", intOf(row.get("count")));
            reasons.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("window_days", window);
        data.put("unmatched", unmatched);
        data.put("oos", outOfScope);
        data.put("downvoted", downvoted);
        data.put("reasons", reasons);
        data.put("feedback", feedback(start, end));
        return data;
    }

    /** 任意区间问答统计（简报用）：同一套口径，无环比、无按天。 */
    public Map<String, Object> qaForRange(LocalDateTime start, LocalDateTime end) {
        Totals t = totals(start, end);
        Map<String, Object> fb = feedback(start, end);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", t.total());
        out.put("hit_rate", AnalyticsMath.pct(t.rag(), t.total()));
        out.put("regulation_hit_rate", AnalyticsMath.pct(t.regHit(), t.regTotal()));
        out.put("rag", t.rag());
        out.put("rule_cited", t.ruleCited());
        out.put("rule_miss", t.ruleMiss());
        out.put("fallback", t.fallback());
        out.put("llm", t.llm());
        out.put("up", fb.get("up"));
        out.put("down", fb.get("down"));
        out.put("top_gap", topCitedArticle(start, end));
        out.put("top_reason", topDownReason(start, end));
        return out;
    }

    private List<Map<String, Object>> aggregateQuestions(String condition, LocalDateTime start, LocalDateTime end) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("""
                SELECT question, COUNT(*) AS count, MAX(created_at) AS last_at
                FROM qa_log WHERE created_at >= ? AND created_at < ? AND %s
                GROUP BY question ORDER BY count DESC, last_at DESC LIMIT 10
                """.formatted(condition), start, end)) {
            String question = String.valueOf(row.get("question"));
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("question", truncate(question, 60));
            item.put("match_key", question);
            item.put("count", intOf(row.get("count")));
            item.put("last_at", TimeUtil.iso(TimeUtil.toLocal(row.get("last_at"))));
            items.add(item);
        }
        return items;
    }

    private Totals totals(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT COUNT(*) AS total,
                       COALESCE(SUM(CASE WHEN hit_source = 'rag' THEN 1 ELSE 0 END), 0) AS rag,
                       COALESCE(SUM(CASE WHEN hit_source = 'rule' AND %s THEN 1 ELSE 0 END), 0) AS rule_cited,
                       COALESCE(SUM(CASE WHEN hit_source = 'rule' AND NOT %s THEN 1 ELSE 0 END), 0) AS rule_miss,
                       COALESCE(SUM(CASE WHEN hit_source = 'fallback' THEN 1 ELSE 0 END), 0) AS fallback,
                       COALESCE(SUM(CASE WHEN hit_source = 'llm' THEN 1 ELSE 0 END), 0) AS llm,
                       COALESCE(SUM(llm_ok), 0) AS llm_ok,
                       COALESCE(SUM(CASE WHEN intent IN %s THEN 1 ELSE 0 END), 0) AS reg_total,
                       COALESCE(SUM(CASE WHEN intent IN %s AND (hit_source = 'rag' OR (hit_source = 'rule' AND %s)) THEN 1 ELSE 0 END), 0) AS reg_hit,
                       COALESCE(SUM(CASE WHEN intent IN %s AND hit_source = 'rule' AND NOT %s THEN 1 ELSE 0 END), 0) AS reg_unanswered,
                       COUNT(latency_ms) AS latency_known,
                       COUNT(*) - COUNT(latency_ms) AS latency_unknown,
                       AVG(latency_ms) AS avg_ms
                FROM qa_log WHERE created_at >= ? AND created_at < ?
                """.formatted(CITED, CITED, REG_INTENTS, REG_INTENTS, CITED, REG_INTENTS, CITED), start, end);
        int known = intOf(row.get("latency_known"));
        Long avg = null;
        Object avgRaw = row.get("avg_ms");
        if (known > 0 && avgRaw instanceof Number n) {
            avg = Math.round(n.doubleValue());
        }
        return new Totals(intOf(row.get("total")), intOf(row.get("rag")), intOf(row.get("rule_cited")),
                intOf(row.get("rule_miss")), intOf(row.get("fallback")), intOf(row.get("llm")),
                intOf(row.get("llm_ok")), intOf(row.get("reg_total")), intOf(row.get("reg_hit")),
                intOf(row.get("reg_unanswered")), known, intOf(row.get("latency_unknown")), avg);
    }

    private Integer p95(LocalDateTime start, LocalDateTime end) {
        List<Integer> values = jdbc.queryForList("""
                SELECT latency_ms FROM (
                    SELECT latency_ms, ROW_NUMBER() OVER (ORDER BY latency_ms) AS rn, COUNT(*) OVER () AS n
                    FROM qa_log WHERE created_at >= ? AND created_at < ? AND latency_ms IS NOT NULL
                ) t WHERE rn = GREATEST(1, CEIL(n * 0.95))
                """, Integer.class, start, end);
        return values.isEmpty() ? null : values.get(0);
    }

    private Map<String, Object> feedback(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> fb = jdbc.queryForMap("""
                SELECT COALESCE(SUM(CASE WHEN rating = 'up' THEN 1 ELSE 0 END), 0) AS up,
                       COALESCE(SUM(CASE WHEN rating = 'down' THEN 1 ELSE 0 END), 0) AS down
                FROM qa_feedback WHERE created_at >= ? AND created_at < ?
                """, start, end);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("up", intOf(fb.get("up")));
        out.put("down", intOf(fb.get("down")));
        return out;
    }

    private List<Map<String, Object>> intents(LocalDateTime start, LocalDateTime end) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : jdbc.queryForList("""
                SELECT CASE WHEN intent IN ('regulation_qa','regulation') THEN 'regulation_qa' ELSE intent END AS intent_key,
                       COUNT(*) AS count
                FROM qa_log WHERE created_at >= ? AND created_at < ?
                GROUP BY CASE WHEN intent IN ('regulation_qa','regulation') THEN 'regulation_qa' ELSE intent END
                ORDER BY count DESC, intent_key
                """, start, end)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("intent", String.valueOf(row.get("intent_key")));
            item.put("count", intOf(row.get("count")));
            items.add(item);
        }
        return items;
    }

    /** 按天聚合，缺失日期补 0；当日无提问时比率为 null（折线断开）。 */
    private List<Map<String, Object>> daily(LocalDate from, LocalDate today, LocalDateTime start, LocalDateTime end) {
        Map<String, Map<String, Object>> byDate = new LinkedHashMap<>();
        for (LocalDate day = from; !day.isAfter(today); day = day.plusDays(1)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", day.toString());
            item.put("total", 0);
            item.put("rag", 0);
            item.put("hit_rate", null);
            item.put("regulation_hit_rate", null);
            byDate.put(day.toString(), item);
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT DATE(created_at) AS d, COUNT(*) AS total,
                       COALESCE(SUM(CASE WHEN hit_source = 'rag' THEN 1 ELSE 0 END), 0) AS rag,
                       COALESCE(SUM(CASE WHEN intent IN %s THEN 1 ELSE 0 END), 0) AS reg_total,
                       COALESCE(SUM(CASE WHEN intent IN %s AND (hit_source = 'rag' OR (hit_source = 'rule' AND %s)) THEN 1 ELSE 0 END), 0) AS reg_hit
                FROM qa_log WHERE created_at >= ? AND created_at < ?
                GROUP BY DATE(created_at) ORDER BY d
                """.formatted(REG_INTENTS, REG_INTENTS, CITED), start, end);
        for (Map<String, Object> row : rows) {
            String day = String.valueOf(row.get("d"));
            Map<String, Object> item = byDate.get(day);
            if (item == null) {
                continue;
            }
            int total = intOf(row.get("total"));
            int rag = intOf(row.get("rag"));
            int regTotal = intOf(row.get("reg_total"));
            item.put("total", total);
            item.put("rag", rag);
            item.put("hit_rate", AnalyticsMath.pct(rag, total));
            item.put("regulation_hit_rate", AnalyticsMath.pct(intOf(row.get("reg_hit")), regTotal));
        }
        return new ArrayList<>(byDate.values());
    }

    /** 耗时四档，仅统计非 NULL；NULL 由 bucket_unknown 单独给出。 */
    private List<Map<String, Object>> buckets(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> row = jdbc.queryForMap("""
                SELECT COALESCE(SUM(CASE WHEN latency_ms IS NOT NULL AND latency_ms < 2000 THEN 1 ELSE 0 END), 0) AS b0,
                       COALESCE(SUM(CASE WHEN latency_ms >= 2000 AND latency_ms < 5000 THEN 1 ELSE 0 END), 0) AS b1,
                       COALESCE(SUM(CASE WHEN latency_ms >= 5000 AND latency_ms < 10000 THEN 1 ELSE 0 END), 0) AS b2,
                       COALESCE(SUM(CASE WHEN latency_ms >= 10000 THEN 1 ELSE 0 END), 0) AS b3
                FROM qa_log WHERE created_at >= ? AND created_at < ?
                """, start, end);
        List<Map<String, Object>> result = new ArrayList<>();
        for (int i = 0; i < BUCKET_LABELS.length; i++) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("label", BUCKET_LABELS[i]);
            item.put("count", intOf(row.get("b" + i)));
            result.add(item);
        }
        return result;
    }

    private Map<String, Object> topCitedArticle(LocalDateTime start, LocalDateTime end) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT COALESCE(jt.doc_title, '未命名规定') AS document_title, COALESCE(jt.article_no, '') AS article_no,
                       COUNT(*) AS count
                FROM qa_log q
                JOIN JSON_TABLE(CASE WHEN JSON_TYPE(q.citations_json) = 'ARRAY' THEN q.citations_json ELSE JSON_ARRAY() END, '$[*]'
                     COLUMNS (doc_title VARCHAR(200) PATH '$.document_title', article_no VARCHAR(64) PATH '$.article_no')) jt
                WHERE q.created_at >= ? AND q.created_at < ?
                GROUP BY document_title, article_no ORDER BY count DESC, document_title LIMIT 1
                """, start, end);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> r = rows.get(0);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("document_title", String.valueOf(r.get("document_title")));
        item.put("article_no", String.valueOf(r.get("article_no")));
        item.put("count", intOf(r.get("count")));
        return item;
    }

    private Map<String, Object> topDownReason(LocalDateTime start, LocalDateTime end) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT reasons, COUNT(*) AS count FROM qa_feedback
                WHERE created_at >= ? AND created_at < ? AND rating = 'down' AND reasons IS NOT NULL AND reasons <> ''
                GROUP BY reasons ORDER BY count DESC LIMIT 1
                """, start, end);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> r = rows.get(0);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("reasons", String.valueOf(r.get("reasons")));
        item.put("count", intOf(r.get("count")));
        return item;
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
            item.put("question", truncate(question, 42));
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

    private Map<String, Object> opsSection(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> alerts = jdbc.queryForMap("""
                SELECT COUNT(*) AS total, COALESCE(SUM(CASE WHEN resolved_at IS NOT NULL THEN 1 ELSE 0 END), 0) AS closed
                FROM alert_log WHERE created_at >= ? AND created_at < ?
                """, start, end);
        Map<String, Object> appeals = jdbc.queryForMap("""
                SELECT COUNT(*) AS total, COALESCE(SUM(CASE WHEN status = 'approved' THEN 1 ELSE 0 END), 0) AS approved
                FROM appeal WHERE created_at >= ? AND created_at < ?
                """, start, end);
        int alertTotal = intOf(alerts.get("total"));
        int alertClosed = intOf(alerts.get("closed"));
        int appealTotal = intOf(appeals.get("total"));
        int appealApproved = intOf(appeals.get("approved"));

        Map<String, Object> ops = new LinkedHashMap<>();
        ops.put("alerts", alertTotal);
        ops.put("alerts_closed", alertClosed);
        ops.put("closure_rate", alertTotal == 0 ? null : AnalyticsMath.round1(alertClosed * 100.0 / alertTotal));
        ops.put("appeals", appealTotal);
        ops.put("appeals_approved", appealApproved);
        ops.put("appeal_rate", appealTotal == 0 ? 0 : AnalyticsMath.round1(appealApproved * 100.0 / appealTotal));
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

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 2) + "…";
    }

    private static int intOf(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }
}