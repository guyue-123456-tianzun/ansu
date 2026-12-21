package com.ansu.telemetry;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.ansu.common.TimeUtil;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 合成波形片段（演示用，不参与判定）。
 *
 * 注入场景时预先写入一条「待绑定」合成波形记录（source=synthetic，10 kHz 模拟），
 * LoadEvaluator 生成告警后把最近一条待绑定记录挂到该告警上；告警详情页据此展示
 * 「波形 / V-I（合成演示）」面板。真实采集接入前，旧告警/未注入场景保持“未采集”。
 */
@Service
public class SyntheticWaveformService {

    public static final String SOURCE_SYNTHETIC = "synthetic";
    public static final int SAMPLE_RATE_HZ = 10_000;

    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public SyntheticWaveformService(JdbcTemplate jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /** 注入场景时调用：清理该宿舍此前未绑定的合成波形，并写入一条新的待绑定记录。 */
    public void prepare(long dormId, String scenario) {
        Map<String, Object> features = features(scenario);
        if (features == null) {
            return;
        }
        try {
            jdbc.update("DELETE FROM waveform_snippet WHERE dorm_id = ? AND alert_id IS NULL", dormId);
            jdbc.update("""
                    INSERT INTO waveform_snippet
                    (alert_id, dorm_id, scenario, source, sample_rate_hz, features_json, vi_trajectory_json, created_at)
                    VALUES (NULL, ?, ?, ?, ?, ?, ?, ?)
                    """, dormId, scenario, SOURCE_SYNTHETIC, SAMPLE_RATE_HZ,
                    json.writeValueAsString(features),
                    json.writeValueAsString(trajectory(scenario)),
                    LocalDateTime.now(TimeUtil.ZONE));
        } catch (Exception ignored) {
            // 合成波形只是演示附件，失败不影响注入主流程
        }
    }

    /** 告警生成后调用：把该宿舍最近一条（5 分钟内）待绑定合成波形挂到此告警上。 */
    public void bindToAlert(long dormId, long alertId) {
        try {
            List<Long> pending = jdbc.query("""
                    SELECT id FROM waveform_snippet
                    WHERE dorm_id = ? AND alert_id IS NULL AND created_at >= ?
                    ORDER BY id DESC LIMIT 1
                    """, (rs, rowNum) -> rs.getLong(1), dormId,
                    LocalDateTime.now(TimeUtil.ZONE).minusMinutes(5));
            if (!pending.isEmpty()) {
                jdbc.update("UPDATE waveform_snippet SET alert_id = ? WHERE id = ?", alertId, pending.get(0));
            }
        } catch (Exception ignored) {
            // ignore
        }
    }

    /** 告警详情用：返回该告警挂载的合成波形；没有则返回 null。 */
    public Map<String, Object> forAlert(long alertId) {
        List<Map<String, Object>> rows;
        try {
            rows = jdbc.queryForList("""
                    SELECT id, scenario, source, sample_rate_hz, features_json, vi_trajectory_json, created_at
                    FROM waveform_snippet WHERE alert_id = ? ORDER BY id DESC LIMIT 1
                    """, alertId);
        } catch (Exception e) {
            return null;
        }
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", row.get("id"));
        data.put("scenario", row.get("scenario"));
        data.put("source", row.get("source"));
        data.put("synthetic", SOURCE_SYNTHETIC.equals(String.valueOf(row.get("source"))));
        data.put("sample_rate_hz", row.get("sample_rate_hz"));
        data.put("features", parse(String.valueOf(row.get("features_json"))));
        data.put("vi_trajectory", parse(String.valueOf(row.get("vi_trajectory_json"))));
        data.put("created_at", TimeUtil.iso(TimeUtil.toLocal(row.get("created_at"))));
        return data;
    }

    private Object parse(String text) {
        try {
            return json.readValue(text, Object.class);
        } catch (Exception e) {
            return null;
        }
    }

    /** 各注入场景的合成波形特征（仅演示用，不是实测值）。 */
    private static Map<String, Object> features(String scenario) {
        if (scenario == null) {
            return null;
        }
        return switch (scenario) {
            case "heater", "two_heaters" -> feat("阻性（近正弦同相）", 3.2, 2.4, 1.2, 0.6, 1.03, 1.42, "接近直线（无回环）", 0.01);
            case "mixed" -> feat("混合（阻性 + 开关电源）", 9.8, 6.5, 4.8, 2.9, 1.45, 1.90, "轻微回环（混合特征）", 0.12);
            case "motor" -> feat("电机 / 感性（相位滞后）", 18.5, 11.8, 8.4, 4.2, 3.20, 2.15, "回环 + 相位滞后", 0.42);
            case "washer" -> feat("电机 / 感性（长时运行）", 14.2, 9.6, 6.1, 3.0, 2.80, 2.00, "回环 + 相位滞后", 0.36);
            case "normal" -> feat("开关电源 + 照明（正常多设备）", 22.4, 14.0, 9.2, 5.1, 1.80, 2.40, "畸变回环", 0.20);
            default -> null;
        };
    }

    private static Map<String, Object> feat(String waveformType, double thd, double h3, double h5, double h7,
                                            double inrush, double crest, String viShape, double viArea) {
        Map<String, Object> f = new LinkedHashMap<>();
        f.put("waveform_type", waveformType);
        f.put("frequency_hz", 50);
        f.put("window_ms", 200);
        f.put("thd_i_pct", thd);
        f.put("h3_pct", h3);
        f.put("h5_pct", h5);
        f.put("h7_pct", h7);
        f.put("inrush_x", inrush);
        f.put("crest", crest);
        f.put("vi_shape", viShape);
        f.put("vi_area", viArea);
        return f;
    }

    /** 一周期（20ms）归一化 V-I 轨迹：v/i 均为 -1..1，供前端画李萨如图形。 */
    private static Map<String, Object> trajectory(String scenario) {
        List<Double> v = new ArrayList<>();
        List<Double> i = new ArrayList<>();
        int points = 48;
        String kind = switch (scenario == null ? "" : scenario) {
            case "heater", "two_heaters" -> "resistive";
            case "mixed" -> "mixed";
            case "motor", "washer" -> "motor";
            case "normal" -> "pc";
            default -> "resistive";
        };
        for (int k = 0; k < points; k++) {
            double theta = 2 * Math.PI * k / (points - 1);
            double s = Math.sin(theta);
            double c;
            switch (kind) {
                case "motor" -> c = 0.85 * Math.sin(theta - Math.toRadians(38)) + 0.06 * Math.sin(3 * theta);
                case "mixed" -> c = 0.75 * Math.sin(theta) + 0.22 * Math.sin(3 * theta + 0.3);
                case "pc" -> {
                    double a = Math.abs(s);
                    double thr = 0.55;
                    c = a <= thr ? 0 : Math.signum(s) * Math.pow((a - thr) / (1 - thr), 1.2);
                }
                default -> c = 0.9 * s;
            }
            v.add(round3(s));
            i.add(round3(c));
        }
        Map<String, Object> traj = new LinkedHashMap<>();
        traj.put("v", v);
        traj.put("i", i);
        return traj;
    }

    private static double round3(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}