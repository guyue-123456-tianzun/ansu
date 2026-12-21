package com.ansu.qa;

import java.time.LocalDate;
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
 * 小安问答主链路：意图路由 → 对应策略（规定检索 / 本宿舍状态 / 能力自述 / 域外拒答 / 通用对话）
 * → 护栏校验 → 记录 qa_log。阶段通过 StageSink 实时上报，供 SSE 输出过程轨迹。
 */
@Service
public class QaService {

    static final int MAX_HISTORY_TURNS = 6;
    private static final int MAX_HISTORY_CHARS = 500;

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final RegulationService regulationService;
    private final AiClient aiClient;
    private final DormStatusService dormStatusService;

    public QaService(JdbcTemplate jdbc, ObjectMapper json,
                     RegulationService regulationService, AiClient aiClient,
                     DormStatusService dormStatusService) {
        this.jdbc = jdbc;
        this.json = json;
        this.regulationService = regulationService;
        this.aiClient = aiClient;
        this.dormStatusService = dormStatusService;
    }

    public record HistoryTurn(String role, String content) {
    }

    public record AskRequest(String question, List<HistoryTurn> history) {
    }

    /** 阶段事件出口；非流式调用传 NOOP。 */
    @FunctionalInterface
    public interface StageSink {
        void emit(String phase, String label, boolean done, long elapsedMs);

        StageSink NOOP = (phase, label, done, elapsedMs) -> {
        };
    }

    private record Outcome(String answer, String hitSource, List<Map<String, Object>> citations,
                           String model, long latencyMs, List<Map<String, String>> links,
                           Map<String, Object> trace, boolean llmOk, List<Long> chunkIds) {
    }

    public Map<String, Object> ask(UserPrincipal user, String rawQuestion) {
        return ask(user, rawQuestion, null, StageSink.NOOP);
    }

