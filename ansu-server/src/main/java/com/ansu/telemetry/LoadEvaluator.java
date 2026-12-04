package com.ansu.telemetry;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.ansu.alert.AlertService;
import com.ansu.common.TimeUtil;
import com.ansu.safety.Decision;
import com.ansu.safety.SafetyEngine;
import com.ansu.safety.ThresholdService;

/**
 * 采样评估：每 2 秒取每间宿舍最近 30 秒的聚合负荷。
 *
 * 软件版事件签名只用现有电表标量：ΔP、PF、持续时间；
 * 没有波形，THD/涌流/V-I 轨迹明确标记为未采集，不伪造。
 */
@Service
public class LoadEvaluator {

    private static final Logger log = LoggerFactory.getLogger(LoadEvaluator.class);

    private final JdbcTemplate jdbc;
    private final SafetyEngine engine;
    private final AlertService alertService;
    private final EventSignatureService signatures;
    private final ThresholdService thresholds;

    public LoadEvaluator(JdbcTemplate jdbc, SafetyEngine engine, AlertService alertService,
                         EventSignatureService signatures, ThresholdService thresholds) {
        this.jdbc = jdbc;
        this.engine = engine;
        this.alertService = alertService;
        this.signatures = signatures;
        this.thresholds = thresholds;
    }

    @Scheduled(fixedDelayString = "${ansu.telemetry.evaluate-ms:2000}")
    public void evaluate() {
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        List<Map<String, Object>> dorms = jdbc.queryForList("""
                SELECT id FROM dorm
                WHERE status = 'normal'
                ORDER BY id
                """);

        for (Map<String, Object> row : dorms) {
            long dormId = ((Number) row.get("id")).longValue();
            try {
                evaluateDorm(dormId, now);
            } catch (Exception e) {
                log.warn("评估宿舍 {} 失败：{}", dormId, e.getMessage());
            }
        }
    }

