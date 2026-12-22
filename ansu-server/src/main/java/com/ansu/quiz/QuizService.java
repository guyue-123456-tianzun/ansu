package com.ansu.quiz;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.ai.AiClient;
import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 出题、审核、发布。
 * 生成走规则模板（{@link QuestionGenerator}），出题依据是规定库的分块；
 * 发布后的卷子会被学习模块优先使用，未发布的课程仍用内置题库。
 */
@Service
public class QuizService {

    private static final Map<String, String> COURSE_LABEL = Map.of(
            "resistive", "阻性负载", "overload", "总功率", "safety", "漏电与温度", "general", "综合");

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final AiClient aiClient;

    public QuizService(JdbcTemplate jdbc, ObjectMapper json, AiClient aiClient) {
        this.jdbc = jdbc;
        this.json = json;
        this.aiClient = aiClient;
    }

    /** mode: auto（默认，先试 AI 再回退）/ ai（只用 AI，失败报错）/ rule（只用模板）。 */
    public record GenerateRequest(String courseType, Integer count, Long documentId, String mode) {
    }

    public record QuestionEdit(String stem, List<String> options, Integer answerIndex, String explanation) {
    }

    public record ReviewRequest(String action, String note) {
    }

    /** 学习模块用：发布卷里的一道题。 */
    public record PaperQuestion(String stem, List<String> options, int answerIndex,
                                String explanation, String citation) {
    }

    /** 各课程主题的关键词：用于从规定库中挑选与该课程相关的条款，避免总功率卷考到温度条款。 */
    private static final Map<String, List<String>> COURSE_KEYWORDS = Map.of(
            "resistive", List.of("阻性", "功率因数", "热得快", "电热棒", "电吹风", "吹风机", "卷发", "直发",
                    "电熨斗", "挂烫机", "电饭", "电磁炉", "空气炸锅", "电暖", "取暖器", "电热毯", "电热",
                    "自动断电", "发热电器", "发热", "电水壶", "烧水壶", "电热水壶", "大功率"),
            "overload", List.of("总功率", "功率", "分时", "功率限额", "限额", "日间", "洗漱时段", "夜间", "2800", "3000",
                    "2500", "回路", "过载", "错峰", "同时使用", "台式电脑", "饮水机", "空调", "热水器",
                    "功率转换器", "跳闸", "超功率", "超过限额", "用电功率"),
            "safety", List.of("漏电", "剩余电流", "mA", "温度达到", "90℃", "锁定", "报警", "触电", "急救",
                    "绝缘", "灭火", "火灾", "火情", "烟雾", "疏散", "燃气", "电池", "鼓包", "电动车",
                    "吸烟", "明火", "消防", "应急", "紧急"));

    private record CoursePool(List<QuestionGenerator.Clause> relevant, List<QuestionGenerator.Clause> rest) {
    }

