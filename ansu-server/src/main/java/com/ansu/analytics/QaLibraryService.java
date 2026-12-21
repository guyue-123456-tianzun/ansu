package com.ansu.analytics;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.springframework.jdbc.core.ArgumentPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 提问总库：完整问答记录的检索、分页与导出；
 * 高频疑问分析：按引用条款聚合（SQL 侧 JSON_TABLE），找出学生反复追问的规定。
 */
@Service
public class QaLibraryService {

    private static final String CITED_Q = "(q.citations_json IS NOT NULL AND JSON_TYPE(q.citations_json) = 'ARRAY' AND JSON_LENGTH(q.citations_json) > 0)";
    private static final List<String> SOURCES = List.of("rag", "fallback", "rule", "llm");
    private static final List<String> PLAIN_INTENTS = List.of("account_status", "meta_capability", "oos", "general");
    private static final String CITED_COLUMNS = "COLUMNS (doc_title VARCHAR(200) PATH '$.document_title', article_no VARCHAR(64) PATH '$.article_no')";
    private static final String CITED_TABLE = "JSON_TABLE(CASE WHEN JSON_TYPE(q.citations_json) = 'ARRAY' THEN q.citations_json ELSE JSON_ARRAY() END, '$[*]' " + CITED_COLUMNS + ") jt";

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public QaLibraryService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    private record Query(String where, List<Object> args) {
    }

    public record ExportRow(LocalDateTime createdAt, String asker, String question, String answer,
                            String intent, String source, String citations, Integer latencyMs,
                            boolean llmOk, String rating, String reasons) {
    }

