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

        // 安全应急类常识（电器着火、触电急救等）优先给常识处置，避免被“电器”等词带偏到无关条款
        var safety = CommonsenseAnswers.safetyFirst(question);
        if (safety.isPresent()) {
            return directAnswer(user, question, safety.get(), "commonsense");
        }

        // 明确的常见电器/设备短词（如「电吹风」「空气炸锅」「电脑」「暖气片」）且没有点名学校时，
        // 直接用常识速查给自然、完整的结论，避免把某校的整段违章清单念出来；
        // 点名了具体学校的问题仍走规定检索，引用该校条款。
        boolean mentionsSchool = java.util.regex.Pattern.compile("(大学|学院|学校|校区)").matcher(question).find();
        if (!mentionsSchool) {
            var repair = CommonsenseAnswers.repairGuide(question);
            if (repair.isPresent()) {
                return guideAnswer(user, question, repair.get());
            }
            var guide = CommonsenseAnswers.guide(question);
            if (guide.isPresent()) {
                return guideAnswer(user, question, guide.get());
            }
        }

        // 完全不像规定问题时（例如「今天天气怎么样」）直接对话，
        // 避免被向量相似度蹭到规定库里的无关文档。
        if (!looksLikeRegulationQuestion(question)) {
            return chatOnly(user, question);
        }

        // 口语词扩展（做饭→电饭锅/炊具/烹饪 等），只影响检索，不改展示的问题
        String expandedQuery = QueryExpander.expand(question);
        String searchQuery = expandedQuery.isEmpty() ? question : question + " " + expandedQuery;
        // 问题里点名了某所已收录学校时，优先只在该校文档里检索，避免被其他学校的清单抢走
        Long schoolDocId = matchSchoolDocument(question);
        List<Map<String, Object>> items;
        if (schoolDocId != null) {
            Map<String, Object> schoolSearch = regulationService.search(searchQuery, 6, schoolDocId, true);
            items = filterRelevant(castItems(schoolSearch.get("items")));
            if (items.isEmpty()) {
                Map<String, Object> fallbackSearch = regulationService.search(searchQuery, 6, null, true);
                items = filterRelevant(castItems(fallbackSearch.get("items")));
            }
        } else {
            Map<String, Object> search = regulationService.search(searchQuery, 6, null, true);
            items = filterRelevant(castItems(search.get("items")));
        }
        items = rerankByQuestionTerms(items, question);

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
            var composed = FriendlyAnswers.compose(question, expandedQuery,
                    String.valueOf(top.get("document_title")), articleLabel, content, content);
            answer = composed.answer();
            if (composed.article() != null && !composed.article().isBlank()) {
                articleLabel = composed.article();
            }
            hitSource = "fallback";
            citations = citationsFor(List.of(((Number) top.get("chunk_id")).longValue()), items, answer, articleLabel);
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
                    + "|宿舍|寝室|用电|热得快|吹风|电饭|电炉|电磁炉|电热|限电|限流|安全|检查|查处"
                    + "|处分|罚款|规定|条例|条款|第[一二三四五六七八九十百千两0-9]+条|充电|插座|插排|排插|插线板"
                    + "|线路|负载|电阻|电费|空调|热水器|洗衣机|熄灯|门禁"
                    // 常见电器/设备短词：让学生只打一个词也能进入规定检索与同义扩展
                    + "|电脑|笔记本|台式机|显示器|平板|手机|充电宝|充电器|电池|电动车|电瓶|平衡车|滑板车"
                    + "|暖气|取暖|电暖|暖风机|小太阳|油汀|热水壶|烧水壶|电水壶|水壶|电热杯|电热壶|热水瓶"
                    + "|火锅|煮锅|电煮锅|电饭锅|电饭煲|电压力锅|空气炸锅|炸锅|烤箱|微波炉|电饼铛|煮蛋器|蒸蛋器"
                    + "|养生壶|豆浆机|榨汁机|酸奶机|咖啡机|电熨斗|熨斗|挂烫机|烘鞋器|烘干机|干衣机|冰箱|冰柜"
                    + "|台灯|风扇|卷发棒|直发|夹板|电热毯|暖手宝|电暖宝|烤火炉|吹头发|做饭|做菜|烹饪|自炊|明火|酒精炉|卡式炉"
                    + "|吸烟|抽烟|香烟|电子烟|烟蒂|打火机|蜡烛|蚊香|电蚊香|艾灸|烧烤|煤油炉"
                    + "|饮水机|净化器|加湿器|除湿机|空气净化器|接线板|串联|私拉|乱接|电线|飞线"
                    + "|没收|暂扣|收缴|领回|热得块|热的快|电砂锅|砂锅|烤炉|面包机|三明治机|早餐机|电蒸锅|电炖锅|电热饼|热水袋|暖宝宝|蚊帐");

    private boolean looksLikeRegulationQuestion(String question) {
        return REGULATION_HINT.matcher(question).find();
    }

    /**
     * 常识速查回答：答案用自然口语，同时补一条最相关的高校条款作为可展开的依据卡片，
     * 让用户能看到原文；找不到相关条款时就不附依据，不硬凑。
     */
    private Map<String, Object> guideAnswer(UserPrincipal user, String question, String answer) {
        List<Map<String, Object>> citations = List.of();
        List<Long> chunkIds = new ArrayList<>();
        try {
            Map<String, Object> best = pickBestClauseForAnswer(question, answer);
            if (best != null) {
                long chunkId = ((Number) best.get("chunk_id")).longValue();
                chunkIds.add(chunkId);
                citations = citationsFor(List.of(chunkId), List.of(best), answer, null);
            }
        } catch (Exception ignored) {
            // 依据补充失败不影响速查回答本身
        }
        Map<String, Object> data = buildData(question, answer, "commonsense", citations, null, 0);
        log(user, question, "commonsense", answer, citations, 0, false, chunkIds, data);
        return data;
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

    /** 直接返回单条答案（常识/应急类），不检索规定。 */
    private Map<String, Object> directAnswer(UserPrincipal user, String question, String answer, String hitSource) {
        Map<String, Object> data = buildData(question, answer, hitSource, List.of(), null, 0);
        log(user, question, hitSource, answer, List.of(), 0, false, List.of(), data);
        return data;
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
        return "这个问题我暂时没有找到确切的答案。你可以换个说法再问一次，或者直接联系宿管确认。";
    }

    /** 从「XX大学/XX学院」类标题提取校名，若问题里点名了该校则返回对应文档 id。 */
    private Long matchSchoolDocument(String question) {
        try {
            List<Map<String, Object>> docs = jdbc.queryForList(
                    "SELECT id, title FROM regulation_document WHERE status = 'ready' ORDER BY id");
            java.util.regex.Pattern school = java.util.regex.Pattern
                    .compile("^([\\u4e00-\\u9fa5]{2,10}(?:大学|学院))");
            for (Map<String, Object> doc : docs) {
                String title = String.valueOf(doc.get("title"));
                java.util.regex.Matcher m = school.matcher(title);
                if (m.find() && question.contains(m.group(1))) {
                    return ((Number) doc.get("id")).longValue();
                }
            }
        } catch (Exception ignored) {
            // 识别失败时按普通检索处理
        }
        return null;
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
            // 标题命中 + 与问题的最长公共子串（如「厦门大学」「山东大学」连续 4 字）加权，
            // 让点名学校的问题优先落到该校文档，而不是别的学校清单。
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

    private List<Map<String, Object>> citationsFor(List<Long> citedIds, List<Map<String, Object>> items,
                                                    String answer) {
        return citationsFor(citedIds, items, answer, null);
    }

    /** 把 cited_chunk_ids 映射成前端可直接渲染的依据列表；fallbackArticle 为兜底回答实际引用的条号。 */
    private List<Map<String, Object>> citationsFor(List<Long> citedIds, List<Map<String, Object>> items,
                                                    String answer, String fallbackArticle) {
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
