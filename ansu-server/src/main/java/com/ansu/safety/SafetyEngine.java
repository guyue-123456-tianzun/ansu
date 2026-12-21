package com.ansu.safety;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class SafetyEngine {

    private final ThresholdService thresholds;

    public SafetyEngine(ThresholdService thresholds) {
        this.thresholds = thresholds;
    }

    /**
     * 当前时刻生效的回路总功率限额（W），分时规则与 evaluate() 内的判定完全同源：
     * 夜间 23:00-06:00 用 night_limit_w（默认 2500W），洗漱时段 19:00-23:00 用 wash_limit_w（默认 3000W），
     * 其余用 non_wash_limit_w（默认 2800W）——按 2.5mm² + C16 普通插座回路连续容量估算（空调专线不计入）。
     * 供学生端展示“回路阈值”线，避免前端写死数值。
     */
    public int policyLimitW(LocalTime now) {
        boolean night = !now.isBefore(LocalTime.of(23, 0)) || now.isBefore(LocalTime.of(6, 0));
        boolean wash = !now.isBefore(LocalTime.of(19, 0)) && now.isBefore(LocalTime.of(23, 0));
        return night
                ? thresholds.intValue("power_policy.night_limit_w", 2500)
                : wash
                    ? thresholds.intValue("power_policy.wash_limit_w", 3000)
                    : thresholds.intValue("power_policy.non_wash_limit_w", 2800);
    }

    public Decision evaluate(int powerW, double pf, int stepW, double durationS,
                             int leakageMa, double tempC, LocalTime now) {
        List<String> reasons = new ArrayList<>();

        boolean night = !now.isBefore(LocalTime.of(23, 0)) || now.isBefore(LocalTime.of(6, 0));
        int cutoff = night
                ? thresholds.intValue("resistive.night_cutoff_w", 400)
                : thresholds.intValue("resistive.cutoff_w", 500);
        double pfMin = thresholds.doubleValue("resistive.pf_min", 0.95);
        double durationMin = thresholds.doubleValue("resistive.duration_s", 3);
        int identify = thresholds.intValue("resistive.identify_w", 300);

        int severe = thresholds.intValue("resistive.severe_w", 800);
        // 违规电器看“新增负荷阶跃”，不是看宿舍总功率：
        // 多个正常电器可以叠加到 800W 以上，但不能因为总功率高就判违规。
        boolean sustained = pf >= pfMin && durationS >= durationMin && stepW >= identify;

        if (sustained && stepW >= severe) {
            reasons.add("PF ≥ " + pfMin);
            reasons.add("持续时间 ≥ " + durationMin + "s");
            reasons.add("新增负荷 ≥ " + severe + "W（严重违规）");
            return new Decision(true, "urgent", "resistive", "CUT_NOW",
                    "resistive_ge_severe_w", reasons,
                    0, severe, powerW, stepW, pf, durationS, thresholds.version());
        }

        if (sustained && stepW >= cutoff) {
            reasons.add("PF ≥ " + pfMin);
            reasons.add("持续时间 ≥ " + durationMin + "s");
            reasons.add("新增负荷 ≥ " + cutoff + "W（警告区）");
            return new Decision(true, "warn", "resistive", "WARN_LEARN",
                    "resistive_warning_zone", reasons,
                    0, cutoff, powerW, stepW, pf, durationS, thresholds.version());
        }

        int limit = policyLimitW(now);

        if (powerW >= limit) {
            reasons.add("当前时段总功率 ≥ " + limit + "W");
            return new Decision(false, "warn", "overload", "NOTIFY", "power_policy",
                    reasons, 0, limit, powerW, stepW, pf, durationS, thresholds.version());
        }

        if (leakageMa >= thresholds.intValue("leakage.urgent_ma", 500)) {
            reasons.add("剩余电流 ≥ 500mA");
            return new Decision(false, "urgent", "leakage", "NOTIFY", "leakage_urgent",
                    reasons, 0, 500, powerW, stepW, pf, durationS, thresholds.version());
        }

        if (tempC >= thresholds.intValue("temp.urgent_c", 90)) {
            reasons.add("温度 ≥ 90℃");
            return new Decision(false, "urgent", "temp", "NOTIFY", "temp_urgent",
                    reasons, 0, 90, powerW, stepW, pf, durationS, thresholds.version());
        }

        return Decision.none(thresholds.version());
    }
}
