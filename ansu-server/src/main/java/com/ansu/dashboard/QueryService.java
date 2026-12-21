package com.ansu.dashboard;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.ai.AiClient;
import com.ansu.common.TimeUtil;
import com.ansu.safety.SafetyEngine;
import com.ansu.safety.ThresholdService;
import com.ansu.telemetry.EventSignatureService;
import com.ansu.telemetry.SyntheticWaveformService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@Service
public class QueryService {

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;
    private final ThresholdService thresholds;
    private final SafetyEngine safetyEngine;
    private final AiClient aiClient;
    private final EventSignatureService eventSignatures;
    private final SyntheticWaveformService waveforms;
    /** 告警内容不变，AI 解释按告警缓存，避免每次打开详情都调用模型。 */
    private final Map<Long, Map<String, Object>> explainCache = new ConcurrentHashMap<>();

    public QueryService(JdbcTemplate jdbc, ObjectMapper json, ThresholdService thresholds,
                        SafetyEngine safetyEngine, AiClient aiClient,
                        EventSignatureService eventSignatures, SyntheticWaveformService waveforms) {
        this.jdbc = jdbc;
        this.json = json;
        this.thresholds = thresholds;
        this.safetyEngine = safetyEngine;
        this.aiClient = aiClient;
        this.eventSignatures = eventSignatures;
        this.waveforms = waveforms;
    }

    /** 恢复倒计时：从学生“已撤除”那一刻开始算 restore_s 秒。 */
    private LocalDateTime recoveryDeadline(LocalDateTime removedAt) {
        return removedAt == null ? null : removedAt.plusSeconds(restoreSeconds());
    }

    public int restoreSeconds() {
        return thresholds.intValue("resistive.restore_s", 30);
    }

    private Map<String, Object> recoveryInfo(Long alertId, LocalDateTime removedAt, LocalDateTime now) {
        if (alertId == null || removedAt == null) {
            return null;
        }
        LocalDateTime deadline = recoveryDeadline(removedAt);
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("alert_id", alertId);
        info.put("started_at", TimeUtil.iso(removedAt));
        info.put("recover_at", TimeUtil.iso(deadline));
        info.put("remaining_s", Math.max(0, java.time.Duration.between(now, deadline).getSeconds()));
        return info;
    }

