package com.ansu.demo;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ansu.alert.AlertService;
import com.ansu.common.TimeUtil;
import com.ansu.safety.Decision;
import com.ansu.safety.SafetyEngine;

@Service
public class DemoService {

    private static final Logger log = LoggerFactory.getLogger(DemoService.class);

    @Value("${ansu.demo.enabled:true}")
    private boolean demoEnabled;

    private final JdbcTemplate jdbc;
    private final SafetyEngine safetyEngine;
    private final AlertService alertService;

    public DemoService(JdbcTemplate jdbc, SafetyEngine safetyEngine, AlertService alertService) {
        this.jdbc = jdbc;
        this.safetyEngine = safetyEngine;
        this.alertService = alertService;
    }

    public record InjectRequest(String demoRunId, Long dormId, String device,
                                Integer durationS, String scene) {
    }

    private record DeviceProfile(int watts, double pf, int stepW) {
    }

    private DeviceProfile profile(String device) {
        if (device == null) {
            throw new IllegalArgumentException("device 不能为空");
        }
        return switch (device) {
            case "kettle_800", "heat_stick" -> new DeviceProfile(812, 0.998, 780);
            case "heater_650" -> new DeviceProfile(650, 0.98, 620);
            case "hair_dryer_1800" -> new DeviceProfile(1800, 0.80, 1750);
            case "pc_1200" -> new DeviceProfile(1200, 0.97, 900);
            default -> throw new IllegalArgumentException("不支持的设备: " + device);
        };
    }

    @Transactional
    public Map<String, Object> inject(InjectRequest request) {
        if (request.dormId() == null) {
            throw new IllegalArgumentException("dormId 不能为空");
        }
        long dormId = request.dormId();
        List<Map<String, Object>> dormRows = jdbc.queryForList(
                "SELECT status, lock_until FROM dorm WHERE id = ?", dormId);
        if (dormRows.isEmpty()) {
            throw new IllegalArgumentException("寝室不存在: " + dormId);
        }
        Map<String, Object> dormRow = dormRows.get(0);
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE).withNano(0);
        LocalDateTime lockUntil = TimeUtil.toLocal(dormRow.get("lock_until"));
        boolean locked = "locked".equals(String.valueOf(dormRow.get("status")))
                && lockUntil != null && lockUntil.isAfter(now);

        String runId = request.demoRunId();
        if (runId == null || runId.isBlank()) {
            runId = activeRunId();
        }

        DeviceProfile device = profile(request.device());
        String idem = "alert:" + runId + ":" + dormId + ":resistive:" + now;

        List<Long> existing = jdbc.query(
                "SELECT id FROM alert_log WHERE idempotency_key = ?",
                (rs, rowNum) -> rs.getLong(1), idem);
        if (!existing.isEmpty()) {
            long alertId = existing.get(0);
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("run_id", runId);
            data.put("alert_id", alertId);
            data.put("target_state", "warned");
            data.put("expected", "cut_off_after_5s");
            data.put("replayed", true);
            return data;
        }

        List<Map<String, Object>> points = new ArrayList<>();
        long lastEventId = 0;
        for (int i = 0; i < 8; i++) {
            LocalDateTime ts = now.minusSeconds(7L - i);
            boolean hot = i >= 3;
            int powerW = hot ? device.watts() : 32;
            double pf = hot ? device.pf() : 0.98;
            double powerKw = powerW / 1000.0;
            jdbc.update("""
                    INSERT IGNORE INTO load_record
                    (dorm_id, ts, p_active_kw, pf, leakage_ma, temp_c, source, demo_run_id)
                    VALUES (?, ?, ?, ?, ?, ?, 'mock_event', ?)
                    """, dormId, ts, powerKw, pf, 18, hot ? 42.0 : 28.0, runId);
            Long eventId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
            if (eventId != null && eventId > 0) {
                lastEventId = eventId;
            }
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("ts", TimeUtil.iso(ts));
            point.put("p_w", powerW);
            point.put("pf", pf);
            point.put("leakage_ma", 18);
            point.put("temp_c", hot ? 42.0 : 28.0);
            points.add(point);
        }

