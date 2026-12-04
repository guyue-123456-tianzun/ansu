package com.ansu.telemetry;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 软件侧事件签名。
 *
 * 当前没有波形硬件，只使用电表标量：ΔP、PF、持续时间。
 * THD、涌流、V-I 轨迹标记为未采集，不做伪造。
 */
@Service
public class EventSignatureService {

    public static final String RESISTIVE_LIKE = "resistive_like";
    public static final String PC_LIKE = "pc_like";
    public static final String MOTOR_LIKE = "motor_like";
    public static final String UNKNOWN = "unknown";

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public EventSignatureService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    public record Signature(String type, double confidence) {
    }

    /** 无波形时，只用 PF 与阶跃做粗分类。 */
    public static Signature classify(int deltaPw, double pf) {
        if (pf >= 0.985 && deltaPw >= 300) {
            return new Signature(RESISTIVE_LIKE, pf >= 0.995 ? 0.90 : 0.82);
        }
        if (pf < 0.90 && deltaPw >= 300) {
            return new Signature(MOTOR_LIKE, 0.70);
        }
        if (pf >= 0.90 && deltaPw >= 300) {
            return new Signature(PC_LIKE, 0.76);
        }
        return new Signature(UNKNOWN, 0.40);
    }

    public boolean recentlySignedAtLevel(long dormId, String signature, int steadyPw, LocalDateTime at) {
        Integer count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM event_signature
                WHERE dorm_id = ? AND signature = ? AND started_at >= ?
                  AND ABS(steady_p_w - ?) <= 100
                """, Integer.class, dormId, signature, at.minusSeconds(10), steadyPw);
        return count != null && count > 0;
    }

    public int recentResistiveSum(long dormId, LocalDateTime at) {
        Integer sum = jdbc.queryForObject("""
                SELECT COALESCE(SUM(delta_p_w), 0)
                FROM event_signature
                WHERE dorm_id = ? AND signature = ? AND started_at >= ?
                """, Integer.class, dormId, RESISTIVE_LIKE, at.minusSeconds(10));
        return sum == null ? 0 : sum;
    }

    public long record(long dormId, LocalDateTime at, int deltaPw, int steadyPw,
                       double pf, double durationS, Signature signature,
                       int cumulativeW, String decision) {
        Map<String, Object> features = new LinkedHashMap<>();
        features.put("source", "meter_scalar");
        features.put("waveform", false);
        features.put("thd", null);
        features.put("inrush", null);
        features.put("vi_trajectory", null);
        features.put("delta_p_w", deltaPw);
        features.put("steady_p_w", steadyPw);
        features.put("pf", pf);
        features.put("duration_s", durationS);
        features.put("cumulative_w", cumulativeW);

        String featuresJson;
        try {
            featuresJson = json.writeValueAsString(features);
        } catch (Exception e) {
            featuresJson = "{}";
        }

        jdbc.update("""
                INSERT INTO event_signature
                (dorm_id, started_at, delta_p_w, steady_p_w, pf, duration_s,
                 signature, confidence, cumulative_w, decision, features_json)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, dormId, at, deltaPw, steadyPw, pf, durationS,
                signature.type(), signature.confidence(), cumulativeW, decision, featuresJson);

        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    public void attachAlert(long signatureId, long alertId) {
        jdbc.update("UPDATE event_signature SET alert_id = ? WHERE id = ?", alertId, signatureId);
    }

    public List<Map<String, Object>> latestForAlert(long alertId) {
        return jdbc.queryForList("""
                SELECT id, dorm_id, alert_id, started_at, delta_p_w, steady_p_w,
                       pf, duration_s, signature, confidence, cumulative_w, decision, features_json
                FROM event_signature
                WHERE alert_id = ?
                ORDER BY id DESC
                LIMIT 1
                """, alertId);
    }
}
