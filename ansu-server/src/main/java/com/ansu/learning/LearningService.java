package com.ansu.learning;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;
import com.ansu.dashboard.QueryService;
import com.ansu.quiz.QuizService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class LearningService {

    private static final int PASS_SCORE = 80;
    private static final int CREDIT_DELTA = 3;
    private static final int MONTH_CAP = 6;
    /** 每条告警每门课最多 2 次测验（与 learning_record.attempt_no CHECK 一致）。 */
    private static final int MAX_ATTEMPTS = 2;

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final QueryService queryService;
    private final QuizService quizService;
    private final Map<String, Course> courses = new LinkedHashMap<>();

    /** 题目与知识点：按 课程:卷 顺序对应 5 道题，统计只做展示，不落库。 */
    private static final Map<String, String[]> TOPICS = Map.of(
            "L-RES-01:A", new String[]{"识别特征", "判定依据", "判定依据", "处置与申诉", "处置与申诉"},
            "L-RES-01:B", new String[]{"识别特征", "识别特征", "判定依据", "处置与申诉", "处置与申诉"},
            "L-PWR-01:A", new String[]{"超限与回路", "功率与分时", "功率与分时", "夜间与错峰", "夜间与错峰"},
            "L-PWR-01:B", new String[]{"超限与回路", "超限与回路", "功率与分时", "夜间与错峰", "夜间与错峰"},
            "L-SAFE-01:A", new String[]{"漏保与阈值", "急救与处置", "急救与处置", "等级与检查", "等级与检查"},
            "L-SAFE-01:B", new String[]{"漏保与阈值", "急救与处置", "急救与处置", "等级与检查", "等级与检查"}
    );

    public LearningService(JdbcTemplate jdbc, ObjectMapper json, QueryService queryService,
                           QuizService quizService) {
        this.jdbc = jdbc;
        this.json = json;
        this.queryService = queryService;
        this.quizService = quizService;
        initCourses();
    }

    public record Section(String title, String content) {
    }

    public record Question(String stem, List<String> options, int answerIndex,
                           String explanation, String citation) {
    }

    /** 同一课程蓝图下的 A/B 两套卷：题目不同、覆盖同一组知识点。 */
    public record Paper(String variant, List<Question> questions) {
    }

    public record Course(String id, String title, String type, List<Section> sections,
                         Paper paperA, Paper paperB) {
        public Paper paper(int attemptNo) {
            return attemptNo <= 1 ? paperA : paperB;
        }
    }

    public record CompleteRequest(Long alertId, String courseId, List<Integer> answers, Integer attemptNo) {
    }

    public Map<String, Object> task(UserPrincipal student, long alertId) {
        Map<String, Object> alert = alert(student, alertId);
        Course course = courseFor(String.valueOf(alert.get("alert_type")));
        int attempt = nextAttempt(student.id(), course.id(), alertId);
        Selected selected = paperFor(course, attempt);
        Paper paper = selected.paper();

        List<Map<String, Object>> questions = new ArrayList<>();
        int no = 1;
        for (Question q : paper.questions()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("no", no++);
            item.put("type", "single");
            item.put("stem", q.stem());
            item.put("options", q.options());
            questions.add(item);
        }

        List<Map<String, Object>> material = new ArrayList<>();
        for (Section section : course.sections()) {
            material.add(Map.of("title", section.title(), "content", section.content()));
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("alert_id", alertId);
        data.put("course_id", course.id());
        data.put("title", course.title());
        data.put("material", material);
        data.put("questions", questions);
        data.put("pass_score", PASS_SCORE);
        data.put("attempt_no", attempt);
        data.put("max_attempts", MAX_ATTEMPTS);
        data.put("remaining_attempts",
                Math.max(0, MAX_ATTEMPTS - attemptsUsed(student.id(), course.id(), alertId)));
        data.put("dorm_status", alert.get("dorm_status") == null
                ? "normal" : String.valueOf(alert.get("dorm_status")));
        data.put("violation_count", ((Number) alert.get("violation_count")).intValue());
        data.put("paper_variant", paper.variant());
        data.put("paper_source", selected.source());
        data.put("credit_delta", CREDIT_DELTA);
        data.put("month_credit", monthCredit(((Number) alert.get("dorm_id")).longValue(), LocalDateTime.now(TimeUtil.ZONE)));
        data.put("time_limit_s", 600);
        return data;
    }

    @Transactional
    public Map<String, Object> complete(UserPrincipal student, CompleteRequest request) {
        if (request.alertId() == null || request.answers() == null || request.answers().size() != 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "需要 5 个答案");
        }
        Map<String, Object> alert = alert(student, request.alertId());
        Course course = courseFor(String.valueOf(alert.get("alert_type")));
        if (!course.id().equals(request.courseId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "courseId 与告警类型不匹配");
        }
        int attempt = request.attemptNo() == null ? 1 : request.attemptNo();
        if (attempt < 1 || attempt > MAX_ATTEMPTS) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "只允许两次测验");
        }

        long dormId = ((Number) alert.get("dorm_id")).longValue();
        String runId = alert.get("demo_run_id") == null ? null : String.valueOf(alert.get("demo_run_id"));
        int violationCount = ((Number) alert.get("violation_count")).intValue();
        List<Map<String, Object>> dormRows = jdbc.queryForList(
                "SELECT status, restore_mode FROM dorm WHERE id = ?", dormId);
        String dormStatus = dormRows.isEmpty() ? "normal" : String.valueOf(dormRows.get(0).get("status"));
        String restoreMode = dormRows.isEmpty() || dormRows.get(0).get("restore_mode") == null
                ? null : String.valueOf(dormRows.get(0).get("restore_mode"));
        if ("locked".equals(dormStatus)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "宿舍锁定中，学习不能解锁，请联系管理员");
        }
        if (violationCount >= 3 && !"learning".equals(restoreMode)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "第 3 次违规学习不能解锁");
        }

        Selected selected = paperFor(course, attempt);
        Paper paper = selected.paper();
        List<Map<String, Object>> review = new ArrayList<>();
        Map<String, int[]> topicAgg = new LinkedHashMap<>();
        int score = 0;
        for (int i = 0; i < 5; i++) {
            Question q = paper.questions().get(i);
            String topic = topicFrom(selected, i);
            int chosen = request.answers().get(i) == null ? -1 : request.answers().get(i);
            boolean correct = chosen == q.answerIndex();
            if (correct) {
                score += 20;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("no", i + 1);
            item.put("stem", q.stem());
            item.put("chosen", chosen);
            item.put("correct", q.answerIndex());
            item.put("chosen_text", chosen >= 0 && chosen < q.options().size() ? q.options().get(chosen) : "未作答");
            item.put("correct_text", q.options().get(q.answerIndex()));
            item.put("is_correct", correct);
            item.put("explanation", q.explanation());
            item.put("citation", q.citation());
            item.put("topic", topic);
            review.add(item);
            int[] agg = topicAgg.computeIfAbsent(topic, key -> new int[2]);
            agg[0]++;
            if (correct) {
                agg[1]++;
            }
        }
        boolean passed = score >= PASS_SCORE;
        List<Map<String, Object>> topics = topicSummary(topicAgg);
        Map<String, Object> previous = previousAttempt(student.id(), request.alertId(), course.id(),
                attempt, score, topics);

        String idem = "learning:" + request.alertId() + ":" + course.id() + ":" + attempt;
        List<Long> existing = jdbc.query("SELECT id FROM learning_record WHERE idempotency_key = ?",
                (rs, rowNum) -> rs.getLong(1), idem);
        if (!existing.isEmpty()) {
            // 幂等重放：本次调用没有再改宿舍，dorm_status 回读真实值，
            // restored 只有在通过且宿舍确实回到 normal 时才为 true。
            String replayStatus = currentDormStatus(dormId);
            boolean replayRestored = passed && "normal".equals(replayStatus);
            return result(score, passed, attempt, paper.variant(), selected.source(), 0,
                    currentCredit(dormId), nextAction(passed, attempt, replayRestored), null, true,
                    review, topics, previous, monthCredit(dormId, LocalDateTime.now(TimeUtil.ZONE)),
                    replayStatus, replayRestored);
        }

        String answersJson;
        String topicsJson;
        try {
            answersJson = json.writeValueAsString(request.answers());
            topicsJson = json.writeValueAsString(topics);
        } catch (Exception e) {
            throw new IllegalStateException("答案序列化失败", e);
        }
        String certificate = passed
                ? "cert_" + LocalDateTime.now(TimeUtil.ZONE).format(DateTimeFormatter.BASIC_ISO_DATE)
                    + "_" + dormId
                : null;

        jdbc.update("""
                INSERT INTO learning_record
                (user_id, dorm_id, alert_id, course_id, course_type, paper_variant, score, answers_json,
                 topics_json, passed, attempt_no, certificate_id, material_viewed, idempotency_key)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 1, ?)
                """, student.id(), dormId, request.alertId(), course.id(), course.type(),
                paper.variant(), score, answersJson, topicsJson, passed ? 1 : 0, attempt, certificate, idem);

        Long recordId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        int creditDelta = 0;
        /** 只有本次提交真正把宿舍写回 normal 时才置 true。 */
        boolean restoredByThisSubmit = false;

        if (passed) {
            if (violationCount <= 1 || "learning".equals(restoreMode)) {
                queryService.forceLowPower(dormId, now, runId);
                jdbc.update("""
                        UPDATE dorm SET status = 'normal', active_alert_id = NULL,
                            restore_mode = NULL, updated_at = ?
                        WHERE id = ?
                        """, now, dormId);
                jdbc.update("UPDATE alert_log SET status = 'resolved', resolved_at = COALESCE(resolved_at, ?) WHERE id = ?",
                        now, request.alertId());
                creditDelta = awardLearningCredit(dormId, course.id(), recordId, now);
                restoredByThisSubmit = true;
            } else {
                jdbc.update("UPDATE alert_log SET status = 'reviewing' WHERE id = ?", request.alertId());
            }
            jdbc.update("""
                    INSERT IGNORE INTO action_log
                    (subject_type, subject_id, action, actor_type, actor_id, ts, detail_json, request_id, idempotency_key)
                    VALUES ('learning', ?, 'learning_passed', 'student', ?, ?, '{}', ?, ?)
                    """, recordId, student.id(), now, "learning-" + recordId, "learning_pass:" + recordId);
        } else {
            if (attempt == 1) {
                jdbc.update("""
                        INSERT IGNORE INTO action_log
                        (subject_type, subject_id, action, actor_type, actor_id, ts, detail_json, request_id, idempotency_key)
                        VALUES ('learning', ?, 'learning_failed', 'student', ?, ?, '{}', ?, ?)
                        """, recordId, student.id(), now, "learning-" + recordId, "learning_fail:" + recordId);
            } else {
                jdbc.update("UPDATE alert_log SET status = 'reviewing' WHERE id = ?", request.alertId());
            }
        }

        String dormStatusAfter = currentDormStatus(dormId);
        boolean restored = restoredByThisSubmit && "normal".equals(dormStatusAfter);
        return result(score, passed, attempt, paper.variant(), selected.source(), creditDelta,
                currentCredit(dormId), nextAction(passed, attempt, restored), certificate, false,
                review, topics, previous, monthCredit(dormId, now), dormStatusAfter, restored);
    }

    public List<Map<String, Object>> records(long dormId) {
        return jdbc.queryForList("""
                SELECT id, alert_id, course_id, paper_variant, score, passed, attempt_no, credit_awarded,
                       certificate_id, completed_at
                FROM learning_record WHERE dorm_id = ? ORDER BY id DESC LIMIT 50
                """, dormId);
    }

    /** 本月学习加分进度：每课每月一次 +3，每月最多 +6。 */
    public Map<String, Object> monthCredit(long dormId, LocalDateTime now) {
        LocalDateTime monthStart = now.withDayOfMonth(1).toLocalDate().atStartOfDay();
        Integer awarded = jdbc.queryForObject("""
                SELECT COALESCE(SUM(delta), 0) FROM credit_ledger
                WHERE dorm_id = ? AND reason = 'learning' AND created_at >= ?
                """, Integer.class, dormId, monthStart);
        int used = awarded == null ? 0 : awarded;
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("awarded", used);
        data.put("cap", MONTH_CAP);
        data.put("remaining", Math.max(0, MONTH_CAP - used));
        return data;
    }

    private int awardLearningCredit(long dormId, String courseId, long recordId, LocalDateTime now) {
        String month = now.format(DateTimeFormatter.ofPattern("yyyy-MM"));
        String idem = "learning_credit:" + dormId + ":" + courseId + ":" + month;
        List<Long> existing = jdbc.query("SELECT id FROM credit_ledger WHERE idempotency_key = ?",
                (rs, rowNum) -> rs.getLong(1), idem);
        if (!existing.isEmpty()) {
            return 0;
        }
        LocalDateTime monthStart = now.withDayOfMonth(1).toLocalDate().atStartOfDay();
        Integer awarded = jdbc.queryForObject("""
                SELECT COALESCE(SUM(delta), 0) FROM credit_ledger
                WHERE dorm_id = ? AND reason = 'learning' AND created_at >= ?
                """, Integer.class, dormId, monthStart);
        int remaining = Math.max(0, MONTH_CAP - (awarded == null ? 0 : awarded));
        if (remaining <= 0) {
            return 0;
        }
        int delta = Math.min(CREDIT_DELTA, remaining);
        int before = currentCredit(dormId);
        int after = Math.min(100, before + delta);
        jdbc.update("""
                INSERT INTO credit_ledger
                (dorm_id, delta, reason, ref_type, ref_id, balance_after, idempotency_key)
                VALUES (?, ?, 'learning', 'learning', ?, ?, ?)
                """, dormId, delta, recordId, after, idem);
        jdbc.update("UPDATE dorm SET credit_score = ?, updated_at = ? WHERE id = ?", after, now, dormId);
        jdbc.update("UPDATE learning_record SET credit_awarded = ? WHERE id = ?", delta, recordId);
        return delta;
    }

    private Map<String, Object> result(int score, boolean passed, int attempt, String variant,
                                       String paperSource, int creditDelta, int creditAfter,
                                       String next, String certificate, boolean replayed,
                                       List<Map<String, Object>> review, List<Map<String, Object>> topics,
                                       Map<String, Object> previous, Map<String, Object> monthCredit,
                                       String dormStatus, boolean restored) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("score", score);
        data.put("passed", passed);
        data.put("attempt_no", attempt);
        data.put("paper_variant", variant);
        data.put("paper_source", paperSource);
        data.put("credit_delta", creditDelta);
        data.put("credit_after", creditAfter);
        data.put("dorm_status", dormStatus);
        data.put("restored", restored);
        data.put("next_action", next);
        data.put("certificate_id", certificate);
        data.put("replayed", replayed);
        data.put("review", review);
        data.put("topics", topics);
        data.put("previous", previous);
        data.put("month_credit", monthCredit);
        return data;
    }

    private record Selected(Paper paper, String source, List<String> topics) {
    }

    /** 优先用规定库发布卷（rag），没有则回退内置题库（builtin）。 */
    private Selected paperFor(Course course, int attempt) {
        String variant = attempt <= 1 ? "A" : "B";
        List<QuizService.PaperQuestion> db = quizService.publishedQuestions(course.type(), variant);
        if (db != null && db.size() == 5) {
            List<Question> questions = new ArrayList<>();
            List<String> topics = new ArrayList<>();
            int index = 0;
            for (QuizService.PaperQuestion q : db) {
                questions.add(new Question(q.stem(), q.options(), q.answerIndex(),
                        q.explanation(), q.citation()));
                // 知识点按课程固定维度取，保证 A/B 卷与内置/发布卷之间可对比
                topics.add(topicOf(course.id(), variant, index));
                index++;
            }
            return new Selected(new Paper(variant, questions), "rag", topics);
        }
        return new Selected(course.paper(attempt), "builtin", builtinTopics(course.id(), variant));
    }

    private Map<String, Object> alert(UserPrincipal student, long alertId) {
        List<Map<String, Object>> alerts = jdbc.queryForList("""
                SELECT a.id, a.dorm_id, a.alert_type, a.demo_run_id, d.violation_count,
                       d.status AS dorm_status
                FROM alert_log a JOIN dorm d ON d.id = a.dorm_id
                WHERE a.id = ? AND a.dorm_id = ?
                """, alertId, student.dormId());
        if (alerts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "告警不存在或不属于本宿舍");
        }
        return alerts.get(0);
    }

    private int nextAttempt(long userId, String courseId, long alertId) {
        return attemptsUsed(userId, courseId, alertId) + 1;
    }

    /** 该告警该课程已用掉的测验次数（learning_record 里最大的 attempt_no）。 */
    private int attemptsUsed(long userId, String courseId, long alertId) {
        Integer max = jdbc.queryForObject("""
                SELECT COALESCE(MAX(attempt_no), 0) FROM learning_record
                WHERE user_id = ? AND course_id = ? AND alert_id = ?
                """, Integer.class, userId, courseId, alertId);
        return max == null ? 0 : max;
    }

    /** 提交后宿舍的真实状态；不猜，直接回读 dorm.status。 */
    private String currentDormStatus(long dormId) {
        List<String> rows = jdbc.query("SELECT status FROM dorm WHERE id = ?",
                (rs, rowNum) -> rs.getString(1), dormId);
        return rows.isEmpty() || rows.get(0) == null ? "normal" : rows.get(0);
    }

    /** next_action 与真实结果一致：只有真正恢复供电才给 restored。 */
    private static String nextAction(boolean passed, int attempt, boolean restored) {
        if (restored) {
            return "restored";
        }
        if (passed) {
            return "reviewing";
        }
        return attempt == 1 ? "retry" : "reviewing";
    }

    private int currentCredit(long dormId) {
        Integer credit = jdbc.queryForObject(
                "SELECT credit_score FROM dorm WHERE id = ?", Integer.class, dormId);
        return credit == null ? 100 : credit;
    }

    private Course courseFor(String alertType) {
        return switch (alertType) {
            case "overload" -> courses.get("L-PWR-01");
            case "leakage", "temp" -> courses.get("L-SAFE-01");
            default -> courses.get("L-RES-01");
        };
    }

    private static List<String> builtinTopics(String courseId, String variant) {
        String[] labels = TOPICS.get(courseId + ":" + variant);
        return labels == null ? List.of() : List.of(labels);
    }

    private static String topicFrom(Selected selected, int index) {
        List<String> topics = selected.topics();
        if (index >= 0 && index < topics.size() && !topics.get(index).isBlank()) {
            return topics.get(index);
        }
        return "综合";
    }

    /** 上一次测验的知识点快照；只在第 2 次出现，旧记录没有快照时只给分数对比。 */
    private Map<String, Object> previousAttempt(long userId, long alertId, String courseId,
                                                int attempt, int score, List<Map<String, Object>> topics) {
        if (attempt <= 1) {
            return null;
        }
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT score, topics_json FROM learning_record
                WHERE user_id = ? AND alert_id = ? AND course_id = ? AND attempt_no = 1
                ORDER BY id DESC LIMIT 1
                """, userId, alertId, courseId);
        if (rows.isEmpty()) {
            return null;
        }
        int previousScore = ((Number) rows.get(0).get("score")).intValue();
        List<Map<String, Object>> previousTopics = new ArrayList<>();
        Object raw = rows.get(0).get("topics_json");
        if (raw != null) {
            try {
                previousTopics = json.readValue(String.valueOf(raw),
                        new TypeReference<List<Map<String, Object>>>() {});
            } catch (Exception ignored) {
                previousTopics = List.of();
            }
        }
        Map<String, Double> previousRates = new LinkedHashMap<>();
        for (Map<String, Object> item : previousTopics) {
            previousRates.put(String.valueOf(item.get("topic")),
                    ((Number) item.get("rate")).doubleValue());
        }
        List<Map<String, Object>> comparison = new ArrayList<>();
        for (Map<String, Object> item : topics) {
            String name = String.valueOf(item.get("topic"));
            Double before = previousRates.get(name);
            if (before == null) {
                continue;
            }
            double now = ((Number) item.get("rate")).doubleValue();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("topic", name);
            row.put("before", before);
            row.put("now", now);
            row.put("delta", Math.round((now - before) * 10) / 10.0);
            comparison.add(row);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("attempt_no", 1);
        data.put("score", previousScore);
        data.put("delta_score", score - previousScore);
        data.put("topics", previousTopics);
        data.put("comparison", comparison);
        return data;
    }

    private static String topicOf(String courseId, String variant, int index) {
        String[] labels = TOPICS.get(courseId + ":" + variant);
        if (labels == null || index < 0 || index >= labels.length) {
            return "综合";
        }
        return labels[index];
    }

    /** 按题序聚合，输出掌握度；correct/total 与 rate 都给出，前端不重复算。 */
    private static List<Map<String, Object>> topicSummary(Map<String, int[]> agg) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, int[]> entry : agg.entrySet()) {
            int total = entry.getValue()[0];
            int correct = entry.getValue()[1];
            double rate = total == 0 ? 0 : Math.round(correct * 1000.0 / total) / 10.0;
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("topic", entry.getKey());
            item.put("total", total);
            item.put("correct", correct);
            item.put("rate", rate);
            item.put("level", rate >= 80 ? "mastered" : rate >= 60 ? "improving" : "weak");
            result.add(item);
        }
        result.sort((a, b) -> Double.compare((double) a.get("rate"), (double) b.get("rate")));
        return result;
    }

    private void initCourses() {
        courses.put("L-RES-01", new Course("L-RES-01", "阻性负载：为什么热得快容易被识别", "resistive",
                List.of(
                        new Section("规定怎么说", "宿舍内不得使用热得快、电炉等大功率阻性电器；首次违规可通过安全学习提前恢复用电。"),
                        new Section("为什么", "阻性负载功率因数接近 1，通电后功率会快速阶跃；这类设备发热集中，容易引发线路过载。"),
                        new Section("现在怎么做", "拔掉设备并观察功率回落；如为误判可申诉；首次违规完成 5 题测验（≥80 分）可恢复。")
                ),
                new Paper("A", List.of(
                        new Question("下列哪类电器最容易被判为阻性负载？",
                                List.of("热得快", "吹风机", "饮水机", "台灯"), 0,
                                "热得快是纯阻性发热元件，功率因数接近 1，阶跃明显。", "为什么"),
                        new Question("阻性负载的功率因数通常具有什么特征？",
                                List.of("接近 0", "接近 1", "等于 0.8", "没有规律"), 1,
                                "阻性负载把电能几乎全部转成热能，PF 接近 1。", "为什么"),
                        new Question("为什么不能只看功率大小判断违规？",
                                List.of("合规电器也可能功率较高", "功率越高越安全", "只看功率就足够", "功率与判定无关"), 0,
                                "空调、饮水机等合规电器功率也不低，必须结合功率因数、阶跃与持续时间。", "为什么"),
                        new Question("发现疑似违规电器后，第一步应该怎么做？",
                                List.of("继续使用", "直接申诉", "拔掉设备并观察功率", "关闭手机"), 2,
                                "先撤除设备让功率回落，30 秒后自动恢复供电。", "现在怎么做"),
                        new Question("首次违规完成安全学习后，通常可以获得什么？",
                                List.of("免于任何记录", "提前恢复用电", "信用分直接加到 100", "自动解除所有告警"), 1,
                                "首次违规学习通过可提前恢复用电，并按月度规则加 3 分。", "规定怎么说")
                )),
                new Paper("B", List.of(
                        new Question("阻性负载的电流波形通常有什么特征？",
                                List.of("平稳正弦、无启动突变", "剧烈脉冲", "随机波动", "持续衰减"), 0,
                                "纯阻性负载电流跟随电压，波形平稳，没有电机类启动冲击。", "为什么"),
                        new Question("某设备稳定功率 800W、功率因数 0.99、阶跃 780W，最可能是？",
                                List.of("变频空调", "笔记本电脑电源", "电热水壶", "LED 台灯"), 2,
                                "高功率 + 高功率因数 + 大阶跃，是电热类阻性设备的典型组合。", "为什么"),
                        new Question("系统判定阻性违规，需要同时满足哪一组条件？",
                                List.of("只看功率", "只看持续时间", "功率、功率因数、阶跃、持续时间", "只看温度"), 2,
                                "四个条件同时满足才判违规，避免把合规大功率设备误判。", "为什么"),
                        new Question("系统发出提醒后，留给学生撤除设备的时间是多久？",
                                List.of("立即分闸", "5 秒", "30 秒", "5 分钟"), 1,
                                "提醒后 5 秒未撤除才模拟分闸；分闸后 30 秒功率回落即恢复。", "现在怎么做"),
                        new Question("如果确认是误判，正确的处理方式是？",
                                List.of("反复插拔设备", "自行拆改电表", "忽略提醒", "提交申诉并说明情况"), 3,
                                "申诉由宿管复核证据，通过后撤销扣分并恢复用电。", "现在怎么做")
                ))
        ));

        courses.put("L-PWR-01", new Course("L-PWR-01", "总功率：错峰使用与回路容量", "overload",
                List.of(
                        new Section("规定怎么说", "宿舍总功率按分时政策管理；洗漱时段与非洗漱时段限额不同，超限先提醒。"),
                        new Section("为什么", "多个小功率电器同时使用也可能超过回路容量，导致线路发热。"),
                        new Section("现在怎么做", "错峰使用大功率电器；发现插座发热、焦味立即停用并报修。")
                ),
                new Paper("A", List.of(
                        new Question("宿舍总功率超限最直接的后果是什么？",
                                List.of("线路过载发热", "电费降低", "电压升高", "没有影响"), 0,
                                "电流超过导线载流量，接头与线路会发热。", "为什么"),
                        new Question("多个小功率电器同时使用是否可能超限？",
                                List.of("可能", "不会", "一定不会", "只看单个电器即可"), 0,
                                "功率是累加的，多个小电器同时开也可能越过限额。", "为什么"),
                        new Question("吹风机在洗漱时段使用，系统通常会怎样？",
                                List.of("按白名单与总功率规则处理", "一定分闸", "完全免费", "没有任何限制"), 0,
                                "吹风机有使用时段与额定功率约束，洗漱时段按白名单规则放行。", "规定怎么说"),
                        new Question("夜间总功率提醒线通常比日间更严格，原因是？",
                                List.of("夜间人员反应更慢、风险更高", "夜间电费更高", "夜间电压更低", "夜间设备更少"), 0,
                                "夜间发现与处置更慢，所以限额更低。", "为什么"),
                        new Question("发现总功率接近上限时，最合理的做法是？",
                                List.of("错峰使用大功率电器", "同时开启更多设备", "拔掉漏电保护器", "忽略提醒"), 0,
                                "错峰可以降低瞬时总功率，避免越限。", "现在怎么做")
                )),
                new Paper("B", List.of(
                        new Question("宿舍回路的断路器额定容量主要限制的是什么？",
                                List.of("总电流", "单个插座数量", "电费单价", "灯具亮度"), 0,
                                "断路器按电流整定，总功率越大电流越大。", "为什么"),
                        new Question("下列哪种组合最容易在夜间触发总功率提醒？",
                                List.of("台灯 + 手机充电", "电热毯 + 热水壶 + 加湿器", "路由器", "笔记本待机"), 1,
                                "夜间限额更低，多个加热类设备叠加最容易越限。", "为什么"),
                        new Question("洗漱时段与日间相比，总功率限额通常如何变化？",
                                List.of("洗漱时段更高", "日间更高", "完全一样", "没有限额"), 0,
                                "洗漱时段允许吹风机等设备，限额相应提高。", "规定怎么说"),
                        new Question("发现插座面板发烫、有焦味，应该先做什么？",
                                List.of("继续使用", "用水降温", "立即停用并报修", "自行拆开检查"), 2,
                                "发热与焦味是过载或接触不良的信号，必须停用并报修。", "现在怎么做"),
                        new Question("错峰用电的核心目的是什么？",
                                List.of("降低瞬时总功率", "提高电压", "减少电费单价", "增加回路数量"), 0,
                                "错峰避免多台大功率设备同时工作，压低峰值。", "现在怎么做")
                ))
        ));

        courses.put("L-SAFE-01", new Course("L-SAFE-01", "漏电与温度：先停用，再报修", "safety",
                List.of(
                        new Section("规定怎么说", "发现漏电、插座发热、焦味等隐患应立即停用并报修，不得自行拆修。"),
                        new Section("为什么", "漏电和高温可能引发电击或电气火灾，必须优先保证人身安全。"),
                        new Section("现在怎么做", "停止使用相关插座；不要自行拆修；等待管理员或维修处理。")
                ),
                new Paper("A", List.of(
                        new Question("漏电保护器的作用是什么？",
                                List.of("检测剩余电流并切断电源", "提高电压", "节省电费", "调节温度"), 0,
                                "漏保检测到剩余电流超过整定值就跳闸。", "为什么"),
                        new Question("插座发热到多少度应引起高度警惕？",
                                List.of("30℃", "50℃", "70℃ 以上", "100℃ 以下都正常"), 2,
                                "70℃ 以上说明接触电阻或过载已很明显，需要立即停用。", "为什么"),
                        new Question("发现插座发烫、焦味时，首先应该？",
                                List.of("继续使用", "浇水降温", "停止使用并报修", "自行拆开"), 2,
                                "先断电停用，再报修，不能用水或自行拆修。", "现在怎么做"),
                        new Question("漏电 500mA 属于什么等级？",
                                List.of("提示", "正常", "紧急", "无关"), 2,
                                "500mA 达到 urgent 阈值，需要立即告警并通知管理员。", "规定怎么说"),
                        new Question("为什么不能私自更换大功率保险丝？",
                                List.of("会失去过载保护", "会更安全", "会更省电", "没有影响"), 0,
                                "保险丝按线路容量选型，擅自放大等于取消保护。", "为什么")
                )),
                new Paper("B", List.of(
                        new Question("剩余电流达到多少毫安时，系统按紧急等级处理？",
                                List.of("100mA", "200mA", "300mA", "500mA"), 3,
                                "500mA 是 urgent 阈值，会立即告警并通知管理员。", "规定怎么说"),
                        new Question("发现有人触电，第一步应该做什么？",
                                List.of("直接用手拉开", "先切断电源", "泼水降温", "先拍照记录"), 1,
                                "必须先断电，徒手拉人会导致施救者一起触电。", "现在怎么做"),
                        new Question("电气火灾时，下列哪种处置是正确的？",
                                List.of("先断电再用干粉灭火器", "直接用水浇", "打开窗户助燃", "用手扑打"), 0,
                                "带电灭火有触电风险，先断电并使用干粉/二氧化碳灭火器。", "现在怎么做"),
                        new Question("设备温度持续升高但未到阈值，正确做法是？",
                                List.of("继续观察即可", "停用并检查散热", "加大功率测试", "拆掉温控"), 1,
                                "温升异常是隐患前兆，应先停用检查，而不是等告警。", "现在怎么做"),
                        new Question("为什么漏电保护不能替代日常检查？",
                                List.of("漏保可能失效且不覆盖所有隐患", "漏保太贵", "漏保只在白天工作", "漏保不影响安全"), 0,
                                "漏保是最后一道防线，线路老化、接触不良仍需日常排查。", "为什么")
                ))
        ));
    }
}
