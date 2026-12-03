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

/**
 * 采样评估：每 2 秒取每间宿舍最近 30 秒的聚合负荷，按总功率 + PF + 持续时间判定。
 * 多台电器同时/先后接入都会体现在总功率上，不依赖单设备识别。
 */
@Service
public class LoadEvaluator {

    private static final Logger log = LoggerFactory.getLogger(LoadEvaluator.class);

    private final JdbcTemplate jdbc;
    private final SafetyEngine engine;
    private final AlertService alertService;

    public LoadEvaluator(JdbcTemplate jdbc, SafetyEngine engine, AlertService alertService) {
        this.jdbc = jdbc;
        this.engine = engine;
        this.alertService = alertService;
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

        // 只看最近约 5 秒的增量：正常电器陆续接入不会被累加成一个“大阶跃”；
        // 两台电器在同一采样周期内同时启动，才会形成叠加阶跃。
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

        // 从最新往前找连续 ≥300W 的起点，得到持续时间
        int identifyW = 300;
        LocalDateTime start = latestTs;
        for (int i = rows.size() - 1; i >= 0; i--) {
            double kw = ((Number) rows.get(i).get("p_active_kw")).doubleValue() * 1000;
            if (kw < identifyW) break;
            LocalDateTime ts = TimeUtil.toLocal(rows.get(i).get("ts"));
            if (ts != null) start = ts;
        }
        double durationS = Math.max(0, java.time.Duration.between(start, latestTs).toMillis() / 1000.0);

        Decision decision = engine.evaluate(currentW, pf, stepW, durationS,
                leakage, temp, now.toLocalTime());
        if ("NONE".equals(decision.action())) return;
        if (recentlyAlerted(dormId, decision.channel(), now)) return;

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

        long alertId = "resistive".equals(decision.channel())
                ? alertService.createResistiveAlert(dormId, null, decision, points, latestTs)
                : alertService.createAlert(dormId, null, decision, points, latestTs, decision.channel());
        log.info("生成告警 dorm={} alert={} rule={} power={}W step={}W duration={}s",
                dormId, alertId, decision.ruleRef(), currentW, stepW, durationS);
    }

    private boolean recentlyAlerted(long dormId, String type, LocalDateTime now) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM alert_log
                WHERE dorm_id = ? AND alert_type = ? AND status = 'notified' AND ts >= ?
                """, Integer.class, dormId, type, now.minusMinutes(2));
        return count != null && count > 0;
    }
}