        Decision decision = safetyEngine.evaluate(device.watts(), device.pf(), device.stepW(),
                5.0, 18, 42, now.toLocalTime());

        // 锁定中：普通功率违规只记录负荷，不建告警、不分闸、不扣分；
        // urgent 漏电/温度属于安全覆盖，仍要告警。
        boolean safetyOverride = "leakage".equals(decision.channel()) || "temp".equals(decision.channel());
        boolean suppressedByLock = locked && decision.violation() && !safetyOverride;

        Long alertId = null;
        if (decision.violation() && !suppressedByLock) {
            alertId = alertService.createAlert(dormId, runId, decision, points, now,
                    switch (decision.channel()) {
                        case "leakage" -> "leakage";
                        case "temp" -> "temp";
                        default -> "resistive";
                    });
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("run_id", runId);
        data.put("event_id", lastEventId);
        data.put("alert_id", alertId);
        data.put("locked", locked);
        data.put("lock_until", TimeUtil.iso(lockUntil));
        data.put("suppressed_by_lock", suppressedByLock);
        data.put("message", suppressedByLock
                ? "宿舍锁定中：本次负荷仅记录，未判定、未分闸、未扣分"
                : null);
        String action = decision.action();
        String targetState = locked ? "locked"
                : "CUT_NOW".equals(action) ? "cut_off"
                : "WARN_LEARN".equals(action) ? "warned"
                : "normal";
        String expected = suppressedByLock ? "none"
                : "CUT_NOW".equals(action) ? "immediate_cut_then_learning_or_appeal"
                : "WARN_LEARN".equals(action) ? "warning_no_cut_learning_required"
                : "none";
        String actualState = jdbc.queryForObject(
                "SELECT status FROM dorm WHERE id = ?", String.class, dormId);
        data.put("target_state", locked ? "locked" : actualState);
        data.put("expected", expected);
        data.put("decision", Map.of(
                "channel", decision.channel(),
                "level", decision.level(),
                "action", decision.action(),
                "rule_ref", decision.ruleRef(),
                "threshold_version", decision.thresholdVersion(),
                "evidence", Map.of(
                        "pf", decision.pf(),
                        "step_w", decision.stepW(),
                        "steady_w", decision.steadyW(),
                        "duration_s", decision.durationS(),
                        "threshold_w", decision.thresholdW()
                )
        ));
        data.put("replayed", false);
        return data;
    }