    /** 分页查询提问记录，支持关键词、来源、条款、意图、反馈、引用、时间与排序过滤。 */
    public Map<String, Object> library(String keyword, String source, String article, String intent,
                                       String rating, String cited, int days, String date, String sort,
                                       int page, int size) {
        int p = Math.max(1, page);
        int s = Math.min(100, Math.max(5, size));
        Query q = buildWhere(keyword, source, article, intent, rating, cited, days, date);
        String from = " FROM qa_log q LEFT JOIN user_account u ON q.user_id = u.id" + q.where();
        Integer total = jdbc.queryForObject("SELECT COUNT(*)" + from, Integer.class, q.args().toArray());
        List<Object> pageArgs = new ArrayList<>(q.args());
        pageArgs.add(s);
        pageArgs.add((long) (p - 1) * s);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT q.id, q.question, q.answer, q.hit_source, q.intent, q.citations_json,
                       q.latency_ms, q.llm_ok, u.display_name AS asker, q.created_at,
                       (SELECT f.rating FROM qa_feedback f WHERE f.qa_log_id = q.id ORDER BY f.id DESC LIMIT 1) AS feedback_rating,
                       (SELECT f.reasons FROM qa_feedback f WHERE f.qa_log_id = q.id ORDER BY f.id DESC LIMIT 1) AS feedback_reasons
                """ + from + " ORDER BY " + sortSql(sort) + " LIMIT ? OFFSET ?", pageArgs.toArray());

        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.get("id"));
            item.put("question", row.get("question"));
            item.put("answer", row.get("answer"));
            item.put("hit_source", row.get("hit_source"));
            item.put("intent", row.get("intent") == null ? "regulation" : row.get("intent"));
            item.put("latency_ms", row.get("latency_ms") == null ? null : ((Number) row.get("latency_ms")).intValue());
            item.put("llm_ok", row.get("llm_ok") != null && ((Number) row.get("llm_ok")).intValue() == 1);
            item.put("asker", row.get("asker") == null ? "学生" : row.get("asker"));
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            item.put("citations", parseCitations(row.get("citations_json")));
            item.put("feedback_rating", row.get("feedback_rating"));
            item.put("feedback_reasons", row.get("feedback_reasons"));
            items.add(item);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("total", total == null ? 0 : total);
        data.put("page", p);
        data.put("size", s);
        data.put("items", items);
        return data;
    }

    /** 导出用计数：与列表共用同一套筛选条件（不含分页）。 */
    public int countLibrary(String keyword, String source, String article, String intent,
                            String rating, String cited, int days, String date) {
        Query q = buildWhere(keyword, source, article, intent, rating, cited, days, date);
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM qa_log q" + q.where(), Integer.class, q.args().toArray());
        return total == null ? 0 : total;
    }

    /**
     * 流式导出：游标读取 + 回调逐行消费（脱敏在此完成），不整表缓冲。
     * 返回实际写出的行数。
     */
    public int streamExport(String keyword, String source, String article, String intent, String rating,
                            String cited, int days, String date, String sort, int limit,
                            boolean includeAsker, boolean includeAnswer,
                            PiiMasker.AskerAnonymizer anonymizer, Consumer<ExportRow> consumer) {
        if (limit <= 0) {
            return 0;
        }
        Query q = buildWhere(keyword, source, article, intent, rating, cited, days, date);
        List<Object> args = new ArrayList<>(q.args());
        args.add(limit);
        String sql = """
                SELECT q.id, q.question, q.answer, q.hit_source, q.intent, q.citations_json,
                       q.latency_ms, q.llm_ok, u.display_name AS asker, q.created_at,
                       (SELECT f.rating FROM qa_feedback f WHERE f.qa_log_id = q.id ORDER BY f.id DESC LIMIT 1) AS feedback_rating,
                       (SELECT f.reasons FROM qa_feedback f WHERE f.qa_log_id = q.id ORDER BY f.id DESC LIMIT 1) AS feedback_reasons
                FROM qa_log q LEFT JOIN user_account u ON q.user_id = u.id""" + q.where()
                + " ORDER BY " + sortSql(sort) + " LIMIT ?";
        Object[] argArray = args.toArray();
        int[] count = {0};
        jdbc.query(con -> {
            PreparedStatement ps = con.prepareStatement(sql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY);
            ps.setFetchSize(Integer.MIN_VALUE);
            new ArgumentPreparedStatementSetter(argArray).setValues(ps);
            return ps;
        }, rs -> {
            count[0]++;
            String rawAsker = rs.getString("asker");
            String asker = includeAsker
                    ? (rawAsker == null || rawAsker.isBlank() ? "学生" : rawAsker)
                    : anonymizer.mask(rawAsker);
            String question = PiiMasker.maskText(rs.getString("question"));
            String answer = includeAnswer ? PiiMasker.maskText(rs.getString("answer")) : null;
            String reasons = PiiMasker.maskText(rs.getString("feedback_reasons"));
            Integer latency = rs.getObject("latency_ms") == null ? null : rs.getInt("latency_ms");
            consumer.accept(new ExportRow(
                    TimeUtil.toLocal(rs.getObject("created_at")),
                    asker,
                    question == null ? "" : question,
                    answer == null ? "" : answer,
                    intentLabel(rs.getString("intent")),
                    sourceLabel(rs.getString("hit_source")),
                    citationsLabel(rs.getString("citations_json")),
                    latency,
                    rs.getInt("llm_ok") == 1,
                    rs.getString("feedback_rating"),
                    reasons == null ? "" : reasons));
        });
        return count[0];
    }

    /** 高频疑问：引用条款聚合在 SQL 完成；未命中口径与知识缺口一致；重复提问做归一化。 */
    public Map<String, Object> confusion(int days) {
        int window = AnalyticsService.normalizeWindow(days);
        LocalDate today = LocalDate.now(TimeUtil.ZONE);
        LocalDateTime start = today.minusDays(window - 1L).atStartOfDay();
        LocalDateTime end = today.plusDays(1).atStartOfDay();

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT COALESCE(jt.doc_title, '未命名规定') AS doc_title, COALESCE(jt.article_no, '') AS article_no,
                       COUNT(DISTINCT q.id) AS cnt,
                       COUNT(DISTINCT CASE WHEN f.rating = 'down' THEN q.id END) AS down_cnt
                FROM qa_log q
                JOIN %s
                LEFT JOIN qa_feedback f ON f.qa_log_id = q.id
                WHERE q.created_at >= ? AND q.created_at < ?
                GROUP BY doc_title, article_no
                ORDER BY cnt DESC, doc_title, article_no
                LIMIT 10
                """.formatted(CITED_TABLE), start, end);

