package com.ansu.briefing;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.ansu.ai.AiClient;
import com.ansu.analytics.AnalyticsService;
import com.ansu.analytics.InsightService;
import com.ansu.auth.UserPrincipal;
import com.ansu.common.TimeUtil;

/**
 * 值班简报：Java 聚合 + 模板成文（gen_by=tmpl）。
 * 所有数字都来自库，模板只负责组织语言；接 LLM 后换掉 render() 即可。
 */
@Service
public class BriefingService {

    private final JdbcTemplate jdbc;
    private final AiClient aiClient;
    private final AnalyticsService analyticsService;
    private final InsightService insightService;

    public BriefingService(JdbcTemplate jdbc, AiClient aiClient,
                           AnalyticsService analyticsService, InsightService insightService) {
        this.jdbc = jdbc;
        this.aiClient = aiClient;
        this.analyticsService = analyticsService;
        this.insightService = insightService;
    }

    public record GenerateRequest(String date, String type) {
    }

    public Map<String, Object> generate(GenerateRequest request, UserPrincipal operator) {
        LocalDate date = parseDate(request == null ? null : request.date());
        String type = request == null || request.type() == null ? "daily" : request.type();
        if (!List.of("daily", "weekly").contains(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "type 只支持 daily / weekly");
        }
        LocalDateTime start = ("weekly".equals(type) ? date.minusDays(6) : date).atStartOfDay();
        LocalDateTime end = date.plusDays(1).atStartOfDay();

        List<Map<String, Object>> existing = jdbc.queryForList("""
                SELECT id, status FROM briefing WHERE date = ? AND building_id = 1 AND type = ?
                """, date, type);
        if (!existing.isEmpty()) {
            long existingId = ((Number) existing.get(0).get("id")).longValue();
            String status = String.valueOf(existing.get(0).get("status"));
            if ("archived".equals(status)) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "该简报已归档，不能再生成");
            }
            if ("confirmed".equals(status)) {
                Map<String, Object> data = detail(existingId);
                data.put("reused", true);
                return data;
            }
        }

        Map<String, Object> stats = collect(start, end);
        Map<String, Object> qaForInsight = new LinkedHashMap<>();
        qaForInsight.put("total", stats.get("qa_total"));
        qaForInsight.put("hit_rate", stats.get("qa_hit_rate"));
        qaForInsight.put("regulation_hit_rate", stats.get("qa_regulation_hit_rate"));
        qaForInsight.put("top_gap", stats.get("qa_top_gap"));
        qaForInsight.put("down", stats.get("qa_down"));
        qaForInsight.put("top_reason", stats.get("qa_top_reason"));
        stats.put("qa_insight", insightService.forBriefing(date, qaForInsight));
        String markdown;
        String genBy = "tmpl";
        String model = null;
        Integer latency = null;
        String guardJson = null;

        var ai = aiBriefing(date, type, start, end, stats);
        if (ai.isPresent()) {
            markdown = ai.get().contentMd();
            genBy = "llm";
            model = ai.get().model();
            latency = (int) ai.get().latencyMs();
            guardJson = ai.get().guardJson();
        } else {
            markdown = render(date, type, start, end, stats);
        }

        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        long briefingId;
        if (!existing.isEmpty()) {
            briefingId = ((Number) existing.get(0).get("id")).longValue();
            jdbc.update("""
                    UPDATE briefing SET content_md = ?, gen_by = ?, model = ?, latency_ms = ?,
                        guard_json = ?, status = 'draft'
                    WHERE id = ?
                    """, markdown, genBy, model, latency, guardJson, briefingId);
        } else {
            jdbc.update("""
                    INSERT INTO briefing
                    (date, building_id, type, content_md, gen_by, model, latency_ms, guard_json,
                     status, created_by)
                    VALUES (?, 1, ?, ?, ?, ?, ?, ?, 'draft', ?)
                    """, date, type, markdown, genBy, model, latency, guardJson, operator.id());
            briefingId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        }
        Map<String, Object> data = detail(briefingId);
        data.put("reused", false);
        data.put("stats", stats);
        return data;
    }

    /** 把聚合结果整理成给模型的 payload：只给数字与高发宿舍，不给原始明细。 */
    private java.util.Optional<AiClient.AiBriefing> aiBriefing(LocalDate date, String type,
                                                              LocalDateTime start, LocalDateTime end,
                                                              Map<String, Object> stats) {
        Map<String, Object> window = new LinkedHashMap<>();
        window.put("start", start.toLocalDate() + " 00:00");
        window.put("end", end.toLocalDate() + " 00:00");

        Map<String, Object> numbers = new LinkedHashMap<>();
        numbers.put("alerts_total", intOf(stats.get("alerts_total")));
        numbers.put("urgent", intOf(stats.get("alerts_urgent")));
        numbers.put("warn", intOf(stats.get("alerts_warn")));
        numbers.put("info", intOf(stats.get("alerts_info")));
        numbers.put("closed", intOf(stats.get("alerts_closed")));
        int total = intOf(stats.get("alerts_total"));
        int closed = intOf(stats.get("alerts_closed"));
        numbers.put("closure_pct", total == 0 ? 100 : Math.round(closed * 100f / total));
        numbers.put("avg_response_s", stats.get("avg_response_s"));
        numbers.put("locks", intOf(stats.get("locks")));
        numbers.put("appeals_total", intOf(stats.get("appeals_total")));
        numbers.put("appeals_approved", intOf(stats.get("appeals_approved")));
        numbers.put("appeals_rejected", intOf(stats.get("appeals_rejected")));
        numbers.put("appeals_pending", intOf(stats.get("appeals_pending")));
        numbers.put("learning_passed", intOf(stats.get("learning_passed")));
        numbers.put("learning_credit", intOf(stats.get("learning_credit")));
        numbers.put("avg_power_w", intOf(stats.get("avg_power_w")));
        numbers.put("peak_power_w", intOf(stats.get("peak_power_w")));
        numbers.put("qa_total", intOf(stats.get("qa_total")));
        numbers.put("qa_hit_rate", stats.get("qa_hit_rate"));
        numbers.put("qa_regulation_hit_rate", stats.get("qa_regulation_hit_rate"));
        numbers.put("qa_rag", intOf(stats.get("qa_rag")));
        numbers.put("qa_rule_cited", intOf(stats.get("qa_rule_cited")));
        numbers.put("qa_rule_miss", intOf(stats.get("qa_rule_miss")));
        numbers.put("qa_fallback", intOf(stats.get("qa_fallback")));
        numbers.put("qa_llm", intOf(stats.get("qa_llm")));
        numbers.put("qa_up", intOf(stats.get("qa_up")));
        numbers.put("qa_down", intOf(stats.get("qa_down")));

        List<Map<String, Object>> top = new ArrayList<>();
        Object rawTop = stats.get("top_dorms");
        if (rawTop instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> row) {
                    Map<String, Object> dorm = new LinkedHashMap<>();
                    dorm.put("room_no", row.get("room_no"));
                    dorm.put("count", ((Number) row.get("cnt")).intValue());
                    top.add(dorm);
                }
            }
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("date", date.toString());
        payload.put("type", type);
        payload.put("building", "1 号楼");
        payload.put("window", window);
        payload.put("stats", numbers);
        payload.put("top_dorms", top);
        return aiClient.briefing(payload);
    }

    public List<Map<String, Object>> list(String type, int limit) {
        String where = type == null || type.isBlank() ? "" : " WHERE type = ?";
        String sql = """
                SELECT id, date, type, status, gen_by, created_at, LEFT(content_md, 160) AS preview
                FROM briefing
                """ + where + " ORDER BY date DESC, id DESC LIMIT ?";
        int size = Math.max(1, Math.min(limit <= 0 ? 30 : limit, 60));
        List<Map<String, Object>> rows = type == null || type.isBlank()
                ? jdbc.queryForList(sql, size)
                : jdbc.queryForList(sql, type, size);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", ((Number) row.get("id")).longValue());
            item.put("date", String.valueOf(row.get("date")));
            item.put("type", String.valueOf(row.get("type")));
            item.put("status", String.valueOf(row.get("status")));
            item.put("gen_by", String.valueOf(row.get("gen_by")));
            item.put("preview", String.valueOf(row.get("preview")));
            item.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> detail(long id) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, date, type, content_md, gen_by, model, latency_ms, status, pushed_at, created_at
                FROM briefing WHERE id = ?
                """, id);
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "简报不存在");
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", ((Number) row.get("id")).longValue());
        data.put("date", String.valueOf(row.get("date")));
        data.put("type", String.valueOf(row.get("type")));
        data.put("content_md", String.valueOf(row.get("content_md")));
        data.put("gen_by", String.valueOf(row.get("gen_by")));
        data.put("model", row.get("model") == null ? null : String.valueOf(row.get("model")));
        data.put("latency_ms", row.get("latency_ms") == null ? null : ((Number) row.get("latency_ms")).intValue());
        data.put("status", String.valueOf(row.get("status")));
        data.put("pushed_at", TimeUtil.iso(TimeUtil.toLocal(row.get("pushed_at"))));
        data.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
        return data;
    }

    public Map<String, Object> confirm(long id) {
        int updated = jdbc.update("""
                UPDATE briefing SET status = 'confirmed', pushed_at = ? WHERE id = ? AND status = 'draft'
                """, LocalDateTime.now(TimeUtil.ZONE), id);
        if (updated == 0) {
            List<Map<String, Object>> rows = jdbc.queryForList("SELECT status FROM briefing WHERE id = ?", id);
            if (rows.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "简报不存在");
            }
            return detail(id);
        }
        return detail(id);
    }

    private Map<String, Object> collect(LocalDateTime start, LocalDateTime end) {
        Map<String, Object> alerts = jdbc.queryForMap("""
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN level = 'urgent' THEN 1 ELSE 0 END) AS urgent,
                       SUM(CASE WHEN level = 'warn' THEN 1 ELSE 0 END) AS warn,
                       SUM(CASE WHEN level = 'info' THEN 1 ELSE 0 END) AS info,
                       SUM(CASE WHEN resolved_at IS NOT NULL THEN 1 ELSE 0 END) AS closed,
                       AVG(CASE WHEN resolved_at IS NOT NULL
                                THEN TIMESTAMPDIFF(SECOND, created_at, resolved_at) END) AS avg_seconds
                FROM alert_log WHERE created_at >= ? AND created_at < ?
                """, start, end);
        Integer locks = jdbc.queryForObject("""
                SELECT COUNT(*) FROM action_log
                WHERE action = 'dorm_locked' AND ts >= ? AND ts < ?
                """, Integer.class, start, end);
        Map<String, Object> appeals = jdbc.queryForMap("""
                SELECT COUNT(*) AS total,
                       SUM(CASE WHEN status = 'approved' THEN 1 ELSE 0 END) AS approved,
                       SUM(CASE WHEN status = 'rejected' THEN 1 ELSE 0 END) AS rejected,
                       SUM(CASE WHEN status IN ('submitted','reviewing') THEN 1 ELSE 0 END) AS pending
                FROM appeal WHERE created_at >= ? AND created_at < ?
                """, start, end);
        Integer learningPassed = jdbc.queryForObject("""
                SELECT COUNT(*) FROM learning_record
                WHERE passed = 1 AND completed_at >= ? AND completed_at < ?
                """, Integer.class, start, end);
        Integer learningCredit = jdbc.queryForObject("""
                SELECT COALESCE(SUM(delta), 0) FROM credit_ledger
                WHERE reason = 'learning' AND created_at >= ? AND created_at < ?
                """, Integer.class, start, end);
        Map<String, Object> power = jdbc.queryForMap("""
                SELECT AVG(p_active_kw) AS avg_kw, MAX(p_active_kw) AS peak_kw
                FROM load_record WHERE ts >= ? AND ts < ?
                """, start, end);
        List<Map<String, Object>> topDorms = jdbc.queryForList("""
                SELECT d.room_no, COUNT(*) AS cnt
                FROM alert_log a JOIN dorm d ON d.id = a.dorm_id
                WHERE a.created_at >= ? AND a.created_at < ?
                GROUP BY a.dorm_id, d.room_no ORDER BY cnt DESC, d.room_no LIMIT 3
                """, start, end);

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("start", TimeUtil.iso(start));
        stats.put("end", TimeUtil.iso(end));
        stats.put("alerts_total", intOf(alerts.get("total")));
        stats.put("alerts_urgent", intOf(alerts.get("urgent")));
        stats.put("alerts_warn", intOf(alerts.get("warn")));
        stats.put("alerts_info", intOf(alerts.get("info")));
        stats.put("alerts_closed", intOf(alerts.get("closed")));
        Object avgSec = alerts.get("avg_seconds");
        stats.put("avg_response_s", avgSec == null ? 0 : Math.round(((Number) avgSec).doubleValue() * 10) / 10.0);
        stats.put("locks", locks == null ? 0 : locks);
        stats.put("appeals_total", intOf(appeals.get("total")));
        stats.put("appeals_approved", intOf(appeals.get("approved")));
        stats.put("appeals_rejected", intOf(appeals.get("rejected")));
        stats.put("appeals_pending", intOf(appeals.get("pending")));
        stats.put("learning_passed", learningPassed == null ? 0 : learningPassed);
        stats.put("learning_credit", learningCredit == null ? 0 : learningCredit);
        Object avgKw = power.get("avg_kw");
        Object peakKw = power.get("peak_kw");
        stats.put("avg_power_w", avgKw == null ? 0 : Math.round(((Number) avgKw).doubleValue() * 1000));
        stats.put("peak_power_w", peakKw == null ? 0 : Math.round(((Number) peakKw).doubleValue() * 1000));
        stats.put("top_dorms", topDorms);

        Map<String, Object> qa = analyticsService.qaForRange(start, end);
        stats.put("qa_total", qa.get("total"));
        stats.put("qa_hit_rate", qa.get("hit_rate"));
        stats.put("qa_regulation_hit_rate", qa.get("regulation_hit_rate"));
        stats.put("qa_rag", qa.get("rag"));
        stats.put("qa_rule_cited", qa.get("rule_cited"));
        stats.put("qa_rule_miss", qa.get("rule_miss"));
        stats.put("qa_fallback", qa.get("fallback"));
        stats.put("qa_llm", qa.get("llm"));
        stats.put("qa_up", qa.get("up"));
        stats.put("qa_down", qa.get("down"));
        stats.put("qa_top_gap", qa.get("top_gap"));
        stats.put("qa_top_reason", qa.get("top_reason"));
        return stats;
    }

    private String render(LocalDate date, String type, LocalDateTime start, LocalDateTime end,
                          Map<String, Object> stats) {
        int total = intOf(stats.get("alerts_total"));
        int closed = intOf(stats.get("alerts_closed"));
        int closurePct = total == 0 ? 100 : Math.round(closed * 100f / total);
        List<Map<String, Object>> top = (List<Map<String, Object>>) stats.get("top_dorms");
        String range = "weekly".equals(type)
                ? start.toLocalDate() + " 至 " + date
                : date + " 全天";
        String label = "weekly".equals(type) ? "周报" : "日报";

        StringBuilder md = new StringBuilder();
        md.append("# 1 号楼安全值班").append(label).append("（").append(date).append("）\n\n");
        md.append("> 统计区间：").append(range)
                .append(" · 生成方式：模板（数字均来自数据库）\n\n");

        md.append("## 一、安全态势\n\n");
        md.append("- 新增告警 **").append(total).append("** 条：紧急 ")
                .append(intOf(stats.get("alerts_urgent"))).append(" 条、警告 ")
                .append(intOf(stats.get("alerts_warn"))).append(" 条、提示 ")
                .append(intOf(stats.get("alerts_info"))).append(" 条\n");
        md.append("- 已闭环 ").append(closed).append(" 条，闭环率 **").append(closurePct).append("%**\n");
        md.append("- 宿舍锁定 ").append(intOf(stats.get("locks"))).append(" 次；平均响应 ")
                .append(stats.get("avg_response_s")).append(" 秒\n");
        md.append("- 平均功率 ").append(intOf(stats.get("avg_power_w"))).append("W，峰值 ")
                .append(intOf(stats.get("peak_power_w"))).append("W\n\n");

        md.append("## 二、违规与处置\n\n");
        if (top.isEmpty()) {
            md.append("- 本期没有触发告警的宿舍\n");
        } else {
            md.append("- 告警最多的宿舍：");
            for (int i = 0; i < top.size(); i++) {
                if (i > 0) {
                    md.append("、");
                }
                md.append(top.get(i).get("room_no")).append("（").append(top.get(i).get("cnt")).append(" 次）");
            }
            md.append("\n");
        }
        md.append("- 处置流程：提醒 → 5 秒未撤除分闸 → 撤除后 30 秒恢复；证据按次固化\n\n");

        md.append("## 三、申诉与学习\n\n");
        md.append("- 申诉 ").append(intOf(stats.get("appeals_total"))).append(" 条：通过 ")
                .append(intOf(stats.get("appeals_approved"))).append("、驳回 ")
                .append(intOf(stats.get("appeals_rejected"))).append("、待复核 ")
                .append(intOf(stats.get("appeals_pending"))).append("\n");
        md.append("- 安全学习通过 ").append(intOf(stats.get("learning_passed")))
                .append(" 次，信用分恢复 ").append(intOf(stats.get("learning_credit"))).append(" 分\n\n");

        md.append("## 四、建议\n\n");
        List<String> tips = new ArrayList<>();
        if (!top.isEmpty() && intOf(top.get(0).get("cnt")) >= 2) {
            tips.add(top.get(0).get("room_no") + " 宿舍本期多次触发告警，建议上门核查插座与线路。");
        }
        if (intOf(stats.get("locks")) > 0) {
            tips.add("存在宿舍锁定，请在解锁前完成现场核实并留存记录。");
        }
        if (total > 0 && closed < total) {
            tips.add("仍有 " + (total - closed) + " 条告警未闭环，建议在班次结束前处理完毕。");
        }
        if (intOf(stats.get("appeals_pending")) > 0) {
            tips.add("有 " + intOf(stats.get("appeals_pending")) + " 条申诉待复核，注意 24 小时时限。");
        }
        if (tips.isEmpty()) {
            tips.add("本期无异常聚集，保持夜间功率巡查与安全学习提醒即可。");
        }
        for (String tip : tips) {
            md.append("- ").append(tip).append("\n");
        }

        md.append("\n## 五、问答质量\n\n");
        int qaTotal = intOf(stats.get("qa_total"));
        if (qaTotal == 0) {
            md.append("- 统计区间暂无提问记录\n");
        } else {
            md.append("- 问答 ").append(qaTotal).append(" 次：整体命中率 **")
                    .append(fmtPct(stats.get("qa_hit_rate"))).append("%**，规定命中率 **")
                    .append(fmtPct(stats.get("qa_regulation_hit_rate"))).append("%**（依据条款 ")
                    .append(intOf(stats.get("qa_rag"))).append("、速查已回答 ").append(intOf(stats.get("qa_rule_cited")))
                    .append("、未命中 ").append(intOf(stats.get("qa_rule_miss"))).append("、兜底 ")
                    .append(intOf(stats.get("qa_fallback"))).append("、通用 ").append(intOf(stats.get("qa_llm"))).append("）\n");
            Object gapRaw = stats.get("qa_top_gap");
            if (gapRaw instanceof Map<?, ?> gap) {
                md.append("- 被引用最多：《").append(gap.get("document_title")).append("》")
                        .append(gap.get("article_no") == null ? "" : gap.get("article_no"))
                        .append("（").append(gap.get("count")).append(" 次）\n");
            }
            int qaDown = intOf(stats.get("qa_down"));
            md.append("- 反馈：赞 ").append(intOf(stats.get("qa_up"))).append("、踩 ").append(qaDown);
            Object reasonRaw = stats.get("qa_top_reason");
            if (qaDown > 0 && reasonRaw instanceof Map<?, ?> reason) {
                md.append("，点踩主因：").append(reason.get("reasons"));
            }
            md.append("\n");
            Object insight = stats.get("qa_insight");
            if (insight != null && !String.valueOf(insight).isBlank()) {
                md.append("- 洞察：").append(insight).append("\n");
            }
        }
        md.append("\n---\n\n本简报由安宿系统按模板生成，用于值班交接与院系通报。\n");
        return md.toString();
    }

    private static String fmtPct(Object value) {
        if (!(value instanceof Number n)) {
            return "—";
        }
        double d = n.doubleValue();
        return d == Math.rint(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    private LocalDate parseDate(String raw) {
        if (raw == null || raw.isBlank()) {
            return LocalDate.now(TimeUtil.ZONE);
        }
        try {
            return LocalDate.parse(raw);
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "date 需为 yyyy-MM-dd");
        }
    }

    private static int intOf(Object value) {
        return value == null ? 0 : ((Number) value).intValue();
    }
}
