package com.ansu.telemetry;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;

/**
 * 电表数据接入前的兜底采样源。
 *
 * 正式部署接入真实电表后，将 TELEMETRY_ENABLED 设为 false；
 * 本类不提供注入、切换场景、重置等测试接口，只维持 5 秒一次的负荷采样。
 */
@Service
public class TelemetryService {

    private static final Logger log = LoggerFactory.getLogger(TelemetryService.class);

    private final JdbcTemplate jdbc;

    @Value("${ansu.telemetry.enabled:true}")
    private boolean enabled;

    private int tickCount = 0;
    /** 每间宿舍的慢漂移，避免曲线变成完全规则的 sine。 */
    private final Map<Long, Double> drift = new ConcurrentHashMap<>();

    public TelemetryService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Scheduled(fixedDelayString = "${ansu.telemetry.tick-ms:5000}")
    public void sample() {
        if (!enabled) return;

        List<Map<String, Object>> dorms = jdbc.queryForList("SELECT id, status FROM dorm ORDER BY id");
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        double phase = System.currentTimeMillis() / 60000.0;
        List<Object[]> batch = new ArrayList<>();
        for (Map<String, Object> row : dorms) {
            long dormId = ((Number) row.get("id")).longValue();
            String status = String.valueOf(row.get("status"));
            boolean quiet = "cut_off".equals(status) || "locked".equals(status);
            double base = 0.03 + ((dormId * 7) % 40) / 1000.0;
            double d = drift.getOrDefault(dormId, 0.0);
            d = Math.max(-0.018, Math.min(0.024, d + java.util.concurrent.ThreadLocalRandom.current().nextGaussian() * 0.003));
            drift.put(dormId, d);
            double wave = Math.sin(phase + dormId / 3.0) * 0.006
                    + Math.sin(phase * 0.37 + dormId) * 0.003;
            double noise = java.util.concurrent.ThreadLocalRandom.current().nextGaussian() * 0.0015;
            double kw = quiet ? 0.032 : Math.max(0.02, base + d + wave + noise);
            batch.add(new Object[]{dormId, now, kw, 0.98, 5, 28.0, "mock_event"});
        }
        jdbc.batchUpdate("""
                INSERT IGNORE INTO load_record
                (dorm_id, ts, p_active_kw, pf, leakage_ma, temp_c, source)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, batch);

        if (++tickCount % 12 == 0) {
            jdbc.update("DELETE FROM load_record WHERE ts < ? AND source IN ('seed', 'mock_event')",
                    now.minusHours(2));
        }
    }

    /** 启动时补齐最近 60 分钟，避免大屏首次打开空白。 */
    @EventListener(ApplicationReadyEvent.class)
    public void seedOnStartup() {
        if (!enabled) return;
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        // 按宿舍补齐，而不是看全局 MAX：某间宿舍被清空后仍能恢复曲线。
        List<Long> missing = jdbc.query("""
                SELECT d.id FROM dorm d
                LEFT JOIN (SELECT dorm_id, MAX(ts) AS latest, COUNT(*) AS cnt FROM load_record GROUP BY dorm_id) l
                  ON l.dorm_id = d.id
                WHERE l.latest IS NULL OR l.latest < ? OR l.cnt < 50
                ORDER BY d.id
                """, (rs, rowNum) -> rs.getLong(1), now.minusMinutes(10));
        if (!missing.isEmpty()) seedRecentLoad(missing);
    }

    private void seedRecentLoad(List<Long> dormIds) {
        LocalDateTime now = LocalDateTime.now(TimeUtil.ZONE);
        List<Object[]> batch = new ArrayList<>();
        for (Long dormId : dormIds) {
            double base = 0.03 + ((dormId * 7) % 40) / 1000.0;
            for (int i = 60; i >= 0; i--) {
                double wave = Math.sin((i + dormId) / 9.0) * 0.008
                        + Math.sin((i * 0.37 + dormId) / 5.0) * 0.004
                        + java.util.concurrent.ThreadLocalRandom.current().nextGaussian() * 0.002;
                double kw = Math.max(0.02, base + wave);
                batch.add(new Object[]{dormId, now.minusMinutes(i), kw, 0.98, 5, 28.0, "seed"});
            }
        }
        try {
            jdbc.batchUpdate("""
                    INSERT IGNORE INTO load_record
                    (dorm_id, ts, p_active_kw, pf, leakage_ma, temp_c, source)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, batch);
            log.info("telemetry seed load rows={}", batch.size());
        } catch (Exception e) {
            log.error("telemetry seed load failed", e);
        }
    }
}