        List<Map<String, Object>> articles = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            String doc = String.valueOf(row.get("doc_title"));
            String article = String.valueOf(row.get("article_no"));
            int cnt = row.get("cnt") == null ? 0 : ((Number) row.get("cnt")).intValue();
            int downCnt = row.get("down_cnt") == null ? 0 : ((Number) row.get("down_cnt")).intValue();
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("document_title", doc);
            item.put("article_no", article);
            item.put("count", cnt);
            item.put("sample", latestQuestionForArticle(start, end, doc, article));
            item.put("down_count", downCnt);
            item.put("down_rate", AnalyticsMath.pct(downCnt, cnt));
            articles.add(item);
        }

        Map<String, Object> summary = jdbc.queryForMap("""
                SELECT COUNT(*) AS total,
                       COALESCE(SUM(CASE WHEN hit_source = 'rule' AND intent IN ('regulation_qa','regulation')
                                          AND NOT (citations_json IS NOT NULL AND JSON_TYPE(citations_json) = 'ARRAY' AND JSON_LENGTH(citations_json) > 0)
                                         THEN 1 ELSE 0 END), 0) AS unanswered
                FROM qa_log WHERE created_at >= ? AND created_at < ?
                """, start, end);

        // 只读取 question 一列做归一化聚合（不拉整行）；取每组最新一条原文作为代表
        List<String> questions = jdbc.queryForList(
                "SELECT question FROM qa_log WHERE created_at >= ? AND created_at < ? ORDER BY id", String.class, start, end);
        Map<String, Integer> counts = new LinkedHashMap<>();
        Map<String, String> latestByKey = new LinkedHashMap<>();
        for (String question : questions) {
            String key = QuestionNormalizer.normalize(question);
            if (key.isEmpty()) {
                continue;
            }
            counts.merge(key, 1, Integer::sum);
            latestByKey.put(key, question);
        }
        List<Map.Entry<String, Integer>> entries = new ArrayList<>(counts.entrySet());
        entries.removeIf(e -> e.getValue() < 2);
        entries.sort(Comparator.comparingInt((Map.Entry<String, Integer> e) -> e.getValue()).reversed());
        List<Map<String, Object>> repeatItems = new ArrayList<>();
        for (Map.Entry<String, Integer> e : entries) {
            if (repeatItems.size() >= 8) {
                break;
            }
            String latest = latestByKey.get(e.getKey());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("question", latest);
            m.put("match_key", latest);
            m.put("count", e.getValue());
            repeatItems.add(m);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("window_days", window);
        data.put("total", summary.get("total") == null ? 0 : ((Number) summary.get("total")).intValue());
        data.put("unanswered", summary.get("unanswered") == null ? 0 : ((Number) summary.get("unanswered")).intValue());
        data.put("articles", articles);
        data.put("repeats", repeatItems);
        return data;
    }

    private String latestQuestionForArticle(LocalDateTime start, LocalDateTime end, String doc, String article) {
        List<String> rows = jdbc.queryForList("""
                SELECT q.question FROM qa_log q
                JOIN %s
                WHERE q.created_at >= ? AND q.created_at < ?
                  AND COALESCE(jt.doc_title, '未命名规定') = ? AND COALESCE(jt.article_no, '') = ?
                ORDER BY q.id DESC LIMIT 1
                """.formatted(CITED_TABLE), String.class, start, end, doc, article);
        if (rows.isEmpty()) {
            return "";
        }
        String q = rows.get(0);
        return q.length() <= 60 ? q : q.substring(0, 58) + "…";
    }

    private Query buildWhere(String keyword, String source, String article, String intent, String rating,
                             String cited, int days, String date) {
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            if (kw.length() > 100) {
                kw = kw.substring(0, 100);
            }
            String like = "%" + escapeLike(kw) + "%";
            where.append(" AND (q.question LIKE ? ESCAPE '!' OR q.answer LIKE ? ESCAPE '!')");
            args.add(like);
            args.add(like);
        }
        if (source != null && SOURCES.contains(source)) {
            where.append(" AND q.hit_source = ?");
            args.add(source);
        }
        if (article != null && !article.isBlank()) {
            where.append(" AND q.citations_json LIKE ? ESCAPE '!'");
            args.add("%" + escapeLike(article.trim()) + "%");
        }
        if (intent != null && !intent.isBlank()) {
            if ("regulation_qa".equals(intent) || "regulation".equals(intent)) {
                where.append(" AND q.intent IN ('regulation_qa','regulation')");
            } else if (PLAIN_INTENTS.contains(intent)) {
                where.append(" AND q.intent = ?");
                args.add(intent);
            }
        }
        if (rating != null && !rating.isBlank()) {
            if ("none".equals(rating)) {
                where.append(" AND NOT EXISTS (SELECT 1 FROM qa_feedback f WHERE f.qa_log_id = q.id)");
            } else if ("up".equals(rating) || "down".equals(rating)) {
                where.append(" AND EXISTS (SELECT 1 FROM qa_feedback f WHERE f.qa_log_id = q.id AND f.rating = ?)");
                args.add(rating);
            }
        }
        if ("yes".equals(cited)) {
            where.append(" AND ").append(CITED_Q);
        } else if ("no".equals(cited)) {
            where.append(" AND NOT ").append(CITED_Q);
        }
        LocalDate parsedDate = parseDate(date);
        if (parsedDate != null) {
            where.append(" AND q.created_at >= ? AND q.created_at < ?");
            args.add(parsedDate.atStartOfDay());
            args.add(parsedDate.plusDays(1).atStartOfDay());
        } else if (days == 7 || days == 30) {
            LocalDateTime start = LocalDate.now(TimeUtil.ZONE).minusDays(days - 1L).atStartOfDay();
            where.append(" AND q.created_at >= ?");
            args.add(start);
        }
        return new Query(where.toString(), args);
    }

    private static String sortSql(String sort) {
        return switch (sort == null ? "" : sort) {
            case "time_asc" -> "q.id ASC";
            case "latency_desc" -> "q.latency_ms IS NULL, q.latency_ms DESC, q.id DESC";
            case "latency_asc" -> "q.latency_ms IS NULL, q.latency_ms ASC, q.id DESC";
            default -> "q.id DESC";
        };
    }

    private static String escapeLike(String raw) {
        return raw.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    private static LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private static String sourceLabel(String source) {
        if (source == null) {
            return "";
        }
        return switch (source) {
            case "rag" -> "依据条款";
            case "rule" -> "规则/模板";
            case "fallback" -> "兜底回答";
            case "llm" -> "通用回答";
            default -> source;
        };
    }

    private static String intentLabel(String intent) {
        if (intent == null) {
            return "";
        }
        return switch (intent) {
            case "regulation_qa", "regulation" -> "规定问答";
            case "account_status" -> "本宿舍状态";
            case "meta_capability" -> "能力说明";
            case "oos" -> "超出范围";
            case "general" -> "通用对话";
            default -> intent;
        };
    }

    private String citationsLabel(String citationsJson) {
        List<Map<String, Object>> cites = parseCitations(citationsJson);
        StringBuilder sb = new StringBuilder();
        for (Map<String, Object> c : cites) {
            if (sb.length() > 0) {
                sb.append("；");
            }
            String title = c.get("document_title") == null ? "" : String.valueOf(c.get("document_title"));
            String no = c.get("article_no") == null ? "" : String.valueOf(c.get("article_no"));
            sb.append(title);
            if (!no.isEmpty()) {
                sb.append(" · ").append(no);
            }
        }
        return sb.toString();
    }

    private List<Map<String, Object>> parseCitations(Object value) {
        if (value == null) {
            return List.of();
        }
        try {
            if (value instanceof String str) {
                if (str.isBlank()) {
                    return List.of();
                }
                return json.readValue(str, new TypeReference<List<Map<String, Object>>>() {
                });
            }
            return json.convertValue(value, new TypeReference<List<Map<String, Object>>>() {
            });
        } catch (Exception ignored) {
            return List.of();
        }
    }
}