    public Map<String, Object> ask(UserPrincipal user, String rawQuestion, List<HistoryTurn> rawHistory,
                                   StageSink sink) {
        String question = rawQuestion == null ? "" : rawQuestion.trim();
        if (question.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请输入问题");
        }
        if (question.length() > 200) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "问题最多 200 字");
        }
        StageSink stages = sink == null ? StageSink.NOOP : sink;

        long started = System.currentTimeMillis();
        List<HistoryTurn> history = sanitizeHistory(rawHistory);
        QaRouter.Decision decision = QaRouter.route(question, history);
        String requestId = "qa-" + UUID.randomUUID().toString().substring(0, 12);

        Outcome outcome;
        // 安全应急类常识（电器着火、触电急救等）优先给常识处置，避免被“电器”等词带偏到无关条款
        var safety = decision.intent() != QaIntent.META_CAPABILITY && decision.intent() != QaIntent.ACCOUNT_STATUS
                ? CommonsenseAnswers.safetyFirst(question) : java.util.Optional.<String>empty();
        if (safety.isPresent()) {
            Map<String, Object> trace = new LinkedHashMap<>();
            trace.put("query", decision.query());
            trace.put("hit_source", "commonsense");
            decision = new QaRouter.Decision(QaIntent.GENERAL, decision.query(), "safety");
            outcome = new Outcome(safety.get(), "commonsense", List.of(), null, 0, List.of(),
                    trace, false, List.of());
        } else {
            outcome = switch (decision.intent()) {
                case META_CAPABILITY, OOS -> templateOutcome(user, decision, question);
                case ACCOUNT_STATUS -> accountOutcome(user, decision);
                case REGULATION_QA -> regulationOutcome(user, question, decision, history, started, stages);
                case GENERAL -> generalOutcome(user, question, history, started, stages);
            };
        }

        long elapsed = System.currentTimeMillis() - started;
        long latency = outcome.latencyMs() > 0 ? outcome.latencyMs() : elapsed;
        Map<String, Object> trace = new LinkedHashMap<>(outcome.trace());
        trace.putIfAbsent("query", decision.query());
        trace.put("intent", decision.intent().code());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("question", question);
        data.put("answer", outcome.answer());
        data.put("hit_source", outcome.hitSource());
        data.put("intent", decision.intent().code());
        data.put("citations", outcome.citations());
        data.put("links", outcome.links());
        data.put("model", outcome.model());
        data.put("latency_ms", latency);
        data.put("elapsed_ms", elapsed);
        data.put("request_id", requestId);
        data.put("trace", trace);
        log(user, decision, question, outcome, latency, requestId);
        return data;
    }

    // ---------- 各意图策略 ----------

    private Outcome templateOutcome(UserPrincipal user, QaRouter.Decision decision, String question) {
        QaReplies.Reply reply = decision.intent() == QaIntent.OOS
                ? QaReplies.outOfScope(question, user.role())
                : QaReplies.meta(decision.subtopic(), user.role());
        return new Outcome(reply.text(), "rule", List.of(), null, 0, reply.links(),
                new LinkedHashMap<>(), false, List.of());
    }

    private Outcome accountOutcome(UserPrincipal user, QaRouter.Decision decision) {
        String subtopic = decision.subtopic();
        if (subtopic != null && subtopic.startsWith("dorm:")) {
            // dorm:<房间号>:<子话题> —— 按宿舍号查询：宿管/管理员/辅导员可查看任意宿舍，学生仅可看本宿舍
            String[] parts = subtopic.split(":", 3);
            String room = parts.length > 1 ? parts[1] : "";
            String sub = parts.length > 2 && !parts[2].isBlank() ? parts[2] : null;
            QaReplies.Reply reply;
            if ("student".equals(user.role())) {
                Map<String, Object> own = dormStatusService.snapshot(user.dormId());
                String ownRoom = own == null ? null : String.valueOf(own.get("room_no"));
                reply = ownRoom != null && ownRoom.equals(room)
                        ? QaReplies.account(sub, own, user.role())
                        : QaReplies.studentOtherDorm(room);
            } else {
                Long dormId = dormStatusService.findDormIdByRoom(room);
                Map<String, Object> snap = dormId == null ? null : dormStatusService.snapshot(dormId);
                reply = QaReplies.staffDorm(sub, snap, user.role(), room);
            }
            return new Outcome(reply.text(), "rule", List.of(), null, 0, reply.links(),
                    new LinkedHashMap<>(), false, List.of());
        }
        Map<String, Object> snap = dormStatusService.snapshot(user.dormId());
        QaReplies.Reply reply = QaReplies.account(subtopic, snap, user.role());
        return new Outcome(reply.text(), "rule", List.of(), null, 0, reply.links(),
                new LinkedHashMap<>(), false, List.of());
    }

    private static final java.util.regex.Pattern SCHOOL_WORD =
            java.util.regex.Pattern.compile("(大学|学院|学校|校区)");

    private Outcome regulationOutcome(UserPrincipal user, String question, QaRouter.Decision decision,
                                      List<HistoryTurn> history, long started, StageSink sink) {
        String effectiveQuery = decision.query() == null || decision.query().isBlank() ? question : decision.query();
        // 明确的常见电器/设备短词（如「电吹风」「空气炸锅」「电脑」「暖气片」）且没有点名学校时，
        // 直接用常识速查给自然、完整的结论，避免把整段违章清单念出来；点名了学校的问题仍走规定检索。
        if (!SCHOOL_WORD.matcher(effectiveQuery).find()) {
            var repair = CommonsenseAnswers.repairGuide(effectiveQuery);
            if (repair.isPresent()) {
                return guideOutcome(question, decision, repair.get(), started, sink);
            }
            var guide = CommonsenseAnswers.guide(effectiveQuery);
            if (guide.isPresent()) {
                return guideOutcome(question, decision, guide.get(), started, sink);
            }
        }

        emit(sink, "retrieving", "正在查规定库…", false, started);
        // 口语词扩展（做饭→电饭锅/炊具/烹饪 等），只影响检索，不改展示的问题
        String expandedQuery = QueryExpander.expand(effectiveQuery);
        String searchQuery = expandedQuery.isEmpty() ? effectiveQuery : effectiveQuery + " " + expandedQuery;
        Map<String, Object> search = regulationService.search(searchQuery, 6, null, true);
        List<Map<String, Object>> items = filterRelevant(castItems(search.get("items")));
        items = rerankByQuestionTerms(items, question);
        // 多份规定都命中时只取匹配度最高的那一份，避免把多条依据混在一起回答
        if (!items.isEmpty()) {
            items = singleRegulation(items);
        }

        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("query", decision.query());
        if (search.get("expanded_query") != null) {
            trace.put("expanded_query", search.get("expanded_query"));
        } else if (!expandedQuery.isEmpty()) {
            trace.put("expanded_query", expandedQuery);
        }
        trace.put("chunks", items.size());

        if (items.isEmpty()) {
            emit(sink, "retrieving", "规定库没有找到直接条款", true, started);
            trace.put("hit", false);
            // 规定库没命中时，先看常见安全常识 / 基础电气概念能否回答（不替代规定依据）
            var common = CommonsenseAnswers.answer(question);
            if (common.isPresent()) {
                trace.put("hit_source", "commonsense");
                return new Outcome(common.get(), "commonsense", List.of(), null, 0, List.of(),
                        trace, false, List.of());
            }
            QaReplies.Reply reply = QaReplies.noHit(question);
            return new Outcome(reply.text(), "rule", List.of(), null, 0, reply.links(),
                    trace, false, List.of());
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
        payload.put("allowed_data", dormStatusService.allowedData(user.dormId()));
        String lastUser = QaRouter.lastUserQuestion(history);
        if (lastUser != null) {
            // 只传上一轮用户问题，帮模型理解「那第二次呢」这类指代；事实依据仍只来自本轮条款片段
            payload.put("context_hint", lastUser);
        }

        emit(sink, "reading", "正在对照规定原文…", false, started);
        var ai = aiClient.qa(payload);
        String answer;
        String hitSource;
        List<Map<String, Object>> citations;
        String model = null;
        long latency = System.currentTimeMillis() - started;
        boolean llmOk;

        if (ai.isPresent()) {
            answer = ai.get().answer();
            hitSource = "none".equals(ai.get().hitSource()) ? "rule" : "rag";
            citations = citationsFor(ai.get().citedChunkIds(), items, answer);
            model = ai.get().model();
            latency = ai.get().latencyMs();
            llmOk = true;
            trace.put("retried", ai.get().retried());
            emit(sink, "reading", "已核对规定原文", true, started);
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
            var composed = FriendlyAnswers.compose(question, expandedQuery,
                    String.valueOf(top.get("document_title")), articleLabel, content, snippetText);
            answer = composed.answer();
            if (composed.article() != null && !composed.article().isBlank()) {
                articleLabel = composed.article();
            }
            hitSource = "fallback";
            citations = citationsFor(List.of(((Number) top.get("chunk_id")).longValue()), items, answer, articleLabel);
            latency = System.currentTimeMillis() - started;
            llmOk = false;
            emit(sink, "reading", "模型不可用，改用条款摘录", true, started);
        }
        trace.put("model", model);
        trace.put("hit_source", hitSource);

        List<Long> chunkIds = new ArrayList<>();
        for (Map<String, Object> item : items) {
            chunkIds.add(((Number) item.get("chunk_id")).longValue());
        }
        return new Outcome(answer, hitSource, citations, model, latency, List.of(), trace, llmOk, chunkIds);
    }

    private Outcome generalOutcome(UserPrincipal user, String question, List<HistoryTurn> history,
                                   long started, StageSink sink) {
        emit(sink, "thinking", "正在思考…", false, started);
        List<Map<String, String>> chatHistory = new ArrayList<>();
        for (HistoryTurn turn : history) {
            chatHistory.add(Map.of("role", turn.role(), "content", turn.content()));
        }
        var chat = aiClient.chat(question, user.role(), chatHistory);

        String answer;
        String hitSource;
        String model = null;
        long latency = System.currentTimeMillis() - started;
        boolean llmOk;
        if (chat.isPresent()) {
            answer = chat.get().answer();
            hitSource = "llm";
            model = chat.get().model();
            latency = chat.get().latencyMs();
            llmOk = true;
            emit(sink, "thinking", "已生成回答", true, started);
        } else {
            var common = CommonsenseAnswers.answer(question);
            if (common.isPresent()) {
                answer = common.get();
                hitSource = "commonsense";
            } else {
                answer = QaReplies.chatFallback();
                hitSource = "rule";
            }
            llmOk = false;
            emit(sink, "thinking", "模型不可用，改用本地话术", true, started);
        }
        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("model", model);
        trace.put("hit_source", hitSource);
        return new Outcome(answer, hitSource, List.of(), model, latency, List.of(), trace, llmOk, List.of());
    }

    // ---------- 常识速查与检索增强 ----------

    /**
     * 常识速查回答：答案用自然口语，同时补一条最相关的高校条款作为可展开的依据卡片，
     * 让用户能看到原文；找不到相关条款时就不附依据，不硬凑。
     */
    private Outcome guideOutcome(String question, QaRouter.Decision decision, String answer,
                                 long started, StageSink sink) {
        emit(sink, "thinking", "正在整理常见电器速查…", false, started);
        List<Map<String, Object>> citations = new ArrayList<>();
        List<Long> chunkIds = new ArrayList<>();
        try {
            Map<String, Object> best = pickBestClauseForAnswer(question, answer);
            if (best != null) {
                long chunkId = ((Number) best.get("chunk_id")).longValue();
                chunkIds.add(chunkId);
                citations = citationsFor(List.of(chunkId), List.of(best), answer);
            }
        } catch (Exception ignored) {
            // 依据补充失败不影响速查回答本身
        }
        Map<String, Object> trace = new LinkedHashMap<>();
        trace.put("query", decision.query());
        trace.put("hit_source", "commonsense");
        emit(sink, "thinking", "已整理速查回答", true, started);
        return new Outcome(answer, "commonsense", citations, null, 0, List.of(), trace, false, chunkIds);
    }

    /** 速查条目回答词表里常见的泛词，做条款匹配时不计分。 */
    private static final java.util.Set<String> CITATION_STOP = java.util.Set.of(
            "学校", "宿舍", "学生", "规定", "可以", "使用", "进行", "以及", "或者", "需要", "属于",
            "不要", "不能", "如果", "时候", "方面", "导致", "造成", "可能", "一般", "相关", "注意",
            "违规", "违章", "电器", "用电", "安全", "管理", "要求", "具体", "发现", "应当", "不得");

    /**
     * 为速查回答挑选最贴切的依据条款：把回答文本也作为检索词，找与回答内容重叠最多的条款块，
     * 再按该块内命中位置回推条号（一个块可能跨多条），保证卡片内容与回答对得上。
     */
    private Map<String, Object> pickBestClauseForAnswer(String question, String answer) {
        String query = (answer == null ? "" : answer) + " " + question;
        Map<String, Object> search = regulationService.search(query, 12, null, true);
        List<Map<String, Object>> all = castItems(search.get("items"));
        if (all.isEmpty()) {
            return null;
        }
        List<String> keys = new ArrayList<>();
        for (String t : com.ansu.regulation.TextTokenizer.terms(answer)) {
            if (t.length() >= 2 && !GENERIC_TERMS.contains(t) && !CITATION_STOP.contains(t)) {
                keys.add(t);
            }
        }
        Map<String, Object> best = null;
        int bestHits = 0;
        int bestPos = Integer.MAX_VALUE;
        for (Map<String, Object> item : all) {
            String content = String.valueOf(item.get("content")).toLowerCase();
            int hits = 0;
            int firstPos = Integer.MAX_VALUE;
            for (String key : keys) {
                int idx = content.indexOf(key);
                if (idx >= 0) {
                    hits++;
                    if (idx < firstPos) {
                        firstPos = idx;
                    }
                }
            }
            if (hits > bestHits || (hits == bestHits && hits > 0 && firstPos < bestPos)) {
                bestHits = hits;
                bestPos = firstPos;
                best = item;
            }
        }
        if (best == null || bestHits == 0) {
            return null;
        }
        // 按命中位置回推该块内对应的条号（块可能包含多条）
        String content = String.valueOf(best.get("content"));
        String lower = content.toLowerCase();
        int pos = lower.length();
        for (String key : keys) {
            int idx = lower.indexOf(key);
            if (idx >= 0 && idx < pos) {
                pos = idx;
            }
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("第[一二三四五六七八九十百千两0-9]+条").matcher(content.substring(0, Math.max(0, pos)));
        String found = null;
        while (m.find()) {
            found = m.group();
        }
        if (found != null) {
            best.put("article_no", found);
        }
        return best;
    }

    /** 问题里除了泛词以外的实词（设备名、动作等），命中它们的条款优先。 */
    private static final java.util.Set<String> GENERIC_TERMS = java.util.Set.of(
            "宿舍", "舍内", "在宿", "可以", "以在", "我可", "我们", "我的", "违规", "规电", "电器",
            "器吗", "算违", "使用", "能用", "用吗", "规定", "定吗", "怎么", "什么", "多少", "哪些",
            "是否", "不能", "行不", "行的", "这个", "那个", "一下", "请问", "吗", "的", "了");

    /**
     * 关键词检索只按 bigram 计分，容易被「电器 / 违规 / 宿舍」这类泛词带走。
     * 这里把问题中的实词命中额外加权，让「做饭」「热得快」「吹风机」问题落到真正相关的条款上。
     */
    private List<Map<String, Object>> rerankByQuestionTerms(List<Map<String, Object>> items, String question) {
        if (items.size() <= 1) {
            return items;
        }
        List<String> keys = new ArrayList<>();
        for (String term : com.ansu.regulation.TextTokenizer.terms(question)) {
            if (!GENERIC_TERMS.contains(term) && term.length() >= 2) {
                keys.add(term);
            }
        }
        if (keys.isEmpty()) {
            return items;
        }
        List<Map<String, Object>> copy = new ArrayList<>(items);
        Map<Long, Double> adjusted = new java.util.HashMap<>();
        for (Map<String, Object> item : copy) {
            String content = String.valueOf(item.get("content")).toLowerCase();
            int hits = 0;
            for (String key : keys) {
                if (content.contains(key)) {
                    hits++;
                }
            }
            String title = String.valueOf(item.get("document_title")).toLowerCase();
            int titleHits = 0;
            for (String key : keys) {
                if (title.contains(key)) {
                    titleHits++;
                }
            }
            String questionLower = question.toLowerCase();
            int lcs = longestCommonSubstring(questionLower, title);
            double base = item.get("score") instanceof Number n ? n.doubleValue() : 0;
            long id = ((Number) item.get("chunk_id")).longValue();
            // 标题命中 + 与问题的最长公共子串加权，让设备/校名类问题落到真正对应的文档
            adjusted.put(id, base + hits * 18.0 + titleHits * 24.0 + (lcs >= 2 ? lcs * 36.0 : 0));
        }
        copy.sort((a, b) -> Double.compare(
                adjusted.get(((Number) b.get("chunk_id")).longValue()),
                adjusted.get(((Number) a.get("chunk_id")).longValue())));
        return copy;
    }

    /** 两段文字的最长公共连续子串长度（用于识别问题里点名的学校名）。 */
    private static int longestCommonSubstring(String a, String b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        int[] prev = new int[b.length() + 1];
        int best = 0;
        for (int i = 1; i <= a.length(); i++) {
            int[] cur = new int[b.length() + 1];
            for (int j = 1; j <= b.length(); j++) {
                if (a.charAt(i - 1) == b.charAt(j - 1)) {
                    cur[j] = prev[j - 1] + 1;
                    if (cur[j] > best) {
                        best = cur[j];
                    }
                }
            }
            prev = cur;
        }
        return best;
    }

    // ---------- 检索过滤与引用 ----------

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

    /** 关键词至少命中一个，或向量相似度足够高，才算相关；没有一项过线就视为未命中。 */
    private List<Map<String, Object>> filterRelevant(List<Map<String, Object>> items) {
        List<Map<String, Object>> kept = new ArrayList<>();
        for (Map<String, Object> item : items) {
            double score = item.get("score") == null ? 0 : ((Number) item.get("score")).doubleValue();
            double vector = item.get("vector_score") == null ? 0
                    : ((Number) item.get("vector_score")).doubleValue();
            int coverage = item.get("coverage") == null ? 0
                    : ((Number) item.get("coverage")).intValue();
            if (score >= 8.0 && (coverage >= 1 || vector >= 0.4)) {
                kept.add(item);
            }
            if (kept.size() >= 5) {
                break;
            }
        }
        return kept;
    }

    /** 把 cited_chunk_ids 映射成前端可直接渲染的依据列表（带版本、生效期与行内锚点）。 */
    private List<Map<String, Object>> citationsFor(List<Long> citedIds, List<Map<String, Object>> items,
                                                    String answer) {
        return citationsFor(citedIds, items, answer, null);
    }

    /** 同上；fallbackArticle 为兜底/速查回答实际引用的条号（优先于列表里的条号）。 */
    private List<Map<String, Object>> citationsFor(List<Long> citedIds, List<Map<String, Object>> items,
                                                    String answer, String fallbackArticle) {
        // 一个块可能横跨多条；如果回答点到了块内的条号，就显示那个条号，而不是块首条
        List<String> mentioned = new ArrayList<>();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("第[一二三四五六七八九十百千两0-9]+条").matcher(answer == null ? "" : answer);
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
                String label = fallbackArticle != null ? fallbackArticle
                        : (item.get("article_no") == null ? null : String.valueOf(item.get("article_no")));
                for (String article : mentioned) {
                    if (content.contains(article)) {
                        label = article;
                        break;
                    }
                }
                Map<String, Object> citation = new LinkedHashMap<>();
                citation.put("chunk_id", id);
                citation.put("document_title", item.get("document_title"));
                citation.put("article_no", label == null || label.isBlank() ? "相关条款" : label);
                citation.put("chapter", item.get("chapter"));
                citation.put("chunk_no", item.get("chunk_no"));
                citation.put("snippet", abbreviate(content, 100));
                // 完整条文：前端点击条款卡片时展开查看全文
                citation.put("content", content);
                citation.put("version", item.get("version"));
                citation.put("effective_from", dateText(item.get("effective_from")));
                citation.put("effective_to", dateText(item.get("effective_to")));
                citation.put("expired", isExpired(item.get("effective_to")));
                Integer anchor = null;
                if (label != null && !label.isBlank() && answer != null) {
                    int at = answer.indexOf(label);
                    if (at >= 0) {
                        anchor = at + label.length();
                    }
                }
                citation.put("anchor_index", anchor);
                result.add(citation);
                break;
            }
        }
        return result;
    }

    private static String dateText(Object value) {
        if (value == null) {
            return null;
        }
        LocalDate date = null;
        if (value instanceof LocalDate localDate) {
            date = localDate;
        } else if (value instanceof LocalDateTime localDateTime) {
            date = localDateTime.toLocalDate();
        } else if (value instanceof java.sql.Date sqlDate) {
            date = sqlDate.toLocalDate();
        } else if (value instanceof java.sql.Timestamp timestamp) {
            date = timestamp.toLocalDateTime().toLocalDate();
        } else {
            String raw = String.valueOf(value).trim();
            if (raw.isEmpty()) {
                return null;
            }
            try {
                return LocalDate.parse(raw.length() > 10 ? raw.substring(0, 10) : raw).toString();
            } catch (Exception ignored) {
                return raw;
            }
        }
        return date.toString();
    }

    private static boolean isExpired(Object effectiveTo) {
        String text = dateText(effectiveTo);
        if (text == null || text.length() < 10) {
            return false;
        }
        try {
            return LocalDate.parse(text.substring(0, 10)).isBefore(LocalDate.now(TimeUtil.ZONE));
        } catch (Exception ignored) {
            return false;
        }
    }

    // ---------- 日志 ----------

    private void log(UserPrincipal user, QaRouter.Decision decision, String question, Outcome outcome,
                     long latencyMs, String requestId) {
        try {
            Map<String, Object> slots = new LinkedHashMap<>();
            slots.put("chunk_ids", outcome.chunkIds());
            if (outcome.trace().get("expanded_query") != null) {
                slots.put("expanded_query", outcome.trace().get("expanded_query"));
            }
            if (decision.query() != null && !decision.query().equals(question)) {
                slots.put("rewritten_query", decision.query());
            }
            String slotsJson = json.writeValueAsString(slots);
            String cites = json.writeValueAsString(outcome.citations());
            jdbc.update("""
                    INSERT INTO qa_log
                    (user_id, dorm_id, question, intent, slots_json, hit_source, answer,
                     citations_json, latency_ms, llm_ok, request_id, created_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, user.id(), user.dormId(), question, decision.intent().code(), slotsJson,
                    normalizeHit(outcome.hitSource()), outcome.answer(), cites,
                    (int) Math.min(latencyMs, Integer.MAX_VALUE), outcome.llmOk() ? 1 : 0, requestId,
                    LocalDateTime.now(TimeUtil.ZONE));
        } catch (Exception ignored) {
            // 日志失败不影响回答
        }
    }

    /** qa_log 的 hit_source 枚举只有 rule/llm/fallback/rag。 */
    private String normalizeHit(String hitSource) {
        return switch (hitSource == null ? "" : hitSource) {
            case "rag" -> "rag";
            case "fallback" -> "fallback";
            case "rule" -> "rule";
            case "commonsense" -> "rule";
            case "llm", "chat" -> "llm";
            default -> "rag";
        };
    }

    // ---------- 工具 ----------

    private List<HistoryTurn> sanitizeHistory(List<HistoryTurn> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<HistoryTurn> cleaned = new ArrayList<>();
        for (HistoryTurn turn : raw) {
            if (turn == null || turn.content() == null || turn.content().isBlank()) {
                continue;
            }
            if (!"user".equals(turn.role()) && !"assistant".equals(turn.role())) {
                continue;
            }
            String content = turn.content().trim();
            if (content.length() > MAX_HISTORY_CHARS) {
                content = content.substring(0, MAX_HISTORY_CHARS);
            }
            cleaned.add(new HistoryTurn(turn.role(), content));
        }
        if (cleaned.size() <= MAX_HISTORY_TURNS) {
            return cleaned;
        }
        return new ArrayList<>(cleaned.subList(cleaned.size() - MAX_HISTORY_TURNS, cleaned.size()));
    }

    private static void emit(StageSink sink, String phase, String label, boolean done, long started) {
        if (sink != null) {
            sink.emit(phase, label, done, System.currentTimeMillis() - started);
        }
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