    private void evaluateDorm(long dormId, LocalDateTime now) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT ts, p_active_kw, pf, leakage_ma, temp_c
                FROM load_record
                WHERE dorm_id = ? AND ts >= ?
                ORDER BY ts ASC
                """, dormId, now.minusSeconds(30));
        if (rows.size() < 2) return;

        Map<String, Object> latest = rows.get(rows.size() - 1);
        LocalDateTime latestTs = TimeUtil.toLocal(latest.get("ts"));
        if (latestTs == null || latestTs.isBefore(now.minusSeconds(15))) return;

        int currentW = (int) Math.round(((Number) latest.get("p_active_kw")).doubleValue() * 1000);
        double pf = ((Number) latest.get("pf")).doubleValue();
        int leakage = ((Number) latest.get("leakage_ma")).intValue();
        double temp = ((Number) latest.get("temp_c")).doubleValue();

        // 只看最近约 5 秒的增量：正常电器陆续接入不会被累加成一个“大阶跃”
        int baselineW = currentW;
        LocalDateTime baselineTs = latestTs.minusSeconds(5);
        for (int i = rows.size() - 1; i >= 0; i--) {
            LocalDateTime ts = TimeUtil.toLocal(rows.get(i).get("ts"));
            if (ts != null && !ts.isAfter(baselineTs)) {
                baselineW = (int) Math.round(((Number) rows.get(i).get("p_active_kw")).doubleValue() * 1000);
                break;
            }
        }
        int stepW = Math.max(0, currentW - baselineW);

        // 连续 ≥300W 的持续时间
        LocalDateTime start = latestTs;
        for (int i = rows.size() - 1; i >= 0; i--) {
            double kw = ((Number) rows.get(i).get("p_active_kw")).doubleValue() * 1000;
            if (kw < 300) break;
            LocalDateTime ts = TimeUtil.toLocal(rows.get(i).get("ts"));
            if (ts != null) start = ts;
        }
        double durationS = Math.max(0, java.time.Duration.between(start, latestTs).toMillis() / 1000.0);

        // 第一层：总功率/回路兜底。先于签名，避免混合签名把大功率事件放过去。
        int limit = circuitLimit(now.toLocalTime());
        if (currentW >= limit) {
            if (!recentlyAlerted(dormId, "overload", now)) {
                Decision overload = new Decision(false, "warn", "overload", "NOTIFY", "power_policy",
                        List.of("当前时段总功率 ≥ " + limit + "W"), 0, limit,
                        currentW, stepW, pf, durationS, thresholds.version());
                createAlert(dormId, overload, rows, latestTs);
            }
            return;
        }

        Decision raw = engine.evaluate(currentW, pf, stepW, durationS,
                leakage, temp, now.toLocalTime());

        // 漏电/温度仍要独立处理
        if (isCircuitEvent(raw) && !"NONE".equals(raw.action())) {
            if (!recentlyAlerted(dormId, raw.channel(), now)) {
                createAlert(dormId, raw, rows, latestTs);
            }
            return;
        }

        if (stepW < 300 || durationS < 3) return;

        EventSignatureService.Signature signature = EventSignatureService.classify(stepW, pf);
        if (signatures.recentlySignedAtLevel(dormId, signature.type(), currentW, latestTs)) return;

        int prior = EventSignatureService.RESISTIVE_LIKE.equals(signature.type())
                ? signatures.recentResistiveSum(dormId, latestTs)
                : 0;
        int cumulative = EventSignatureService.RESISTIVE_LIKE.equals(signature.type())
                ? prior + stepW
                : 0;

        Decision decision = null;
        if (EventSignatureService.RESISTIVE_LIKE.equals(signature.type())) {
            if (cumulative >= 800 && stepW < 800) {
                decision = new Decision(true, "urgent", "resistive", "CUT_NOW",
                        "resistive_cumulative", List.of("同签名累计 ≥ 800W"),
                        0, 800, currentW, cumulative, pf, durationS, raw.thresholdVersion());
            } else if (stepW >= 500 && "resistive".equals(raw.channel())) {
                decision = raw;
            }
        }

        String decisionText = decision == null ? "none" : decision.action();
        long signatureId = signatures.record(dormId, latestTs, stepW, currentW, pf,
                durationS, signature, cumulative, decisionText);

        if (decision == null) {
            log.info("事件签名 dorm={} type={} step={}W pf={} cumulative={}W decision=none",
                    dormId, signature.type(), stepW, pf, cumulative);
            return;
        }

        if (recentlyAlerted(dormId, "resistive", now)) return;
        long alertId = alertService.createResistiveAlert(dormId, null, decision,
                points(rows), latestTs);
        signatures.attachAlert(signatureId, alertId);
        log.info("生成签名告警 dorm={} alert={} type={} step={}W pf={} cumulative={}W",
                dormId, alertId, signature.type(), stepW, pf, cumulative);
    }

    private int circuitLimit(java.time.LocalTime time) {
        boolean night = !time.isBefore(java.time.LocalTime.of(23, 0))
                || time.isBefore(java.time.LocalTime.of(6, 0));
        boolean wash = !time.isBefore(java.time.LocalTime.of(19, 0))
                && time.isBefore(java.time.LocalTime.of(23, 0));
        return night
                ? thresholds.intValue("power_policy.night_limit_w", 400)
                : wash
                    ? thresholds.intValue("power_policy.wash_limit_w", 2000)
                    : thresholds.intValue("power_policy.non_wash_limit_w", 1500);
    }

    private boolean isCircuitEvent(Decision decision) {
        return "leakage".equals(decision.channel())
                || "temp".equals(decision.channel());
    }

    private void createAlert(long dormId, Decision decision, List<Map<String, Object>> rows,
                             LocalDateTime eventTime) {
        long alertId = alertService.createAlert(dormId, null, decision,
                points(rows), eventTime, decision.channel());
        log.info("生成回路告警 dorm={} alert={} type={} rule={}",
                dormId, alertId, decision.channel(), decision.ruleRef());
    }

    private List<Map<String, Object>> points(List<Map<String, Object>> rows) {
        List<Map<String, Object>> points = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("ts", r.get("ts"));
            point.put("p_w", Math.round(((Number) r.get("p_active_kw")).doubleValue() * 1000));
            point.put("pf", r.get("pf"));
            point.put("leakage_ma", r.get("leakage_ma"));
            point.put("temp_c", r.get("temp_c"));
            points.add(point);
        }
        return points;
    }

    private boolean recentlyAlerted(long dormId, String type, LocalDateTime now) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM alert_log
                WHERE dorm_id = ? AND alert_type = ? AND status = 'notified' AND ts >= ?
                """, Integer.class, dormId, type, now.minusMinutes(2));
        return count != null && count > 0;
    }
}
