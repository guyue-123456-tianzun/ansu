package com.ansu.safety;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalTime;

import org.junit.jupiter.api.Test;

class SafetyEngineTest {

    private final SafetyEngine engine = new SafetyEngine(new ThresholdService());

    @Test
    void singleLargeResistiveStepTrips() {
        // 一台 800W 阻性设备：新增负荷 800W
        Decision d = engine.evaluate(800, 0.98, 800, 5, 5, 28.0, LocalTime.NOON);
        assertEquals("CUT_NOW", d.action());
        assertEquals("resistive_ge_severe_w", d.ruleRef());
    }

    @Test
    void twoFourHundredWattAppliancesTogetherTrip() {
        // 两台 400W 同时接入：总功率 800W，新增阶跃也是 800W
        Decision d = engine.evaluate(800, 0.98, 800, 5, 5, 28.0, LocalTime.NOON);
        assertEquals("CUT_NOW", d.action());
    }

    @Test
    void accumulatedNormalDevicesDoNotTrip() {
        // 电脑 + 显示器 + 台灯等正常叠加到 1200W，但没有新增 500W 以上的单个阶跃
        Decision d = engine.evaluate(1200, 0.98, 120, 5, 5, 28.0, LocalTime.NOON);
        assertFalse(d.violation());
        assertEquals("NONE", d.action());
    }

    @Test
    void accumulatedLoadBeyondCircuitLimitOnlyNotifies() {
        // 超过回路总功率策略线（白天 2800W），提示过载，但不按违规电器直接分闸
        Decision d = engine.evaluate(2900, 0.98, 100, 5, 5, 28.0, LocalTime.NOON);
        assertEquals("overload", d.channel());
        assertEquals("NOTIFY", d.action());
    }

    @Test
    void fourPersonDormBaselineDoesNotOverload() {
        // 四人宿舍常见基线（4 台台式机 + 灯 + 路由约 2000W）：白天/夜间均不应触发过载
        Decision day = engine.evaluate(2000, 0.98, 120, 5, 5, 28.0, LocalTime.NOON);
        assertEquals("NONE", day.action());
        Decision night = engine.evaluate(2000, 0.98, 120, 5, 5, 28.0, LocalTime.of(23, 30));
        assertEquals("NONE", night.action());
    }

    @Test
    void singleMediumResistiveStepWarns() {
        // 一台 600W 阻性设备：新增阶跃 600W，警告档
        Decision d = engine.evaluate(600, 0.98, 600, 5, 5, 28.0, LocalTime.NOON);
        assertEquals("WARN_LEARN", d.action());
        assertEquals("resistive_warning_zone", d.ruleRef());
    }

    @Test
    void lowPowerDoesNotAlert() {
        Decision d = engine.evaluate(300, 0.98, 250, 5, 5, 28.0, LocalTime.NOON);
        assertFalse(d.violation());
        assertEquals("NONE", d.action());
    }

    @Test
    void motorSuspectHighPowerSteadyLoadFlagsForReview() {
        // 吹风机类：PF 0.82、稳态 1832W、持续 20s、功率平稳 → 待复核（只告警，不分闸不扣分）
        Decision d = engine.evaluateMotorSuspect(1832, 0.82, 20, 0.02);
        assertEquals("motor", d.channel());
        assertEquals("NOTIFY", d.action());
        assertEquals("motor_suspect_high_power", d.ruleRef());
        assertFalse(d.violation());
    }

    @Test
    void motorSuspectLongRunLoadFlagsForReview() {
        // 洗衣机类：PF 0.80、稳态 420W、持续 65s → 待复核
        Decision d = engine.evaluateMotorSuspect(420, 0.80, 65, 0.25);
        assertEquals("motor", d.channel());
        assertEquals("NOTIFY", d.action());
        assertEquals("motor_suspect_long_run", d.ruleRef());
        assertFalse(d.violation());
    }

    @Test
    void motorSuspectDoesNotFlagNormalOrUnsteadyLoads() {
        // 高 PF 电器（电脑/阻性）不触发
        assertNull(engine.evaluateMotorSuspect(1832, 0.95, 30, 0.01));
        // 功率波动大（不平稳）且时长不够 60s → 两个分支都不满足
        assertNull(engine.evaluateMotorSuspect(900, 0.82, 20, 0.25));
        // 时长不够大功率线（15s）
        assertNull(engine.evaluateMotorSuspect(1832, 0.82, 10, 0.01));
        // 长时但功率低于长时线（300W）
        assertNull(engine.evaluateMotorSuspect(200, 0.80, 120, 0.05));
    }
}