    @Transactional
    public String switchScene(String scene, Long seed) {
        String safeScene = scene == null ? "violation" : scene;
        if (!List.of("normal", "violation", "appeal", "night").contains(safeScene)) {
            throw new IllegalArgumentException("不支持的场景: " + safeScene);
        }
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        jdbc.update("UPDATE demo_run SET status = 'archived', ended_at = ? WHERE status = 'active'", now);
        jdbc.update("DELETE FROM notification");
        jdbc.update("""
                DELETE p FROM appeal p JOIN alert_log a ON a.id = p.alert_id
                WHERE a.demo_run_id IS NOT NULL
                """);
        jdbc.update("""
                DELETE lr FROM learning_record lr JOIN alert_log a ON a.id = lr.alert_id
                WHERE a.demo_run_id IS NOT NULL
                """);
        jdbc.update("DELETE FROM credit_ledger");
        jdbc.update("DELETE FROM alert_log WHERE demo_run_id IS NOT NULL");
        jdbc.update("DELETE FROM load_record WHERE demo_run_id IS NOT NULL");

        String runId = "run_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        jdbc.update("""
                INSERT INTO demo_run (id, scene, seed, status, started_at)
                VALUES (?, ?, ?, 'active', ?)
                """, runId, safeScene, seed == null ? 20261110L : seed, now);
        jdbc.update("""
                UPDATE dorm
                SET status = 'normal', active_alert_id = NULL, active_run_id = ?,
                    violation_count = 0, credit_score = 100,
                    last_violation_at = NULL, lock_until = NULL, updated_at = ?
                """, runId, now);
        seedRecentLoad(runId);
        return runId;
    }

    /** 切场景/启动时补齐最近 60 分钟采样，避免大屏曲线因数据过期而空白。 */
    private void seedRecentLoad(String runId) {
        List<Long> dormIds = jdbc.query("SELECT id FROM dorm ORDER BY id",
                (rs, rowNum) -> rs.getLong(1));
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        List<Object[]> batch = new ArrayList<>();
        for (Long dormId : dormIds) {
            double base = 0.03 + ((dormId * 7) % 40) / 1000.0;
            for (int i = 60; i >= 0; i--) {
                double wave = Math.sin((i + dormId) / 9.0) * 0.011;
                double kw = Math.max(0.02, base + wave);
                batch.add(new Object[]{dormId, now.minusMinutes(i), kw, 0.98, 5, 28.0,
                        "seed", runId});
            }
        }
        try {
            int[] rows = jdbc.batchUpdate("""
                    INSERT IGNORE INTO load_record
                    (dorm_id, ts, p_active_kw, pf, leakage_ma, temp_c, source, demo_run_id)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, batch);
            int inserted = 0;
            for (int row : rows) {
                if (row > 0) inserted++;
            }
            log.info("demo seed load affected={}/{} run={}", inserted, rows.length, runId);
        } catch (Exception e) {
            log.error("demo seed load failed run={}", runId, e);
        }
    }

    private int tickCount = 0;

    /** 演示用实时负荷：每 5 秒给每间宿舍追加一个采样，曲线随时钟前进。 */
    @Scheduled(fixedDelayString = "${ansu.demo.load-sim-ms:5000}")
    public void simulateLoad() {
        if (!demoEnabled) {
            return;
        }
        String runId = activeRunId();
        List<Map<String, Object>> dorms = jdbc.queryForList("SELECT id, status FROM dorm ORDER BY id");
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        double phase = System.currentTimeMillis() / 60000.0;
        List<Object[]> batch = new ArrayList<>();
        for (Map<String, Object> row : dorms) {
            long dormId = ((Number) row.get("id")).longValue();
            String status = String.valueOf(row.get("status"));
            boolean quiet = "cut_off".equals(status) || "locked".equals(status);
            double base = 0.03 + ((dormId * 7) % 40) / 1000.0;
            double kw = quiet ? 0.032 : Math.max(0.02, base + Math.sin(phase + dormId / 3.0) * 0.01);
            batch.add(new Object[]{dormId, now, kw, 0.98, 5, 28.0, "mock_event", runId});
        }
        jdbc.batchUpdate("""
                INSERT IGNORE INTO load_record
                (dorm_id, ts, p_active_kw, pf, leakage_ma, temp_c, source, demo_run_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, batch);
        if (++tickCount % 12 == 0) {
            jdbc.update("DELETE FROM load_record WHERE ts < ? AND source IN ('seed', 'mock_event')",
                    now.minusHours(2));
        }
    }

    /** 后端启动时若负荷数据已过期，自动补一段，避免演示页空白。 */
    @EventListener(ApplicationReadyEvent.class)
    public void refreshStaleLoad() {
        log.info("refreshStaleLoad enabled={}", demoEnabled);
        if (!demoEnabled) {
            return;
        }
        LocalDateTime latest = jdbc.queryForObject(
                "SELECT MAX(ts) FROM load_record", LocalDateTime.class);
        if (latest != null && latest.isAfter(LocalDateTime.now(TimeUtil.ZONE).minusMinutes(10))) {
            return;
        }
        seedRecentLoad(activeRunId());
    }

    public String activeRunId() {
        List<String> runs = jdbc.query(
                "SELECT id FROM demo_run WHERE status = 'active' ORDER BY created_at DESC LIMIT 1",
                (rs, rowNum) -> rs.getString(1));
        if (!runs.isEmpty()) {
            return runs.get(0);
        }
        return switchScene("violation", 20261110L);
    }

    @Transactional
    public String reset() {
        return switchScene("normal", 20261110L);
    }
}
