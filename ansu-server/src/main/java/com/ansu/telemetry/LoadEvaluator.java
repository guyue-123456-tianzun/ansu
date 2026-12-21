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
 * 采样评估：每 2 秒扫描每间宿舍最近 180 秒的聚合负荷（持续时长最长可测约 180 秒），
 * 告警证据快照只取最近 30 秒。
 *
 * 软件版事件签名只用现有电表标量：ΔP、PF、持续时间；
 * 没有波形，THD/涌流/V-I 轨迹明确标记为未采集，不伪造。
 */
@Service
public class LoadEvaluator {

    private static final Logger log = LoggerFactory.getLogger(LoadEvaluator.class);

    /** 评估窗口：兼顾 60 秒级「长时电机类疑似」判定；证据快照仍只取最近 30 秒。 */
    private static final int EVAL_WINDOW_S = 180;
    private static final int EVIDENCE_WINDOW_S = 30;

    private final JdbcTemplate jdbc;
    private final SafetyEngine engine;
    private final AlertService alertService;
    private final EventSignatureService signatures;
    private final ThresholdService thresholds;
    private final SyntheticWaveformService waveforms;

    public LoadEvaluator(JdbcTemplate jdbc, SafetyEngine engine, AlertService alertService,
                         EventSignatureService signatures, ThresholdService thresholds,
                         SyntheticWaveformService waveforms) {
        this.jdbc = jdbc;
        this.engine = engine;
        this.alertService = alertService;
        this.signatures = signatures;
        this.thresholds = thresholds;
        this.waveforms = waveforms;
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
                """, dormId, now.minusSeconds(EVAL_WINDOW_S));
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
        // 证据快照只取最近 30 秒，避免把 180 秒评估窗口全部塞进证据
        List<Map<String, Object>> recentRows = rowsAfter(rows, latestTs.minusSeconds(EVIDENCE_WINDOW_S));

        // 第一层：总功率/回路兜底。先于签名，避免混合签名把大功率事件放过去。
        int limit = circuitLimit(now.toLocalTime());
        if (currentW >= limit) {
            if (!recentlyAlerted(dormId, "overload", now)) {
                Decision overload = new Decision(false, "warn", "overload", "NOTIFY", "power_policy",
                        List.of("当前时段总功率 ≥ " + limit + "W"), 0, limit,
                        currentW, stepW, pf, durationS, thresholds.version());
                createAlert(dormId, overload, recentRows, latestTs);
            }
            return;
        }

        Decision raw = engine.evaluate(currentW, pf, stepW, durationS,
                leakage, temp, now.toLocalTime());

        // 漏电/温度仍要独立处理
        if (isCircuitEvent(raw) && !"NONE".equals(raw.action())) {
            if (!recentlyAlerted(dormId, raw.channel(), now)) {
                createAlert(dormId, raw, recentRows, latestTs);
            }
            return;
        }

        // 第二层：电机类疑似（待复核）——PF 偏低 + 稳态功率/持续时长达标。只告警待复核，不自动分闸、不扣分。
        // 放在 ΔP 门槛之前：吹风机/洗衣机长时间运行时 ΔP 已回到 0，但稳态功率与持续时长仍成立。
        Decision motor = engine.evaluateMotorSuspect(currentW, pf, durationS, steadyRipple(rows, latestTs));
        if (motor != null) {
            if (!recentlyAlerted(dormId, "motor", now)) {
                createAlert(dormId, motor, recentRows, latestTs);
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
                points(recentRows), latestTs);
        signatures.attachAlert(signatureId, alertId);
        waveforms.bindToAlert(dormId, alertId);
        log.info("生成签名告警 dorm={} alert={} type={} step={}W pf={} cumulative={}W",
                dormId, alertId, signature.type(), stepW, pf, cumulative);
    }

    /** 与 SafetyEngine.policyLimitW 同源，避免“展示的限额”和“实际判定的限额”出现两份实现。 */
    private int circuitLimit(java.time.LocalTime time) {
        return engine.policyLimitW(time);
    }

    private boolean isCircuitEvent(Decision decision) {
        return "leakage".equals(decision.channel())
                || "temp".equals(decision.channel());
    }

    private void createAlert(long dormId, Decision decision, List<Map<String, Object>> rows,
                             LocalDateTime eventTime) {
        long alertId = alertService.createAlert(dormId, null, decision,
                points(rows), eventTime, decision.channel());
        waveforms.bindToAlert(dormId, alertId);
        log.info("生成告警 dorm={} alert={} type={} rule={}",
                dormId, alertId, decision.channel(), decision.ruleRef());
    }

    /** 只保留 ts 不早于 from 的行（rows 按 ts 升序）。 */
    private static List<Map<String, Object>> rowsAfter(List<Map<String, Object>> rows, LocalDateTime from) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            LocalDateTime ts = TimeUtil.toLocal(r.get("ts"));
            if (ts != null && !ts.isBefore(from)) {
                out.add(r);
            }
        }
        return out.isEmpty() ? rows : out;
    }

    /**
     * 最近一段连续 ≥300W 稳态（最近 30 秒内、尾段）的功率波动：(max - min) / mean。
     * 样本不足 3 个时返回 1.0（视为不平稳，不触发「稳态平稳」类判定）。
     */
    private static double steadyRipple(List<Map<String, Object>> rows, LocalDateTime latestTs) {
        LocalDateTime from = latestTs.minusSeconds(30);
        List<Double> tail = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            LocalDateTime ts = TimeUtil.toLocal(r.get("ts"));
            if (ts == null || ts.isBefore(from)) {
                continue;
            }
            double w = ((Number) r.get("p_active_kw")).doubleValue() * 1000;
            if (w < 300) {
                tail.clear();
                continue;
            }
            tail.add(w);
        }
        if (tail.size() < 3) {
            return 1.0;
        }
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        double sum = 0;
        for (double w : tail) {
            min = Math.min(min, w);
            max = Math.max(max, w);
            sum += w;
        }
        double mean = sum / tail.size();
        return mean <= 0 ? 1.0 : (max - min) / mean;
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