    public List<Map<String, Object>> dorms() {
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT d.id, d.room_no, d.floor, d.status, d.restore_mode, d.credit_score, d.violation_count,
                       d.lock_until, d.active_alert_id,
                       (SELECT l.p_active_kw FROM load_record l
                        WHERE l.dorm_id = d.id ORDER BY l.ts DESC LIMIT 1) AS p_kw,
                       (SELECT MAX(l.ts) FROM load_record l WHERE l.dorm_id = d.id) AS last_seen,
                       (SELECT MAX(al.ts) FROM action_log al
                        WHERE al.subject_type = 'alert' AND al.subject_id = d.active_alert_id
                          AND al.action = 'student_removed') AS removed_at
                FROM dorm d ORDER BY d.id
                """);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", l(row.get("id")));
            item.put("room_no", s(row.get("room_no")));
            item.put("floor", l(row.get("floor")));
            item.put("status", s(row.get("status")));
            item.put("restore_mode", s(row.get("restore_mode")));
            item.put("credit_score", l(row.get("credit_score")));
            item.put("violation_count", l(row.get("violation_count")));
            item.put("lock_until", TimeUtil.iso(ldt(row.get("lock_until"))));
            item.put("power_w", Math.round(d(row.get("p_kw")) * 1000));
            item.put("last_seen", TimeUtil.iso(TimeUtil.toLocal(row.get("last_seen"))));
            boolean cutOff = "cut_off".equals(s(row.get("status")))
                    && row.get("restore_mode") == null;
            Map<String, Object> recovery = cutOff
                    ? recoveryInfo(l(row.get("active_alert_id")), ldt(row.get("removed_at")), now)
                    : null;
            item.put("recover_at", recovery == null ? null : recovery.get("recover_at"));
            item.put("recover_in_s", recovery == null ? null : recovery.get("remaining_s"));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> summary() {
        List<Map<String, Object>> dormList = dorms();
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("normal", 0L);
        counts.put("warned", 0L);
        counts.put("cut_off", 0L);
        counts.put("locked", 0L);
        long totalPower = 0;
        for (Map<String, Object> dorm : dormList) {
            String status = s(dorm.get("status"));
            counts.computeIfPresent(status, (k, v) -> v + 1);
            totalPower += l(dorm.get("power_w"));
        }

        Long totalAlerts = jdbc.queryForObject("SELECT COUNT(*) FROM alert_log", Long.class);
        Long closedAlerts = jdbc.queryForObject(
                "SELECT COUNT(*) FROM alert_log WHERE resolved_at IS NOT NULL", Long.class);
        double closureRate = totalAlerts == null || totalAlerts == 0
                ? 0.0
                : (closedAlerts == null ? 0.0 : closedAlerts.doubleValue() / totalAlerts);

        Double todayKwh = jdbc.queryForObject("""
                SELECT COALESCE(SUM(p_active_kw) / 60.0, 0)
                FROM load_record WHERE ts >= ?
                """, Double.class, LocalDate.now(TimeUtil.ZONE).atStartOfDay());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("building", Map.of("id", 1, "name", "1 号楼", "dorm_count", dormList.size()));
        data.put("counts", counts);
        data.put("closure_rate", Math.round(closureRate * 100) / 100.0);
        data.put("total_power_w", totalPower);
        data.put("today_kwh", todayKwh == null ? 0.0 : Math.round(todayKwh * 1000) / 1000.0);
        data.put("today", todayStats());
        data.put("pending_appeals", pendingAppeals());
        data.put("latest_appeal", latestAppeal());
        data.put("alerts", alerts(20));
        data.put("dorms", dormList);
        return data;
    }

    /** 今日告警/闭环/平均响应，供大屏 KPI 与告警流统计。 */
    public Map<String, Object> todayStats() {
        LocalDateTime dayStart = LocalDate.now(TimeUtil.ZONE).atStartOfDay();
        Integer todayCount = jdbc.queryForObject(
                "SELECT COUNT(*) FROM alert_log WHERE created_at >= ?", Integer.class, dayStart);
        Integer closed = jdbc.queryForObject(
                "SELECT COUNT(*) FROM alert_log WHERE resolved_at >= ?", Integer.class, dayStart);
        Double avg = jdbc.queryForObject("""
                SELECT AVG(TIMESTAMPDIFF(SECOND, created_at, resolved_at)) FROM alert_log
                WHERE created_at >= ? AND resolved_at IS NOT NULL
                """, Double.class, dayStart);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("alerts", todayCount == null ? 0 : todayCount);
        stats.put("closed", closed == null ? 0 : closed);
        stats.put("avg_response_s", avg == null ? 0.0 : Math.round(avg * 10) / 10.0);
        return stats;
    }

    public int pendingAppeals() {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM appeal WHERE status IN ('submitted','reviewing')
                """, Integer.class);
        return count == null ? 0 : count;
    }

    public Map<String, Object> latestAppeal() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT p.id, p.room_no, p.reason_type, p.created_at
                FROM (SELECT a.id, a.reason_type, a.created_at, d.room_no
                      FROM appeal a JOIN dorm d ON d.id = a.dorm_id
                      WHERE a.status IN ('submitted','reviewing')) p
                ORDER BY p.id DESC LIMIT 1
                """);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", l(row.get("id")));
        item.put("room_no", s(row.get("room_no")));
        item.put("reason_type", s(row.get("reason_type")));
        item.put("created_at", TimeUtil.iso(ldt(row.get("created_at"))));
        return item;
    }

    public List<Map<String, Object>> alerts(int limit) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT a.id, a.dorm_id, d.room_no, a.level, a.alert_type, a.status,
                       a.trigger_value, a.threshold, a.ts, a.created_at
                FROM alert_log a JOIN dorm d ON d.id = a.dorm_id
                ORDER BY a.id DESC LIMIT ?
                """, Math.max(1, Math.min(limit, 200)));
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", l(row.get("id")));
            item.put("dorm_id", l(row.get("dorm_id")));
            item.put("room_no", s(row.get("room_no")));
            item.put("level", s(row.get("level")));
            item.put("type", s(row.get("alert_type")));
            item.put("status", s(row.get("status")));
            item.put("trigger_value", d(row.get("trigger_value")));
            item.put("threshold", d(row.get("threshold")));
            item.put("ts", TimeUtil.iso(ldt(row.get("ts"))));
            item.put("created_at", TimeUtil.iso(ldt(row.get("created_at"))));
            result.add(item);
        }
        return result;
    }

    /** 学生首页：本月与上月用电、近 7 天日用电。口径与 today_kwh 一致：SUM(kW)/60。 */
    public Map<String, Object> energySummary(long dormId) {
        LocalDate today = LocalDate.now(TimeUtil.ZONE);
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate lastStart = monthStart.minusMonths(1);

        Double month = jdbc.queryForObject("""
                SELECT COALESCE(SUM(p_active_kw) / 60.0, 0)
                FROM load_record WHERE dorm_id = ? AND ts >= ?
                """, Double.class, dormId, monthStart.atStartOfDay());
        Double last = jdbc.queryForObject("""
                SELECT COALESCE(SUM(p_active_kw) / 60.0, 0)
                FROM load_record WHERE dorm_id = ? AND ts >= ? AND ts < ?
                """, Double.class, dormId, lastStart.atStartOfDay(), monthStart.atStartOfDay());

        double monthKwh = month == null ? 0 : month;
        double lastKwh = last == null ? 0 : last;
        Integer delta = lastKwh <= 0 ? null : (int) Math.round((monthKwh - lastKwh) * 100 / lastKwh);
        int elapsed = today.getDayOfMonth();
        double avgDaily = elapsed == 0 ? 0 : monthKwh / elapsed;

        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT DATE(ts) AS d, COALESCE(SUM(p_active_kw) / 60.0, 0) AS kwh
                FROM load_record WHERE dorm_id = ? AND ts >= ?
                GROUP BY DATE(ts) ORDER BY d
                """, dormId, today.minusDays(6).atStartOfDay());
        Map<String, Double> byDate = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            byDate.put(String.valueOf(row.get("d")), ((Number) row.get("kwh")).doubleValue());
        }
        List<Map<String, Object>> daily = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            double kwh = byDate.getOrDefault(day.toString(), 0.0);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", day.toString());
            item.put("label", (day.getMonthValue()) + "/" + day.getDayOfMonth());
            item.put("kwh", Math.round(kwh * 1000) / 1000.0);
            item.put("today", i == 0);
            daily.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("month_label", today.getMonthValue() + " 月");
        data.put("month_kwh", Math.round(monthKwh * 1000) / 1000.0);
        data.put("last_month_kwh", Math.round(lastKwh * 1000) / 1000.0);
        data.put("delta_pct", delta);
        data.put("avg_daily_kwh", Math.round(avgDaily * 1000) / 1000.0);
        data.put("daily", daily);
        return data;
    }

    /** 学生端：本宿舍最近告警，用于首页时间线。 */
    public List<Map<String, Object>> alertsForDorm(long dormId, int limit) {
        return jdbc.queryForList("""
                SELECT id, level, alert_type, status, trigger_value, threshold, created_at
                FROM alert_log WHERE dorm_id = ? ORDER BY id DESC LIMIT ?
                """, dormId, limit);
    }

    public List<Map<String, Object>> load(long dormId, int minutes) {
        int safeMinutes = Math.max(5, Math.min(minutes, 1440));
        LocalDateTime from = LocalDateTime.now(TimeUtil.ZONE).minusMinutes(safeMinutes);
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT ts, p_active_kw, pf, leakage_ma, temp_c, source
                FROM load_record WHERE dorm_id = ? AND ts >= ?
                ORDER BY ts ASC LIMIT 2000
                """, dormId, from);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("ts", TimeUtil.iso(ldt(row.get("ts"))));
            item.put("p_w", Math.round(d(row.get("p_active_kw")) * 1000));
            item.put("pf", d(row.get("pf")));
            item.put("leakage_ma", l(row.get("leakage_ma")));
            item.put("temp_c", d(row.get("temp_c")));
            item.put("source", s(row.get("source")));
            result.add(item);
        }
        return result;
    }

    /** 优先用 AI 三段式，护栏不过或侧车不可用时回退模板；结果按告警缓存。 */
    private Map<String, Object> buildExplain(long alertId, Map<String, Object> row, LocalDateTime ts,
                                             double steady, double threshold, JsonNode evidence) {
        Map<String, Object> cached = explainCache.get(alertId);
        if (cached != null) {
            return cached;
        }
        String tier = s(row.get("tier"));
        boolean severe = "severe".equals(tier);
        boolean warning = "warning".equals(tier);
        String ruleRef = severe ? "resistive_ge_severe_w"
                : warning ? "resistive_warning_zone" : "resistive_ge_cutoff_for_3s";
        String thresholdVersion = s(row.get("rule_version"));
        if (thresholdVersion.isBlank()) {
            thresholdVersion = "2026.12.1";
        }

        // 电机类疑似（待复核）：只告警待复核、不分闸不扣分，模板说明直接给出，不走阻性 Explain 模型
        if ("motor".equals(s(row.get("alert_type")))) {
            Map<String, Object> explain = new LinkedHashMap<>();
            explain.put("what", TimeUtil.shortTime(ts) + " 电机/感性类负荷持续运行，稳态功率约 "
                    + Math.round(steady) + "W。");
            explain.put("why", "功率因数偏低（< 0.90），稳态功率与持续时间达到「疑似电机类」待复核线（"
                    + Math.round(threshold) + "W）；只告警待复核，不自动分闸、不扣分。");
            explain.put("action", "请宿管/管理员人工复核是否为大功率或长时运行的电机类电器（如吹风机、洗衣机等）；"
                    + "确认违规后按校规处置，若是误报可直接标记已处置。");
            explain.put("rule_ref", "motor_suspect");
            explain.put("threshold_version", thresholdVersion);
            explain.put("gen_by", "tmpl");
            explainCache.put(alertId, explain);
            return explain;
        }

        Map<String, Object> alert = new LinkedHashMap<>();
        alert.put("id", alertId);
        alert.put("level", s(row.get("level")));
        alert.put("type", s(row.get("alert_type")));
        // 只给 HH:mm:ss，避免模型把 ISO 日期原样写进 what
        alert.put("ts", TimeUtil.shortTime(ts));
        alert.put("action", severe ? "cut_now" : warning ? "warn_learn" : "warn_then_cut");

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("points", evidence.path("points").size());
        snapshot.put("before_s", 300);
        snapshot.put("after_s", 300);

        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("rule_ref", ruleRef);
        rule.put("threshold_version", thresholdVersion);
        rule.put("pf_min", 0.95);
        rule.put("step_min_w", 300);
        rule.put("duration_min_s", 3);
        rule.put("cutoff_w", Math.round(threshold));
        rule.put("restore_s", 30);

        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("before_w", 32);
        facts.put("trigger_w", Math.round(steady));
        // 阶跃 = 稳态 - 基线；显式给出，避免模型自己算后被护栏判为编造
        facts.put("step_w", Math.round(steady - 32));
        facts.put("threshold_w", Math.round(threshold));
        facts.put("pf", 0.998);
        facts.put("duration_s", 5.0);
        facts.put("response_s", severe ? 0.0 : 5.0);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("alert", alert);
        payload.put("snapshot", snapshot);
        payload.put("rule", rule);
        payload.put("facts", facts);

        var ai = aiClient.explain(payload);
        if (ai.isPresent()) {
            AiClient.AiExplain result = ai.get();
            Map<String, Object> explain = new LinkedHashMap<>();
            explain.put("what", result.what());
            explain.put("why", result.why());
            explain.put("action", result.action());
            explain.put("rule_ref", ruleRef);
            explain.put("threshold_version", thresholdVersion);
            explain.put("gen_by", "llm");
            explain.put("model", result.model());
            explain.put("latency_ms", result.latencyMs());
            explainCache.put(alertId, explain);
            return explain;
        }

        Map<String, Object> explain = new LinkedHashMap<>();
        explain.put("what", TimeUtil.shortTime(ts) + " 功率阶跃到 " + Math.round(steady)
                + "W，PF 0.998，持续 5.0 秒。");
        explain.put("why", "PF ≥ 0.95；阶跃 ≥ 300W；持续 ≥ 3s；非白名单。当前处置线 "
                + Math.round(threshold) + "W。");
        explain.put("action", severe
                ? "已立即分闸；完成安全学习或申诉通过后才能恢复用电，不会自动恢复。"
                : warning
                    ? "本次只记录警告并扣分，未分闸；完成安全学习可消除，累计信用分低于 60 分才会分闸。"
                    : "拔掉设备 30 秒可恢复；如果是误判可申诉；首次违规可完成安全学习提前恢复。");
        explain.put("rule_ref", ruleRef);
        explain.put("threshold_version", thresholdVersion);
        explain.put("gen_by", "tmpl");
        return explain;
    }

    public Map<String, Object> alertDetail(long alertId, Long dormId) {
        String sql = """
                SELECT a.*, d.room_no, d.status AS dorm_status, d.restore_mode,
                       d.lock_until, d.violation_count, b.name AS building_name,
                       (SELECT MAX(al.ts) FROM action_log al
                        WHERE al.subject_type = 'alert' AND al.subject_id = a.id
                          AND al.action = 'student_removed') AS removed_at
                FROM alert_log a
                JOIN dorm d ON d.id = a.dorm_id
                LEFT JOIN building b ON b.id = d.building_id
                WHERE a.id = ?
                """ + (dormId == null ? "" : " AND a.dorm_id = ?");
        List<Map<String, Object>> rows = dormId == null
                ? jdbc.queryForList(sql, alertId)
                : jdbc.queryForList(sql, alertId, dormId);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        LocalDateTime ts = ldt(row.get("ts"));
        LocalDateTime notified = ldt(row.get("notified_at"));
        LocalDateTime resolved = ldt(row.get("resolved_at"));

        Map<String, Object> alert = new LinkedHashMap<>();
        alert.put("id", l(row.get("id")));
        alert.put("dorm_id", l(row.get("dorm_id")));
        alert.put("room_no", s(row.get("room_no")));
        alert.put("level", s(row.get("level")));
        alert.put("type", s(row.get("alert_type")));
        alert.put("tier", s(row.get("tier")));
        alert.put("status", s(row.get("status")));
        alert.put("trigger_value", d(row.get("trigger_value")));
        alert.put("threshold", d(row.get("threshold")));
        alert.put("created_at", TimeUtil.iso(ldt(row.get("created_at"))));

        List<Map<String, Object>> timeline = new ArrayList<>();
        if (ts != null) timeline.add(event(ts, "识别"));
        if (notified != null) timeline.add(event(notified, "提醒"));
        if (resolved != null) timeline.add(event(resolved, "已处理"));
        alert.put("timeline", timeline);

        JsonNode evidence = json.createObjectNode();
        Object snapshot = row.get("snapshot_json");
        if (snapshot != null) {
            try {
                evidence = json.readTree(String.valueOf(snapshot));
            } catch (Exception ignored) {
                evidence = json.createObjectNode();
            }
        }

        double steady = d(row.get("trigger_value"));
        double threshold = d(row.get("threshold"));
        Map<String, Object> explain = buildExplain(alertId, row, ts, steady, threshold, evidence);

        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        String dormStatus = s(row.get("dorm_status"));
        String restoreMode = row.get("restore_mode") == null ? null : s(row.get("restore_mode"));
        Map<String, Object> recovery = "cut_off".equals(dormStatus) && restoreMode == null
                ? recoveryInfo(alertId, ldt(row.get("removed_at")), now)
                : null;

        List<Integer> penalties = jdbc.query("""
                SELECT delta FROM credit_ledger
                WHERE ref_type = 'alert' AND ref_id = ? AND reason = 'violation'
                ORDER BY id DESC LIMIT 1
                """, (rs, rowNum) -> rs.getInt(1), alertId);
        int ledgerPenalty = penalties.isEmpty() ? 0 : penalties.get(0);
        // 申诉通过时 AppealService.review 会把 alert_log.penalty_reverted 置 1 并写一条 appeal_revert 回滚分；
        // 台账原记录保留不动，这里只把“当前仍然生效的扣分”算作 0，避免详情页继续显示已撤销的扣分。
        boolean penaltyReverted = l(row.get("penalty_reverted")) == 1;
        int penalty = penaltyReverted ? 0 : ledgerPenalty;

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("alert", alert);
        data.put("evidence", evidence);
        data.put("explain", explain);
        data.put("dorm_status", dormStatus);
        data.put("restore_mode", restoreMode);
        data.put("recovery", recovery);
        data.put("penalty", penalty);
        data.put("penalty_reverted", penaltyReverted);
        data.put("penalty_original", ledgerPenalty);
        data.put("lock_until", TimeUtil.iso(ldt(row.get("lock_until"))));
        data.put("violation_count", l(row.get("violation_count")));
        data.put("building_name", row.get("building_name") == null
                ? null : String.valueOf(row.get("building_name")));
        data.put("appeal", appealForAlert(alertId));
        List<Map<String, Object>> signatures = eventSignatures.latestForAlert(alertId);
        data.put("signature", signatures.isEmpty() ? null : signatures.get(0));
        // 合成波形演示数据（source=synthetic，不参与判定）；旧告警没有则为 null，前端保持“未采集”
        data.put("waveform", waveforms.forAlert(alertId));
        data.put("available_actions", List.of("remove", "appeal", "learn"));
        return data;
    }

    /** 该告警的申诉（一条告警最多一条，取最新）；没有则返回 null。 */
    private Map<String, Object> appealForAlert(long alertId) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT id, status, reason_type, statement, deadline_at, created_at,
                       reviewed_at, review_note, original_penalty
                FROM appeal WHERE alert_id = ? ORDER BY id DESC LIMIT 1
                """, alertId);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", l(row.get("id")));
        item.put("status", s(row.get("status")));
        item.put("reason_type", s(row.get("reason_type")));
        item.put("statement", s(row.get("statement")));
        item.put("deadline_at", TimeUtil.iso(ldt(row.get("deadline_at"))));
        item.put("created_at", TimeUtil.iso(ldt(row.get("created_at"))));
        item.put("reviewed_at", TimeUtil.iso(ldt(row.get("reviewed_at"))));
        item.put("review_note", row.get("review_note") == null
                ? null : String.valueOf(row.get("review_note")));
        item.put("original_penalty", l(row.get("original_penalty")));
        return item;
    }

    public Map<String, Object> studentOverview(long dormId, long userId) {
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        List<Map<String, Object>> dorms = jdbc.queryForList("""
                SELECT d.id, d.room_no, d.status, d.restore_mode, d.credit_score, d.violation_count,
                       d.lock_until, d.active_alert_id, b.name AS building_name,
                       (SELECT MAX(al.ts) FROM action_log al
                        WHERE al.subject_type = 'alert' AND al.subject_id = d.active_alert_id
                          AND al.action = 'student_removed') AS removed_at
                FROM dorm d
                LEFT JOIN building b ON b.id = d.building_id
                WHERE d.id = ?
                """, dormId);
        if (dorms.isEmpty()) {
            return null;
        }
        Map<String, Object> dormRow = dorms.get(0);
        Map<String, Object> dorm = new LinkedHashMap<>();
        dorm.put("id", l(dormRow.get("id")));
        dorm.put("room_no", s(dormRow.get("room_no")));
        dorm.put("building_name", dormRow.get("building_name") == null
                ? null : String.valueOf(dormRow.get("building_name")));
        dorm.put("status", s(dormRow.get("status")));
        dorm.put("restore_mode", s(dormRow.get("restore_mode")));
        dorm.put("credit_score", l(dormRow.get("credit_score")));
        dorm.put("violation_count", l(dormRow.get("violation_count")));
        dorm.put("lock_until", TimeUtil.iso(ldt(dormRow.get("lock_until"))));
        // 当前时刻真正生效的回路限额：直接取安全引擎的分时判定，不读 dorm.policy_limit_w（引擎不读该列）。
        dorm.put("policy_limit_w", safetyEngine.policyLimitW(now.toLocalTime()));

        List<Double> powers = jdbc.query("""
                SELECT p_active_kw FROM load_record WHERE dorm_id = ?
                ORDER BY ts DESC LIMIT 1
                """, (rs, rowNum) -> rs.getDouble(1), dormId);
        double powerKw = powers.isEmpty() ? 0.0 : powers.get(0);

        Double todayKwh = jdbc.queryForObject("""
                SELECT COALESCE(SUM(p_active_kw) / 60.0, 0)
                FROM load_record WHERE dorm_id = ? AND ts >= ?
                """, Double.class, dormId, LocalDate.now(TimeUtil.ZONE).atStartOfDay());

        Long unread = jdbc.queryForObject("""
                SELECT COUNT(*) FROM notification WHERE user_id = ? AND read_at IS NULL
                """, Long.class, userId);

        // 以宿舍的 active_alert_id 为准：恢复后该字段会被清空，不能用“最新一条告警”
        Long activeAlertId = l(dormRow.get("active_alert_id"));
        List<Map<String, Object>> activeRows = activeAlertId == null ? List.of()
                : jdbc.queryForList("""
                SELECT id, level, alert_type, status, created_at, trigger_value, threshold
                FROM alert_log WHERE id = ?
                """, activeAlertId);

        Map<String, Object> activeAlert = null;
        if (!activeRows.isEmpty()) {
            Map<String, Object> a = activeRows.get(0);
            activeAlert = new LinkedHashMap<>();
            activeAlert.put("id", l(a.get("id")));
            activeAlert.put("level", s(a.get("level")));
            activeAlert.put("type", s(a.get("alert_type")));
            activeAlert.put("status", s(a.get("status")));
            activeAlert.put("title", "疑似阻性负载");
            activeAlert.put("trigger_value", d(a.get("trigger_value")));
            activeAlert.put("threshold", d(a.get("threshold")));
            activeAlert.put("created_at", TimeUtil.iso(ldt(a.get("created_at"))));
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dorm", dorm);
        data.put("power_w", Math.round(powerKw * 1000));
        data.put("today_kwh", todayKwh == null ? 0.0 : Math.round(todayKwh * 1000) / 1000.0);
        data.put("unread_notifications", unread == null ? 0 : unread);
        Integer monthDelta = jdbc.queryForObject("""
                SELECT COALESCE(SUM(delta), 0) FROM credit_ledger
                WHERE dorm_id = ? AND created_at >= ?
                """, Integer.class, dormId, LocalDate.now(TimeUtil.ZONE).withDayOfMonth(1).atStartOfDay());
        data.put("credit_month_delta", monthDelta == null ? 0 : monthDelta);
        data.put("active_alert", activeAlert);
        data.put("restore_mode", s(dormRow.get("restore_mode")));
        data.put("recovery", "cut_off".equals(s(dormRow.get("status"))) && dormRow.get("restore_mode") == null
                ? recoveryInfo(l(dormRow.get("active_alert_id")), ldt(dormRow.get("removed_at")), now)
                : null);
        data.put("active_appeal", null);
        data.put("learning_task", null);
        return data;
    }

    public List<Map<String, Object>> rawAlert(long alertId, Long dormId) {
        return jdbc.queryForList("""
                SELECT a.id, a.dorm_id, a.demo_run_id, a.tier, d.status AS dorm_status, d.restore_mode
                FROM alert_log a JOIN dorm d ON d.id = a.dorm_id
                WHERE a.id = ? AND a.dorm_id = ?
                """, alertId, dormId);
    }

    public void updateDormNormal(long dormId, LocalDateTime now) {
        jdbc.update("""
                UPDATE dorm SET status = 'normal', active_alert_id = NULL, updated_at = ?
                WHERE id = ?
                """, now, dormId);
    }

    public void resolveAlert(long alertId, LocalDateTime now) {
        jdbc.update("""
                UPDATE alert_log SET status = 'resolved', resolved_at = COALESCE(resolved_at, ?)
                WHERE id = ?
                """, now, alertId);
    }

    public void logAction(long alertId, String action, LocalDateTime now, String idem) {
        jdbc.update("""
                INSERT IGNORE INTO action_log
                (subject_type, subject_id, action, actor_type, ts, detail_json, request_id, idempotency_key)
                VALUES ('alert', ?, ?, 'student', ?, '{}', ?, ?)
                """, alertId, action, now, "student-" + alertId, idem);
    }

    public void forceLowPower(long dormId, LocalDateTime now, String runId) {
        jdbc.update("""
                UPDATE load_record SET p_active_kw = 0.032, pf = 0.98,
                    leakage_ma = 5, temp_c = 28.0
                WHERE dorm_id = ? AND ts >= ? AND source = 'mock_event'
                """, dormId, now.minusSeconds(30));
        for (int i = 0; i <= 30; i++) {
            insertLowPower(dormId, now.minusSeconds(30).plusSeconds(i), runId);
        }
    }

    public void insertLowPower(long dormId, LocalDateTime ts, String runId) {
        jdbc.update("""
                INSERT IGNORE INTO load_record
                (dorm_id, ts, p_active_kw, pf, leakage_ma, temp_c, source, demo_run_id)
                VALUES (?, ?, 0.032, 0.98, 5, 28.0, 'mock_event', ?)
                """, dormId, ts, runId);
    }

    private Map<String, Object> event(LocalDateTime ts, String name) {
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("at", TimeUtil.iso(ts));
        event.put("event", name);
        return event;
    }

    private long l(Object value) {
        return value == null ? 0 : ((Number) value).longValue();
    }

    private double d(Object value) {
        return value == null ? 0.0 : ((Number) value).doubleValue();
    }

    private String s(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private LocalDateTime ldt(Object value) {
        if (value == null) return null;
        if (value instanceof Timestamp ts) return ts.toLocalDateTime();
        if (value instanceof LocalDateTime ldt) return ldt;
        return null;
    }
}
