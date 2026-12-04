package com.ansu.telemetry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class EventSignatureServiceTest {

    @Test
    void highPfStepIsResistiveLike() {
        assertEquals(EventSignatureService.RESISTIVE_LIKE,
                EventSignatureService.classify(500, 0.999).type());
    }

    @Test
    void normalPcIsNotResistive() {
        assertEquals(EventSignatureService.PC_LIKE,
                EventSignatureService.classify(500, 0.980).type());
    }

    @Test
    void lowPfIsMotorLike() {
        assertEquals(EventSignatureService.MOTOR_LIKE,
                EventSignatureService.classify(1800, 0.820).type());
    }

    @Test
    void smallStepIsUnknown() {
        assertEquals(EventSignatureService.UNKNOWN,
                EventSignatureService.classify(100, 0.999).type());
    }
}