    @Transactional
    public Map<String, Object> generate(GenerateRequest request, UserPrincipal user) {
        String courseType = request.courseType();
        if (courseType == null || !COURSE_LABEL.containsKey(courseType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "courseType 不合法");
        }
        int count = request.count() == null ? 5 : Math.max(3, Math.min(request.count(), 10));
        int total = count * 2;

        String sql = """
                SELECT c.id, c.article_no, c.chapter, c.content, d.id AS doc_id
                FROM regulation_chunk c
                JOIN regulation_document d ON d.id = c.document_id
                WHERE d.status = 'ready' AND c.content NOT LIKE '# %'
                """ + (request.documentId() == null ? "" : " AND d.id = ?") + """
                 ORDER BY c.document_id, c.chunk_no LIMIT 300
                """;
        List<Map<String, Object>> rows = request.documentId() == null
                ? jdbc.queryForList(sql)
                : jdbc.queryForList(sql, request.documentId());
        if (rows.size() < 3) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "规定库里可用的条款太少，先上传并解析一份规定");
        }

        List<QuestionGenerator.Clause> clauses = new ArrayList<>();
        List<Long> docIds = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            clauses.add(new QuestionGenerator.Clause(
                    ((Number) row.get("id")).longValue(),
                    row.get("article_no") == null ? null : String.valueOf(row.get("article_no")),
                    row.get("chapter") == null ? null : String.valueOf(row.get("chapter")),
                    String.valueOf(row.get("content"))));
            long docId = ((Number) row.get("doc_id")).longValue();
            if (!docIds.contains(docId)) {
                docIds.add(docId);
            }
        }

        java.util.Random rnd = new java.util.Random(System.nanoTime());
        // 最近出过的题干：生成时优先避开，保证每次生成不一样或很少重复
        Set<String> excludeStems = loadRecentStems();
        CoursePool pool = rankClausesForCourse(clauses, courseType, rnd);
        List<QuestionGenerator.Clause> primary = pickPrimaryClauses(pool, count);

        String mode = request.mode() == null ? "auto" : request.mode();
        List<QuestionGenerator.Candidate> candidates = new ArrayList<>();
        String generator = "rule-template";
        String fallbackReason = null;
        long aiLatency = 0;

        if (!"rule".equals(mode)) {
            List<QuestionGenerator.Clause> aiClauses = new ArrayList<>(primary);
            java.util.Collections.shuffle(aiClauses, rnd);
            if (aiClauses.size() > 16) {
                aiClauses = new ArrayList<>(aiClauses.subList(0, 16));
            }
            List<Map<String, Object>> payload = new ArrayList<>();
            for (QuestionGenerator.Clause clause : aiClauses) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("chunk_id", clause.chunkId());
                item.put("article_no", clause.article());
                item.put("chapter", clause.chapter());
                item.put("content", clause.content());
                payload.add(item);
            }
            // 模型输出会有少量被校验丢弃，多要几道再择优
            int ask = Math.min(16, total + 4);
            List<String> excludeList = new ArrayList<>(excludeStems);
            if (excludeList.size() > 60) {
                excludeList = excludeList.subList(excludeList.size() - 60, excludeList.size());
            }
            var ai = aiClient.generateQuiz(courseType, payload, ask, excludeList);
            if (ai.isPresent()) {
                AiClient.AiResult result = ai.get();
                aiLatency = result.latencyMs();
                Map<Long, String> contentById = new LinkedHashMap<>();
                for (QuestionGenerator.Clause clause : aiClauses) {
                    contentById.put(clause.chunkId(), clause.content());
                }
                for (AiClient.AiQuestion q : result.questions()) {
                    if (excludeStems.contains(QuestionGenerator.normalizeStem(q.stem()))) {
                        continue;
                    }
                    QuestionGenerator.Candidate candidate = new QuestionGenerator.Candidate(
                            q.stem(), q.options(), q.answerIndex(), q.explanation(), q.sourceQuote(),
                            q.difficulty(), q.topic(), q.sourceChunkId(),
                            new ArrayList<>(q.flags() == null ? List.of() : q.flags()));
                    QuestionGenerator.Candidate checked = QuestionGenerator.validate(
                            candidate, contentById.getOrDefault(q.sourceChunkId(), ""));
                    if (checked != null) {
                        candidates.add(checked);
                    }
                }
                candidates = QuestionGenerator.dedupe(candidates);
                if (candidates.size() >= total) {
                    generator = result.model();
                } else {
                    fallbackReason = "AI 只返回 " + candidates.size() + " 道可用题，回退模板";
                    candidates.clear();
                }
            } else {
                fallbackReason = "AI 侧车不可用或未配置密钥，回退模板";
            }
        }

        if (candidates.size() < total) {
            candidates = buildRuleCandidates(primary, clauses, courseType, total, excludeStems, rnd);
            generator = "rule-template";
        }
        if ("ai".equals(mode) && "rule-template".equals(generator)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    fallbackReason == null ? "AI 生成失败" : fallbackReason);
        }
        if (candidates.size() < total) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "只生成了 " + candidates.size() + " 道可用题目，不足以组成 A/B 两卷");
        }

        // 难度配比 + A/B 分卷 + 答案位置轮转，避免整卷难度失衡或正确项集中在同一位置
        candidates = QuestionGenerator.balance(candidates, total);
        if (candidates.size() < total) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "可用题目不足 " + total + " 道，无法同时生成 A/B 卷，可减少题量或补充规定");
        }

        long paperA = createPaper(courseType, "A", candidates.subList(0, count), docIds, count, user, generator);
        long paperB = createPaper(courseType, "B", candidates.subList(count, total), docIds, count, user, generator);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("course_type", courseType);
        data.put("paper_a_id", paperA);
        data.put("paper_b_id", paperB);
        data.put("question_count", count);
        data.put("source_documents", docIds);
        data.put("generator", generator);
        data.put("ai_latency_ms", aiLatency);
        data.put("fallback_reason", fallbackReason);
        Map<String, Integer> mix = new LinkedHashMap<>();
        for (String level : List.of("easy", "medium", "hard")) {
            mix.put(level, 0);
        }
        for (QuestionGenerator.Candidate c : candidates) {
            mix.merge(c.difficulty(), 1, Integer::sum);
        }
        data.put("difficulty_mix", mix);
        return data;
    }

    private Set<String> loadRecentStems() {
        Set<String> stems = new java.util.LinkedHashSet<>();
        try {
            List<String> rows = jdbc.queryForList(
                    "SELECT stem FROM quiz_question ORDER BY id DESC LIMIT 600", String.class);
            for (String stem : rows) {
                stems.add(QuestionGenerator.normalizeStem(stem));
            }
        } catch (Exception ignored) {
            // 读取历史题目失败时不影响生成
        }
        return stems;
    }

    /** 按课程主题给条款打分：命中关键词的进 related，其余进 rest；综合课程全部随机打散。 */
    private CoursePool rankClausesForCourse(List<QuestionGenerator.Clause> all,
                                            String courseType, java.util.Random rnd) {
        List<QuestionGenerator.Clause> copy = new ArrayList<>(all);
        java.util.Collections.shuffle(copy, rnd);
        if ("general".equals(courseType)) {
            return new CoursePool(copy, List.of());
        }
        List<String> keywords = COURSE_KEYWORDS.getOrDefault(courseType, List.of());
        List<QuestionGenerator.Clause> hit = new ArrayList<>();
        List<QuestionGenerator.Clause> rest = new ArrayList<>();
        Map<Long, Double> scores = new LinkedHashMap<>();
        for (QuestionGenerator.Clause clause : copy) {
            String content = clause.content();
            double score = 0;
            for (String kw : keywords) {
                int idx = content.indexOf(kw);
                if (idx >= 0) {
                    int occurrences = 1;
                    int from = idx + kw.length();
                    while (from < content.length()) {
                        int next = content.indexOf(kw, from);
                        if (next < 0) {
                            break;
                        }
                        occurrences++;
                        from = next + kw.length();
                    }
                    score += 1.5 + Math.min(2, occurrences - 1);
                }
            }
            // 轻微随机扰动，避免每次总是同一批边界条款
            score += rnd.nextDouble() * 0.6;
            scores.put(clause.chunkId(), score);
            if (content != null && score >= 2.5) {
                hit.add(clause);
            } else {
                rest.add(clause);
            }
        }
        hit.sort((a, b) -> Double.compare(scores.getOrDefault(b.chunkId(), 0.0), scores.getOrDefault(a.chunkId(), 0.0)));
        java.util.Collections.shuffle(hit, rnd);
        // rest 也按相关度从高到低排序，后续补位时优先用最接近主题的条款
        rest.sort((a, b) -> Double.compare(scores.getOrDefault(b.chunkId(), 0.0), scores.getOrDefault(a.chunkId(), 0.0)));
        return new CoursePool(hit, rest);
    }

    /** 取本次出题使用的条款池：只用与课程相关的条款；相关条款过少时才按相关度补位。 */
    private List<QuestionGenerator.Clause> pickPrimaryClauses(CoursePool pool, int count) {
        int maxPrimary = Math.max(18, count * 3);
        List<QuestionGenerator.Clause> chosen = new ArrayList<>();
        for (QuestionGenerator.Clause clause : pool.relevant()) {
            if (chosen.size() >= maxPrimary) {
                break;
            }
            chosen.add(clause);
        }
        java.util.List<QuestionGenerator.Clause> rest = new ArrayList<>(pool.rest());
        // 相关条款本身够 6 条以上就不掺无关条款；不足 6 条时才用最接近主题的条款补齐，保证能出题
        while (chosen.size() < 6 && !rest.isEmpty()) {
            chosen.add(rest.remove(0));
        }
        return chosen;
    }

    /** 规则出题：相关条款 + 常识题补充，每次随机抽取并避开近期已出题干；耗尽时优先在同一课程范围内复用，避免串题。 */
    private List<QuestionGenerator.Candidate> buildRuleCandidates(List<QuestionGenerator.Clause> primary,
                                                                  List<QuestionGenerator.Clause> all,
                                                                  String courseType, int total,
                                                                  Set<String> excludeStems,
                                                                  java.util.Random rnd) {
        List<QuestionGenerator.Candidate> merged = new ArrayList<>();
        Set<String> used = new java.util.LinkedHashSet<>();

        // 1) 课程常识题：每次约占 20%，只从本课程常识池抽取
        int commonTarget = Math.max(1, Math.round(total * 0.2f));
        List<QuestionGenerator.Candidate> commons = new ArrayList<>(CommonSenseQuestions.poolFor(courseType, rnd));
        commons.removeIf(c -> excludeStems.contains(QuestionGenerator.normalizeStem(c.stem())));
        commons = QuestionGenerator.dedupe(commons);
        List<QuestionGenerator.Candidate> commonsRaw = new ArrayList<>(CommonSenseQuestions.poolFor(courseType, rnd));
        if (commons.isEmpty()) {
            commons = new ArrayList<>(commonsRaw);
        }
        for (QuestionGenerator.Candidate c : commons) {
            if (merged.size() >= commonTarget) {
                break;
            }
            if (used.add(QuestionGenerator.normalizeStem(c.stem()))) {
                merged.add(c);
            }
        }

        // 2) 相关条款规则题（避开历史重复）
        int maxPool = Math.max(total * 2, total + 6);
        List<QuestionGenerator.Candidate> rule = new ArrayList<>(QuestionGenerator.generate(
                primary, total * 3, excludeStems, rnd, courseType));
        rule = QuestionGenerator.dedupe(rule);
        for (QuestionGenerator.Candidate c : rule) {
            if (merged.size() >= maxPool) {
                break;
            }
            String key = QuestionGenerator.normalizeStem(c.stem());
            if (!excludeStems.contains(key) && used.add(key)) {
                merged.add(c);
            }
        }

        // 3) 相关条款池的历史题已刷完：允许在本课程条款内复用，仍不跨课程
        if (merged.size() < total) {
            List<QuestionGenerator.Candidate> retry = QuestionGenerator.generate(
                    primary, total * 3, Set.of(), rnd, courseType);
            for (QuestionGenerator.Candidate c : retry) {
                if (merged.size() >= maxPool) {
                    break;
                }
                String key = QuestionGenerator.normalizeStem(c.stem());
                if (used.add(key)) {
                    merged.add(c);
                }
            }
        }

        // 4) 仍不足时用本课程常识题兜底（复用）
        for (QuestionGenerator.Candidate c : commonsRaw) {
            if (merged.size() >= total) {
                break;
            }
            if (used.add(QuestionGenerator.normalizeStem(c.stem()))) {
                merged.add(c);
            }
        }
        for (QuestionGenerator.Candidate c : commonsRaw) {
            if (merged.size() >= total) {
                break;
            }
            String key = QuestionGenerator.normalizeStem(c.stem());
            if (used.add(key)) {
                merged.add(c);
            }
        }

        // 5) 最后才用其它条款补齐，保证功能不至于完全出不了题
        if (merged.size() < total) {
            List<QuestionGenerator.Clause> rest = new ArrayList<>(all);
            rest.removeAll(primary);
            java.util.Collections.shuffle(rest, rnd);
            if (!rest.isEmpty()) {
                Set<String> moreExclude = new java.util.LinkedHashSet<>(excludeStems);
                for (QuestionGenerator.Candidate c : merged) {
                    moreExclude.add(QuestionGenerator.normalizeStem(c.stem()));
                }
                List<QuestionGenerator.Candidate> extra = QuestionGenerator.generate(
                        rest, total * 3, moreExclude, rnd, courseType);
                for (QuestionGenerator.Candidate c : extra) {
                    if (merged.size() >= total) {
                        break;
                    }
                    if (used.add(QuestionGenerator.normalizeStem(c.stem()))) {
                        merged.add(c);
                    }
                }
            }
        }
        return merged;
    }

    private long createPaper(String courseType, String variant,
                             List<QuestionGenerator.Candidate> candidates, List<Long> docIds,
                             int count, UserPrincipal user, String generator) {
        String engine = "rule-template".equals(generator) ? "规则生成" : "AI 生成";
        String title = COURSE_LABEL.get(courseType) + " · " + variant + " 卷（" + engine + "）";
        String docJson = writeJson(docIds);
        jdbc.update("""
                INSERT INTO quiz_paper
                (school_id, course_type, title, variant, document_set_json, status, gen_by, model,
                 prompt_version, created_by)
                VALUES (1, ?, ?, ?, ?, 'draft', 'rag', ?, ?, ?)
                """, courseType, title, variant, docJson, generator,
                "rule-template".equals(generator) ? "rule-v1" : "quiz-prompt-v1", user.id());
        Long paperId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);

        int no = 1;
        for (QuestionGenerator.Candidate candidate : candidates) {
            QuestionGenerator.Candidate rotated = QuestionGenerator.rotate(candidate, no - 1);
            String status = rotated.flags().isEmpty() ? "passed" : "pending";
            jdbc.update("""
                    INSERT INTO quiz_question
                    (paper_id, question_no, type, stem, options_json, answer_json, explanation,
                     source_chunk_ids_json, source_quotes_json, difficulty, topic,
                     validation_status, validation_flags_json)
                    VALUES (?, ?, 'single', ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, paperId, no++, rotated.stem(),
                    writeJson(rotated.options()),
                    writeJson(List.of(rotated.answerIndex())),
                    rotated.explanation(),
                    writeJson(List.of(rotated.chunkId())),
                    writeJson(List.of(rotated.sourceQuote())),
                    rotated.difficulty(), rotated.topic(), status, writeJson(rotated.flags()));
        }
        return paperId;
    }

    public List<Map<String, Object>> list(String status) {
        String where = status == null || status.isBlank() ? "" : " WHERE p.status = ?";
        String sql = """
                SELECT p.id, p.course_type, p.title, p.variant, p.status, p.gen_by, p.model,
                       p.created_at, p.published_at,
                       (SELECT COUNT(*) FROM quiz_question q WHERE q.paper_id = p.id) AS total,
                       (SELECT COUNT(*) FROM quiz_question q WHERE q.paper_id = p.id AND q.validation_status = 'approved') AS approved
                FROM quiz_paper p
                """ + where + " ORDER BY p.id DESC LIMIT 60";
        List<Map<String, Object>> rows = status == null || status.isBlank()
                ? jdbc.queryForList(sql) : jdbc.queryForList(sql, status);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ((Number) row.get("id")).longValue());
            item.put("course_type", String.valueOf(row.get("course_type")));
            item.put("course_label", COURSE_LABEL.getOrDefault(String.valueOf(row.get("course_type")), "综合"));
            item.put("title", String.valueOf(row.get("title")));
            item.put("variant", String.valueOf(row.get("variant")));
            item.put("status", String.valueOf(row.get("status")));
            item.put("gen_by", String.valueOf(row.get("gen_by")));
            item.put("model", row.get("model") == null ? null : String.valueOf(row.get("model")));
            item.put("total", ((Number) row.get("total")).intValue());
            item.put("approved", ((Number) row.get("approved")).intValue());
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            item.put("published_at", TimeUtil.iso(TimeUtil.toLocal(row.get("published_at"))));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> detail(long paperId) {
        List<Map<String, Object>> papers = jdbc.queryForList("""
                SELECT id, course_type, title, variant, status, gen_by, model, prompt_version,
                       document_set_json, created_at, published_at, reviewed_by
                FROM quiz_paper WHERE id = ?
                """, paperId);
        if (papers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "试卷不存在");
        }
        Map<String, Object> row = papers.get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", ((Number) row.get("id")).longValue());
        data.put("course_type", String.valueOf(row.get("course_type")));
        data.put("course_label", COURSE_LABEL.getOrDefault(String.valueOf(row.get("course_type")), "综合"));
        data.put("title", String.valueOf(row.get("title")));
        data.put("variant", String.valueOf(row.get("variant")));
        data.put("status", String.valueOf(row.get("status")));
        data.put("gen_by", String.valueOf(row.get("gen_by")));
        data.put("model", row.get("model") == null ? null : String.valueOf(row.get("model")));
        data.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
        data.put("published_at", TimeUtil.iso(TimeUtil.toLocal(row.get("published_at"))));

        List<Map<String, Object>> questionRows = jdbc.queryForList("""
                SELECT id, question_no, stem, options_json, answer_json, explanation,
                       source_chunk_ids_json, source_quotes_json, difficulty, topic,
                       validation_status, validation_flags_json
                FROM quiz_question WHERE paper_id = ? ORDER BY question_no
                """, paperId);
        List<Map<String, Object>> questions = new ArrayList<>();
        for (Map<String, Object> q : questionRows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ((Number) q.get("id")).longValue());
            item.put("question_no", ((Number) q.get("question_no")).intValue());
            item.put("stem", String.valueOf(q.get("stem")));
            item.put("options", readJsonList(String.valueOf(q.get("options_json"))));
            List<Integer> answers = readJsonInts(String.valueOf(q.get("answer_json")));
            item.put("answer_index", answers.isEmpty() ? 0 : answers.get(0));
            item.put("explanation", q.get("explanation") == null ? null : String.valueOf(q.get("explanation")));
            List<String> quotes = readJsonList(String.valueOf(q.get("source_quotes_json")));
            item.put("source_quote", quotes.isEmpty() ? null : quotes.get(0));
            item.put("difficulty", String.valueOf(q.get("difficulty")));
            item.put("topic", q.get("topic") == null ? null : String.valueOf(q.get("topic")));
            item.put("validation_status", String.valueOf(q.get("validation_status")));
            item.put("flags", readJsonList(String.valueOf(q.get("validation_flags_json"))));
            questions.add(item);
        }
        data.put("questions", questions);
        return data;
    }

    public Map<String, Object> editQuestion(long questionId, QuestionEdit edit, UserPrincipal user) {
        if (edit.options() == null || edit.options().size() != 4) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "需要 4 个选项");
        }
        if (edit.answerIndex() == null || edit.answerIndex() < 0 || edit.answerIndex() > 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "answerIndex 需在 0-3");
        }
        if (edit.stem() == null || edit.stem().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "题干不能为空");
        }
        int updated = jdbc.update("""
                UPDATE quiz_question
                SET stem = ?, options_json = ?, answer_json = ?, explanation = ?,
                    edited_by = ?, validation_status = 'pending', validation_flags_json = '[]'
                WHERE id = ?
                """, edit.stem().trim(), writeJson(edit.options()), writeJson(List.of(edit.answerIndex())),
                edit.explanation(), user.id(), questionId);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "题目不存在");
        }
        return Map.of("id", questionId, "validation_status", "pending");
    }

    public Map<String, Object> review(long questionId, ReviewRequest request, UserPrincipal user) {
        String action = request.action();
        if (!List.of("approved", "rejected").contains(action)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "action 只支持 approved / rejected");
        }
        if ("rejected".equals(action) && (request.note() == null || request.note().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "驳回需要填写原因");
        }
        String status = "approved".equals(action) ? "approved" : "failed";
        String flags = "rejected".equals(action) ? writeJson(List.of("人工驳回：" + request.note().trim())) : "[]";
        int updated = jdbc.update("""
                UPDATE quiz_question SET validation_status = ?, validation_flags_json = ?, edited_by = ?
                WHERE id = ?
                """, status, flags, user.id(), questionId);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "题目不存在");
        }
        return Map.of("id", questionId, "validation_status", status);
    }

    @Transactional
    public Map<String, Object> publish(long paperId, UserPrincipal user) {
        List<Map<String, Object>> papers = jdbc.queryForList("""
                SELECT id, course_type, variant, status FROM quiz_paper WHERE id = ?
                """, paperId);
        if (papers.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "试卷不存在");
        }
        Map<String, Object> paper = papers.get(0);
        if ("published".equals(String.valueOf(paper.get("status")))) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "该卷已发布");
        }
        Map<String, Object> counts = jdbc.queryForMap("""
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN validation_status = 'approved' THEN 1 ELSE 0 END) AS approved
                FROM quiz_question WHERE paper_id = ?
                """, paperId);
        int total = ((Number) counts.get("total")).intValue();
        int approved = counts.get("approved") == null ? 0 : ((Number) counts.get("approved")).intValue();
        if (total < 5) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "试卷题目不足 5 道");
        }
        if (approved < total) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "还有 " + (total - approved) + " 道题未通过审核");
        }

        String courseType = String.valueOf(paper.get("course_type"));
        String variant = String.valueOf(paper.get("variant"));
        jdbc.update("""
                UPDATE quiz_paper SET status = 'retired'
                WHERE school_id = 1 AND course_type = ? AND variant = ? AND status = 'published'
                """, courseType, variant);
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("""
                UPDATE quiz_paper SET status = 'published', published_at = ?, reviewed_by = ?
                WHERE id = ?
                """, now, user.id(), paperId);
        return Map.of("id", paperId, "status", "published", "course_type", courseType, "variant", variant);
    }

    public Map<String, Object> retire(long paperId) {
        int updated = jdbc.update("UPDATE quiz_paper SET status = 'retired' WHERE id = ?", paperId);
        if (updated == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "试卷不存在");
        }
        return Map.of("id", paperId, "status", "retired");
    }

    /** 学习模块用：某课程某卷别当前发布的 5 道题；没有则返回 null。 */
    public List<PaperQuestion> publishedQuestions(String courseType, String variant) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT q.stem, q.options_json, q.answer_json, q.explanation, q.source_quotes_json
                FROM quiz_paper p
                JOIN quiz_question q ON q.paper_id = p.id
                WHERE p.school_id = 1 AND p.course_type = ? AND p.variant = ?
                  AND p.status = 'published' AND q.validation_status = 'approved'
                ORDER BY q.question_no
                """, courseType, variant);
        if (rows.size() < 5) {
            return null;
        }
        List<PaperQuestion> result = new ArrayList<>();
        for (Map<String, Object> row : rows.subList(0, 5)) {
            List<String> options = readJsonList(String.valueOf(row.get("options_json")));
            List<Integer> answers = readJsonInts(String.valueOf(row.get("answer_json")));
            List<String> quotes = readJsonList(String.valueOf(row.get("source_quotes_json")));
            if (options.size() != 4 || answers.isEmpty()) {
                return null;
            }
            result.add(new PaperQuestion(String.valueOf(row.get("stem")), options, answers.get(0),
                    row.get("explanation") == null ? "" : String.valueOf(row.get("explanation")),
                    quotes.isEmpty() ? "" : quotes.get(0)));
        }
        return result;
    }

    private String writeJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException("JSON 序列化失败", e);
        }
    }

    private List<String> readJsonList(String raw) {
        try {
            return json.readValue(raw, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<Integer> readJsonInts(String raw) {
        try {
            return json.readValue(raw, new TypeReference<List<Integer>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }
}
