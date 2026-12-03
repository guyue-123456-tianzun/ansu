package com.ansu.safety;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.LocalTime;

import org.junit.jupiter.api.Test;

class SafetyEngineTest {

    private final SafetyEngine engine = new SafetyEngine(new ThresholdService());

    @Test
    void twoFourHundredWattAppliancesTripAsSevere() {
        // 两台 400W 同时接入：总功率 800W，单次阶跃可能只有 400W
        Decision d = engine.evaluate(800, 0.98, 400, 5, 5, 28.0, LocalTime.NOON);
        assertEquals("CUT_NOW", d.action());
        assertEquals("resistive_ge_severe_w", d.ruleRef());
    }

    @Test
    void twoThreeHundredFiftyWattAppliancesWarn() {
        // 两台 350W：700W，落在警告区，不立即断电
        Decision d = engine.evaluate(700, 0.98, 100, 5, 5, 28.0, LocalTime.NOON);
        assertEquals("WARN_LEARN", d.action());
        assertEquals("resistive_warning_zone", d.ruleRef());
    }

    @Test
    void sequentialSmallStepsStillWarnAtTotalPower() {
        // 先后接入两台 250W：第二次阶跃只有 250W，但总功率已到 500W
        Decision d = engine.evaluate(500, 0.98, 250, 5, 5, 28.0, LocalTime.NOON);
        assertEquals("WARN_LEARN", d.action());
    }

    @Test
    void lowPowerDoesNotAlert() {
        Decision d = engine.evaluate(300, 0.98, 250, 5, 5, 28.0, LocalTime.NOON);
        assertFalse(d.violation());
        assertEquals("NONE", d.action());
    }
}
