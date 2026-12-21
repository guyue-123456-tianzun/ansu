package com.ansu.analytics;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.ai.AiClient;
import com.ansu.common.TimeUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.annotation.PreDestroy;

/**
 * 数据分析页 AI 洞察摘要：按「窗口 + 日期」缓存到 qa_insight_cache；
 * 页面 GET 只读缓存，未命中时异步单飞生成；模型失败/无 Key/护栏不通过一律落规则模板摘要。
 */
@Service
public class InsightService {

    private static final Logger log = LoggerFactory.getLogger(InsightService.class);
    private static final int MAX_LENGTH = 200;
    private static final long STALE_PENDING_SECONDS = 60;
    private static final long MANUAL_COOLDOWN_MS = 60_000;

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final AiClient aiClient;
    private final AnalyticsService analyticsService;
    private final QaLibraryService qaLibraryService;
    private final int timeoutMs;
    private final int maxAttempts;
    private final List<String> bannedWords;

    private final ExecutorService executor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "insight-gen");
        t.setDaemon(true);
        return t;
    });
    private final Set<String> inflight = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> lastManualAttempt = new ConcurrentHashMap<>();

    public InsightService(JdbcTemplate jdbc, ObjectMapper json, AiClient aiClient,
                          AnalyticsService analyticsService, QaLibraryService qaLibraryService,
                          @Value("${ansu.ai.insight-timeout-ms:20000}") int timeoutMs,
                          @Value("${ansu.ai.insight-max-attempts-per-day:5}") int maxAttempts,
                          @Value("${ansu.ai.insight-banned-words:http,www.,script,ignore previous}") String bannedWords) {
        this.jdbc = jdbc;
        this.json = json;
        this.aiClient = aiClient;
        this.analyticsService = analyticsService;
        this.qaLibraryService = qaLibraryService;
        this.timeoutMs = timeoutMs;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.bannedWords = Arrays.stream(bannedWords.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .toList();
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    private record Snapshot(Map<String, Object> aiPayload, Map<String, Object> templateInput) {
    }

    /** 页面加载：读缓存；无缓存或 pending 超过 60 秒时触发一次异步生成。 */
    public Map<String, Object> get(int days) {
        int window = AnalyticsService.normalizeWindow(days);
        LocalDate today = LocalDate.now(TimeUtil.ZONE);
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        Map<String, Object> row = findRow(window, today);
        if (row != null && "ready".equals(row.get("status"))) {
            return view(window, today, row);
        }
        String key = key(window, today);
        boolean needTrigger = false;
        if (row == null) {
            jdbc.update("""
                    INSERT IGNORE INTO qa_insight_cache (window_days, stat_date, status, created_at, updated_at)
                    VALUES (?, ?, 'pending', ?, ?)
                    """, window, today, now, now);
            needTrigger = true;
        } else {
            LocalDateTime updatedAt = TimeUtil.toLocal(row.get("updated_at"));
            if (updatedAt == null || updatedAt.isBefore(now.minusSeconds(STALE_PENDING_SECONDS))) {
                jdbc.update("UPDATE qa_insight_cache SET status = 'pending', updated_at = ? WHERE window_days = ? AND stat_date = ?",
                        now, window, today);
                needTrigger = true;
            }
        }
        if (needTrigger && inflight.add(key)) {
            executor.submit(() -> runGenerate(window, today, false, key));
        }
        return pendingView(window, today);
    }

    /** 手动重新生成：60 秒限流 + 单飞；同时进行中返回 generating。 */
    public Map<String, Object> regenerate(int days) {
        int window = AnalyticsService.normalizeWindow(days);
        LocalDate today = LocalDate.now(TimeUtil.ZONE);
        String key = key(window, today);
        long nowMs = System.currentTimeMillis();
        Long last = lastManualAttempt.get(key);
        Map<String, Object> out = new LinkedHashMap<>();
        if (last != null && nowMs - last < MANUAL_COOLDOWN_MS) {
            long wait = (MANUAL_COOLDOWN_MS - (nowMs - last) + 999) / 1000;
            out.put("status", "throttled");
            out.put("retryAfterSeconds", (int) Math.max(1, wait));
            return out;
        }
        if (!inflight.add(key)) {
            out.put("status", "generating");
            return out;
        }
        lastManualAttempt.put(key, nowMs);
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        int updated = jdbc.update("UPDATE qa_insight_cache SET status = 'pending', updated_at = ? WHERE window_days = ? AND stat_date = ?",
                now, window, today);
        if (updated == 0) {
            jdbc.update("""
                    INSERT IGNORE INTO qa_insight_cache (window_days, stat_date, status, created_at, updated_at)
                    VALUES (?, ?, 'pending', ?, ?)
                    """, window, today, now, now);
        }
        executor.submit(() -> runGenerate(window, today, true, key));
        out.put("status", "generating");
        out.put("days", window);
        return out;
    }

    /** 简报「问答质量」段的洞察文字：优先取当日 7 天窗口缓存，否则规则模板。 */
    public String forBriefing(LocalDate date, Map<String, Object> qaRangeStats) {
        try {
            List<String> rows = jdbc.queryForList(
                    "SELECT content FROM qa_insight_cache WHERE window_days = 7 AND stat_date = ? AND status = 'ready'",
                    String.class, date);
            if (!rows.isEmpty() && rows.get(0) != null && !rows.get(0).isBlank()) {
                return rows.get(0);
            }
        } catch (Exception e) {
            log.debug("读取洞察缓存失败：{}", e.toString());
        }
        return InsightTemplate.renderRange(qaRangeStats == null ? Map.of() : qaRangeStats);
    }

    private void runGenerate(int window, LocalDate date, boolean manual, String key) {
        try {
            generate(window, date, manual);
        } catch (Exception e) {
            log.warn("AI 洞察生成失败 days={} date={}: {}", window, date, e.toString());
        } finally {
            inflight.remove(key);
        }
    }

    private void generate(int window, LocalDate date, boolean manual) {
        Snapshot snap = snapshot(window, date);
        Map<String, Object> payload = snap.aiPayload();
        int attempts = currentAttempts(window, date);
        String content;
        String genBy;
        String model = null;
        boolean tried = false;
        Map<String, String> guardInfo = new LinkedHashMap<>();
        if (attempts < maxAttempts) {
            tried = true;
            var ai = aiClient.insight(payload, timeoutMs);
            if (ai.isPresent()) {
                Set<String> allowed = InsightGuard.collectNumbers(payload);
                InsightGuard.Check check = InsightGuard.check(ai.get().text(), allowed, bannedWords, MAX_LENGTH);
                if (check.passed()) {
                    content = check.text();
                    genBy = "ai";
                    model = ai.get().model();
                    guardInfo.put("passed", "true");
                    guardInfo.put("reason", "ok");
                } else {
                    content = InsightTemplate.render(snap.templateInput());
                    genBy = "template";
                    guardInfo.put("passed", "false");
                    guardInfo.put("reason", check.reason());
                }
            } else {
                content = InsightTemplate.render(snap.templateInput());
                genBy = "template";
                guardInfo.put("passed", "false");
                guardInfo.put("reason", "ai_unavailable");
            }
        } else {
            content = InsightTemplate.render(snap.templateInput());
            genBy = "template";
            guardInfo.put("passed", "false");
            guardInfo.put("reason", "attempt_limit");
        }
        guardInfo.put("manual", String.valueOf(manual));
        String guardJson;
        try {
            guardJson = json.writeValueAsString(guardInfo);
        } catch (Exception e) {
            guardJson = "{}";
        }
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        int updated = jdbc.update("""
                UPDATE qa_insight_cache SET status = 'ready', content = ?, gen_by = ?, model = ?, guard_json = ?,
                       ai_attempts = ai_attempts + ?, generated_at = ?, updated_at = ?
                WHERE window_days = ? AND stat_date = ?
                """, content, genBy, model, guardJson, tried ? 1 : 0, now, now, window, date);
        if (updated == 0) {
            jdbc.update("""
                    INSERT INTO qa_insight_cache
                        (window_days, stat_date, status, content, gen_by, model, guard_json, ai_attempts,
                         generated_at, created_at, updated_at)
                    VALUES (?, ?, 'ready', ?, ?, ?, ?, ?, ?, ?, ?)
                    ON DUPLICATE KEY UPDATE status = 'ready', content = VALUES(content), gen_by = VALUES(gen_by),
                        model = VALUES(model), guard_json = VALUES(guard_json),
                        ai_attempts = ai_attempts + VALUES(ai_attempts),
                        generated_at = VALUES(generated_at), updated_at = VALUES(updated_at)
                    """, window, date, content, genBy, model, guardJson, tried ? 1 : 0, now, now, now);
        }
        log.info("AI 洞察已更新 days={} date={} genBy={} attempts={} manual={} guard={}",
                window, date, genBy, attempts + (tried ? 1 : 0), manual, guardInfo.get("reason"));
    }

    private Snapshot snapshot(int window, LocalDate date) {
        Map<String, Object> ov = analyticsService.overview(window);
        @SuppressWarnings("unchecked")
        Map<String, Object> qa = (Map<String, Object>) ov.get("qa");
        Map<String, Object> conf = qaLibraryService.confusion(window);
        Map<String, Object> gaps = analyticsService.knowledgeGaps(window);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("window_days", window);
        stats.put("stat_date", date.toString());
        stats.put("total", qa.get("total"));
        stats.put("hit_rate", qa.get("hit_rate"));
        stats.put("regulation_hit_rate", qa.get("regulation_hit_rate"));
        stats.put("regulation_total", qa.get("regulation_total"));
        stats.put("avg_ms", qa.get("avg_ms"));
        stats.put("p95_ms", qa.get("p95_ms"));
        @SuppressWarnings("unchecked")
        Map<String, Object> prev = qa.get("prev") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        stats.put("prev_total", prev.get("total"));
        stats.put("prev_hit_rate", prev.get("hit_rate"));
        stats.put("prev_regulation_hit_rate", prev.get("regulation_hit_rate"));
        stats.put("hit_rate_delta_pp", deltaPp(qa.get("hit_rate"), prev.get("hit_rate"), prev.get("total")));
        stats.put("regulation_hit_rate_delta_pp", deltaPp(qa.get("regulation_hit_rate"), prev.get("regulation_hit_rate"), prev.get("total")));

        Map<String, Object> sources = new LinkedHashMap<>();
        sources.put("rag", qa.get("rag"));
        sources.put("rule_cited", qa.get("rule_cited"));
        sources.put("rule_miss", qa.get("rule_miss"));
        sources.put("fallback", qa.get("fallback"));
        sources.put("llm", qa.get("chat"));
        stats.put("sources", sources);
        @SuppressWarnings("unchecked")
        Map<String, Object> fb = qa.get("feedback") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
        stats.put("up", fb.get("up"));
        stats.put("down", fb.get("down"));

        List<Map<String, Object>> topArticles = new ArrayList<>();
        if (conf.get("articles") instanceof List<?> list) {
            for (int i = 0; i < list.size() && i < 5; i++) {
                if (list.get(i) instanceof Map<?, ?> a) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("document_title", a.get("document_title"));
                    item.put("article_no", a.get("article_no"));
                    item.put("count", a.get("count"));
                    item.put("down_count", a.get("down_count"));
                    topArticles.add(item);
                }
            }
        }
        List<Map<String, Object>> gapQuestions = wrapQuestions(gaps.get("unmatched"));
        List<Map<String, Object>> oosQuestions = wrapQuestions(gaps.get("oos"));
        List<Map<String, Object>> downReasons = new ArrayList<>();
        if (gaps.get("reasons") instanceof List<?> list) {
            for (int i = 0; i < list.size() && i < 5; i++) {
                if (list.get(i) instanceof Map<?, ?> r) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("reason", r.get("reasons"));
                    item.put("count", r.get("count"));
                    downReasons.add(item);
                }
            }
        }

        Map<String, Object> aiPayload = new LinkedHashMap<>();
        aiPayload.put("days", window);
        aiPayload.put("stat_date", date.toString());
        aiPayload.put("stats", stats);
        aiPayload.put("top_articles", topArticles);
        aiPayload.put("gap_questions", gapQuestions);
        aiPayload.put("oos_questions", oosQuestions);
        aiPayload.put("down_reasons", downReasons);

        Map<String, Object> templateInput = new LinkedHashMap<>(stats);
        templateInput.put("top_articles", topArticles);
        templateInput.put("down_reasons", downReasons);
        return new Snapshot(aiPayload, templateInput);
    }

    private static List<Map<String, Object>> wrapQuestions(Object raw) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (raw instanceof List<?> list) {
            for (int i = 0; i < list.size() && i < 5; i++) {
                if (list.get(i) instanceof Map<?, ?> g) {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("question", "<student_question>" + g.get("question") + "</student_question>");
                    item.put("count", g.get("count"));
                    out.add(item);
                }
            }
        }
        return out;
    }

    private static Double deltaPp(Object cur, Object prev, Object prevTotal) {
        if (!(cur instanceof Number c) || !(prev instanceof Number p) || !(prevTotal instanceof Number t)) {
            return null;
        }
        if (t.intValue() <= 0) {
            return null;
        }
        return AnalyticsMath.round1(c.doubleValue() - p.doubleValue());
    }

    private Map<String, Object> findRow(int window, LocalDate date) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT window_days, stat_date, status, content, gen_by, model, ai_attempts, generated_at, updated_at
                FROM qa_insight_cache WHERE window_days = ? AND stat_date = ?
                """, window, date);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private int currentAttempts(int window, LocalDate date) {
        Integer value = jdbc.query("SELECT ai_attempts FROM qa_insight_cache WHERE window_days = ? AND stat_date = ?",
                rs -> rs.next() ? rs.getInt(1) : 0, window, date);
        return value == null ? 0 : value;
    }

    private Map<String, Object> view(int window, LocalDate date, Map<String, Object> row) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", window);
        out.put("statDate", date.toString());
        out.put("status", String.valueOf(row.get("status")));
        if ("ready".equals(row.get("status"))) {
            out.put("content", row.get("content"));
            out.put("genBy", row.get("gen_by"));
            out.put("model", row.get("model"));
            out.put("generatedAt", TimeUtil.iso(TimeUtil.toLocal(row.get("generated_at"))));
        }
        return out;
    }

    private Map<String, Object> pendingView(int window, LocalDate date) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", window);
        out.put("statDate", date.toString());
        out.put("status", "pending");
        return out;
    }

    private static String key(int window, LocalDate date) {
        return window + ":" + date;
    }
}