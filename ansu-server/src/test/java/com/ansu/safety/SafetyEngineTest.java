package com.ansu.safety;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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
}
