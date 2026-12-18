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
        if (question.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请输入问题");
        }
        if (question.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "问题最多 200 字");
        }

        long started = System.currentTimeMillis();

        // 打招呼、自我介绍这类句子直接对话，不要拿「你好」去检索规定，
        // 否则会被向量相似度蹭到无关文档（例如产品需求文档）。
        if (isSmallTalk(question)) {
            return chatOnly(user, question);
        }

        // 完全不像规定问题时（例如「今天天气怎么样」）直接对话，
        // 避免被向量相似度蹭到规定库里的无关文档。
        if (!looksLikeRegulationQuestion(question)) {
            return chatOnly(user, question);
        }

        Map<String, Object> search = regulationService.search(question, 6, null, true);
        List<Map<String, Object>> items = filterRelevant(castItems(search.get("items")));

        if (items.isEmpty()) {
            // 规定库没有检索结果时，不再直接甩固定兜底话术：
            // 闲聊和通用问题交给侧车自由回答；侧车也不可用时才用固定话术。
            return chatOnly(user, question);
        }
        // 多份规定都命中时只取匹配度最高的那一份，避免把多校/多条依据混在一起回答
        items = singleRegulation(items);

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
            String content = String.valueOf(top.get("content"));
            String snippetText = String.valueOf(top.getOrDefault("snippet", content));
            String articleLabel = top.get("article_no") == null ? "" : String.valueOf(top.get("article_no"));
            // 一个块可能跨条：优先取命中片段里出现的条号，避免答案与所引条文对不上
            java.util.regex.Matcher inSnippet = java.util.regex.Pattern
                    .compile("(第[一二三四五六七八九十百千两0-9]+条)").matcher(snippetText);
            if (inSnippet.find()) {
                articleLabel = inSnippet.group(1);
            } else {
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("(第[一二三四五六七八九十百千两0-9]+条)").matcher(content);
                if (m.find()) {
                    articleLabel = m.group(1);
                }
            }
            answer = "根据《" + top.get("document_title") + "》" + articleLabel
                    + "：" + abbreviate(snippetText, 140)
                    + "。完整条款可在规定库查看，或联系宿管确认。";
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

    /** 整句就是问候/感谢/告别，或自我介绍类问题，才按闲聊处理。 */
    private static final java.util.regex.Pattern SMALL_TALK = java.util.regex.Pattern.compile(
            "^(你好|您好|hi|hello|嗨|在吗|早上好|下午好|晚上好|谢谢|感谢|再见|拜拜|晚安)"
                    + "[!！。,.，?？~～\\s]*$",
            java.util.regex.Pattern.CASE_INSENSITIVE);

    private boolean isSmallTalk(String question) {
        String q = question.trim();
        if (SMALL_TALK.matcher(q).matches()) {
            return true;
        }
        return q.matches(".*(你是谁|你叫什么|你能做什么|你会什么|自我介绍|介绍一下自己).*");
    }

    /** 出现这些词才认为是在问宿舍/用电/规定，否则按通用问题处理。 */
    private static final java.util.regex.Pattern REGULATION_HINT = java.util.regex.Pattern.compile(
            "违规|违章|电器|功率|瓦数|断电|停电|跳闸|恢复|复电|供电|信用分|扣分|加分|申诉|报修|维修"
                    + "|宿舍|寝室|用电|热得快|吹风机|电饭|电炉|电磁炉|电热|限电|限流|安全|检查|查处"
                    + "|处分|罚款|规定|条例|条款|第[一二三四五六七八九十百千两0-9]+条|充电|插座|插排"
                    + "|线路|负载|电阻|电费|空调|热水器|洗衣机|熄灯|门禁");

    private boolean looksLikeRegulationQuestion(String question) {
        return REGULATION_HINT.matcher(question).find();
    }

    /** 只走通用对话，不检索规定；侧车不可用时回退本地话术。 */
    private Map<String, Object> chatOnly(UserPrincipal user, String question) {
        var chat = aiClient.chat(question, user.role(), List.of());
        String answer;
        String hitSource;
        String model = null;
        long latency = 0;
        if (chat.isPresent()) {
            answer = chat.get().answer();
            hitSource = "chat";
            model = chat.get().model();
            latency = chat.get().latencyMs();
        } else {
            var common = CommonsenseAnswers.answer(question);
            if (common.isPresent()) {
                answer = common.get();
                hitSource = "commonsense";
            } else {
                answer = localChatFallback(question);
                hitSource = "rule";
            }
        }
        Map<String, Object> data = buildData(question, answer, hitSource, List.of(), model, latency);
        log(user, question, hitSource, answer, List.of(), latency, chat.isPresent(), List.of(), data);
        return data;
    }

    /**
     * 侧车没配 Key 时的本地兜底：至少让问候、自我介绍、感谢这类对话有正常回应，
     * 规定类问题仍然明确说没找到依据，不编造。
     */
    private String localChatFallback(String question) {
        String q = question.toLowerCase();
        if (q.matches(".*(你好|您好|hi|hello|嗨|在吗|早上好|下午好|晚上好).*")) {
            return "你好，我是安宿宿舍助手。用电规定、报修、信用分、恢复供电这些问题都可以问我。";
        }
        if (q.matches(".*(你是谁|你叫什么|你能做什么|你会什么|自我介绍|介绍一下自己).*")) {
            return "我是安宿的宿舍服务助手，可以查用电安全规定、解释告警原因、说明报修和信用分规则，也能陪你聊两句。";
        }
        if (q.matches(".*(谢谢|感谢|辛苦).*")) {
            return "不客气，有需要随时问我。";
        }
        if (q.matches(".*(再见|拜拜|晚安).*")) {
            return "晚安，注意用电安全。";
        }
        return "规定库里没有检索到与「" + question + "」直接相关的条款。可以换个说法，或直接联系宿管确认。";
    }

    /** 只保留首条命中对应的文档分块（最多 2 块），回答只依据一份规定。 */
    private List<Map<String, Object>> singleRegulation(List<Map<String, Object>> items) {
        if (items.size() <= 1) {
            return items;
        }
        long docId = ((Number) items.get(0).get("document_id")).longValue();
        List<Map<String, Object>> kept = new ArrayList<>();
        for (Map<String, Object> item : items) {
            if (item.get("document_id") instanceof Number n && n.longValue() == docId) {
                kept.add(item);
            }
            if (kept.size() >= 2) {
                break;
            }
        }
        return kept.isEmpty() ? List.of(items.get(0)) : kept;
    }

    /** 取分数最高的 5 块：向量检索下同一问题常有多条相关条款，4 条容易漏掉处置细节。 */
    private List<Map<String, Object>> filterRelevant(List<Map<String, Object>> items) {
        if (items.size() <= 1) {
            return items;
        }
        List<Map<String, Object>> kept = new ArrayList<>();
        for (Map<String, Object> item : items) {
            double score = ((Number) item.get("score")).doubleValue();
            double vector = item.get("vector_score") == null ? 0
                    : ((Number) item.get("vector_score")).doubleValue();
            int coverage = item.get("coverage") == null ? 0
                    : ((Number) item.get("coverage")).intValue();
            // 关键词至少命中一个，或向量相似度足够高，才算相关；
            // 避免短句被低相似度的无关文档（如需求文档）蹭上。
            if (score >= 8.0 && (coverage >= 1 || vector >= 0.4)) {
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

    /** qa_log 的 hit_source 枚举只有 rule/llm/fallback/rag；通用对话记为 llm。 */
    private String normalizeHit(String hitSource) {
        return switch (hitSource) {
            case "fallback" -> "fallback";
            case "rule" -> "rule";
            case "commonsense" -> "rule";
            case "chat" -> "llm";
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
