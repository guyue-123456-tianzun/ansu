package com.ansu.qa;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.ai.AiClient;
import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;
import com.ansu.regulation.RegulationService;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 规定问答：检索条款 → 模型只依据条款回答 → 校验引用 → 记录 qa_log。
 * 没有检索结果时明说「没有依据」，不调用模型，避免编造。
 */
@Service
public class QaService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final RegulationService regulationService;
    private final AiClient aiClient;

    public QaService(JdbcTemplate jdbc, ObjectMapper json,
                     RegulationService regulationService, AiClient aiClient) {
        this.jdbc = jdbc;
        this.json = json;
        this.regulationService = regulationService;
        this.aiClient = aiClient;
    }

    public record AskRequest(String question) {
    }

    public Map<String, Object> ask(UserPrincipal user, String rawQuestion) {
        String question = rawQuestion == null ? "" : rawQuestion.trim();
        if (question.length() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "问题太短");
        }
        if (question.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "问题最多 200 字");
        }

        long started = System.currentTimeMillis();
        Map<String, Object> search = regulationService.search(question, 6, null, true);
        List<Map<String, Object>> items = filterRelevant(castItems(search.get("items")));

        if (items.isEmpty()) {
            String answer = "规定库里没有检索到与「" + question + "」相关的条款。可以换个说法，或直接联系宿管确认。";
            Map<String, Object> data = buildData(question, answer, "rule", List.of(), null, 0);
            log(user, question, "rule", answer, List.of(), 0, false, List.of(), data);
            return data;
        }

        List<Map<String, Object>> snippets = new ArrayList<>();
        for (Map<String, Object> item : items) {
            Map<String, Object> snippet = new LinkedHashMap<>();
            snippet.put("chunk_id", item.get("chunk_id"));
            snippet.put("document_title", item.get("document_title"));
            snippet.put("article_no", item.get("article_no"));
            snippet.put("chapter", item.get("chapter"));
            snippet.put("content", item.get("content"));
            snippets.add(snippet);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("question", question);
        payload.put("role", user.role());
        payload.put("snippets", snippets);
        payload.put("allowed_data", dormContext(user));

        String answer;
        String hitSource;
        List<Map<String, Object>> citations;
        String model = null;
        long latency = 0;

        var ai = aiClient.qa(payload);
        if (ai.isPresent()) {
            answer = ai.get().answer();
            hitSource = "none".equals(ai.get().hitSource()) ? "rule" : "rag";
            citations = citationsFor(ai.get().citedChunkIds(), items, answer);
            model = ai.get().model();
            latency = ai.get().latencyMs();
        } else {
            Map<String, Object> top = items.get(0);
            answer = "根据《" + top.get("document_title") + "》"
                    + (top.get("article_no") == null ? "" : top.get("article_no"))
                    + "：" + abbreviate(String.valueOf(top.get("content")), 90)
                    + "……。完整条款可在规定库查看，或联系宿管确认。";
            hitSource = "fallback";
            citations = citationsFor(List.of(((Number) top.get("chunk_id")).longValue()), items, answer);
            latency = System.currentTimeMillis() - started;
        }

        Map<String, Object> data = buildData(question, answer, hitSource, citations, model, latency);
        List<Long> chunkIds = new ArrayList<>();
        for (Map<String, Object> snippet : snippets) {
            chunkIds.add(((Number) snippet.get("chunk_id")).longValue());
        }
        log(user, question, hitSource, answer, citations, latency, "rag".equals(hitSource), chunkIds, data);
        return data;
    }

    /** 取分数最高的 5 块：向量检索下同一问题常有多条相关条款，4 条容易漏掉处置细节。 */
    private List<Map<String, Object>> filterRelevant(List<Map<String, Object>> items) {
        if (items.size() <= 1) {
            return items;
        }
        List<Map<String, Object>> kept = new ArrayList<>();
        for (Map<String, Object> item : items) {
            if (((Number) item.get("score")).doubleValue() >= 8.0) {
                kept.add(item);
            }
            if (kept.size() >= 5) {
                break;
            }
        }
        if (kept.isEmpty()) {
            kept.add(items.get(0));
        }
        return kept;
    }

    private Map<String, Object> buildData(String question, String answer, String hitSource,
                                          List<Map<String, Object>> citations,
                                          String model, long latency) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("question", question);
        data.put("answer", answer);
        data.put("hit_source", hitSource);
        data.put("citations", citations);
        data.put("model", model);
        data.put("latency_ms", latency);
        return data;
    }

    /** 把 cited_chunk_ids 映射成前端可直接渲染的依据列表。 */
    private List<Map<String, Object>> citationsFor(List<Long> citedIds, List<Map<String, Object>> items,
                                                    String answer) {
        // 一个块可能横跨多条；如果回答点到了块内的条号，就显示那个条号，而不是块首条
        java.util.List<String> mentioned = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("第[一二三四五六七八九十百千两0-9]+条").matcher(answer);
        while (m.find()) {
            mentioned.add(m.group());
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Long id : citedIds) {
            for (Map<String, Object> item : items) {
                if (((Number) item.get("chunk_id")).longValue() != id) {
                    continue;
                }
                String content = String.valueOf(item.get("content"));
                String label = item.get("article_no") == null ? null : String.valueOf(item.get("article_no"));
                for (String article : mentioned) {
                    if (content.contains(article)) {
                        label = article;
                        break;
                    }
                }
                Map<String, Object> citation = new LinkedHashMap<>();
                citation.put("chunk_id", id);
                citation.put("document_title", item.get("document_title"));
                citation.put("article_no", label);
                citation.put("chapter", item.get("chapter"));
                citation.put("chunk_no", item.get("chunk_no"));
                citation.put("snippet", abbreviate(String.valueOf(item.get("content")), 100));
                result.add(citation);
                break;
            }
        }
        return result;
    }

    private Map<String, Object> dormContext(UserPrincipal user) {
        if (user.dormId() == null) {
            return Map.of();
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT credit_score, violation_count FROM dorm WHERE id = ?
                """, user.dormId());
        if (rows.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("credit_score", rows.get(0).get("credit_score"));
        data.put("violation_count", rows.get(0).get("violation_count"));
        return data;
    }

    private void log(UserPrincipal user, String question, String hitSource, String answer,
                     List<Map<String, Object>> citations, long latency, boolean llmOk,
                     List<Long> chunkIds, Map<String, Object> data) {
        try {
            String requestId = "qa-" + UUID.randomUUID().toString().substring(0, 12);
            String slots = json.writeValueAsString(Map.of("chunk_ids", chunkIds));
            String cites = json.writeValueAsString(citations);
            jdbc.update("""
                    INSERT INTO qa_log
                    (user_id, dorm_id, question, intent, slots_json, hit_source, answer,
                     citations_json, latency_ms, llm_ok, request_id, created_at)
                    VALUES (?, ?, ?, 'regulation', ?, ?, ?, ?, ?, ?, ?, ?)
                    """, user.id(), user.dormId(), question, slots, normalizeHit(hitSource), answer,
                    cites, (int) Math.min(latency, Integer.MAX_VALUE), llmOk ? 1 : 0, requestId,
                    LocalDateTime.now(TimeUtil.ZONE));
            data.put("request_id", requestId);
        } catch (Exception ignored) {
            // 日志失败不影响回答
        }
    }

    /** qa_log 的 hit_source 枚举只有 rule/llm/fallback/rag。 */
    private String normalizeHit(String hitSource) {
        return switch (hitSource) {
            case "fallback" -> "fallback";
            case "rule" -> "rule";
            default -> "rag";
        };
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> castItems(Object value) {
        if (value instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        return List.of();
    }

    private static String abbreviate(String text, int max) {
        String clean = text.replaceAll("\\s+", " ").trim();
        return clean.length() <= max ? clean : clean.substring(0, max) + "…";
    }
}
