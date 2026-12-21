package com.ansu.analytics;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ansu.common.TimeUtil;

/**
 * 提问总库：完整问答记录的检索与分页；
 * 高频疑问分析：按引用条款聚合，找出学生反复追问的规定。
 */
@Service
public class QaLibraryService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public QaLibraryService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** 分页查询所有提问，支持关键词、来源与引用条款过滤。 */
    public Map<String, Object> library(String keyword, String source, String article, int page, int size) {
        int p = Math.max(1, page);
        int s = Math.min(100, Math.max(5, size));
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            where.append(" AND (q.question LIKE ? OR q.answer LIKE ?)");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        if (source != null && !source.isBlank() && List.of("rag", "fallback", "rule", "llm").contains(source)) {
            where.append(" AND q.hit_source = ?");
            args.add(source);
        }
        if (article != null && !article.isBlank()) {
            // 引用条款过滤：在 citations_json 中匹配条号或文档名
            where.append(" AND (q.citations_json LIKE ? OR q.answer LIKE ?)");
            String like = "%" + article.trim() + "%";
            args.add(like);
            args.add(like);
        }
        String from = " FROM qa_log q LEFT JOIN user_account u ON q.user_id = u.id" + where;
        Integer total = jdbc.queryForObject("SELECT COUNT(*)" + from, Integer.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(s);
        pageArgs.add((long) (p - 1) * s);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT q.id, q.question, q.answer, q.hit_source, q.intent, q.citations_json,
                       q.latency_ms, q.llm_ok, u.display_name AS asker, q.created_at
                """ + from + """
                 ORDER BY q.id DESC LIMIT ? OFFSET ?
                """, pageArgs.toArray());

        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.get("id"));
            item.put("question", row.get("question"));
            item.put("answer", row.get("answer"));
            item.put("hit_source", row.get("hit_source"));
            item.put("intent", row.get("intent") == null ? "regulation" : row.get("intent"));
            item.put("latency_ms", row.get("latency_ms") == null ? 0 : ((Number) row.get("latency_ms")).intValue());
            item.put("llm_ok", ((Number) row.get("llm_ok")).intValue() == 1);
            item.put("asker", row.get("asker") == null ? "学生" : row.get("asker"));
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            item.put("citations", parseCitations(row.get("citations_json")));
            items.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", total == null ? 0 : total);
        data.put("page", p);
        data.put("size", s);
        data.put("items", items);
        return data;
    }

    /** 高频疑问：按条款引用次数聚合，同时统计重复提问与未命中问题。 */
    public Map<String, Object> confusion(int days) {
        int window = days >= 30 ? 30 : Math.max(1, days);
        LocalDate from = LocalDate.now(TimeUtil.ZONE).minusDays(window - 1L);
        LocalDateTime start = from.atStartOfDay();
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT question, hit_source, intent, citations_json FROM qa_log WHERE created_at >= ?
                """, start);

        Map<String, Map<String, Object>> articles = new LinkedHashMap<>();
        Map<String, Integer> repeats = new LinkedHashMap<>();
        int unanswered = 0;
        for (Map<String, Object> row : rows) {
            String question = String.valueOf(row.get("question"));
            repeats.merge(question, 1, Integer::sum);
            String source = String.valueOf(row.get("hit_source"));
            String intent = row.get("intent") == null ? "" : String.valueOf(row.get("intent"));
            // 只有「规定类问题 + 规则兜底」才算未命中；能力自述、域外拒答等模板回答不计入
            if ("rule".equals(source) && ("regulation_qa".equals(intent) || "regulation".equals(intent))) {
                unanswered++;
            }
            for (Map<String, Object> cite : parseCitations(row.get("citations_json"))) {
                String title = String.valueOf(cite.getOrDefault("document_title", "未命名规定"));
                String article = cite.get("article_no") == null ? "" : String.valueOf(cite.get("article_no"));
                String key = title + "|" + article;
                Map<String, Object> agg = articles.computeIfAbsent(key, k -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("document_title", title);
                    m.put("article_no", article);
                    m.put("count", 0);
                    m.put("sample", question);
                    m.put("sources", new LinkedHashMap<String, Integer>());
                    return m;
                });
                agg.put("count", ((Number) agg.get("count")).intValue() + 1);
                @SuppressWarnings("unchecked")
                Map<String, Integer> sources = (Map<String, Integer>) agg.get("sources");
                sources.merge(source, 1, Integer::sum);
            }
        }

        List<Map<String, Object>> top = new ArrayList<>(articles.values());
        top.sort(Comparator.comparingInt((Map<String, Object> m) -> ((Number) m.get("count")).intValue()).reversed());
        if (top.size() > 10) top = top.subList(0, 10);

        List<Map.Entry<String, Integer>> repeatList = new ArrayList<>(repeats.entrySet());
        repeatList.sort(Comparator.comparingInt(Map.Entry<String, Integer>::getValue).reversed());
        List<Map<String, Object>> repeatItems = new ArrayList<>();
        for (Map.Entry<String, Integer> e : repeatList) {
            if (e.getValue() < 2) break;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("question", e.getKey());
            m.put("count", e.getValue());
            repeatItems.add(m);
            if (repeatItems.size() >= 8) break;
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("window_days", window);
        data.put("total", rows.size());
        data.put("unanswered", unanswered);
        data.put("articles", top);
        data.put("repeats", repeatItems);
        return data;
    }

    private List<Map<String, Object>> parseCitations(Object value) {
        if (value == null) return List.of();
        try {
            if (value instanceof String str) {
                return json.readValue(str, new TypeReference<List<Map<String, Object>>>() {});
            }
            return json.convertValue(value, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception ignored) {
            return List.of();
        }
    }
}
