package com.ansu.notify;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationRetryTest {

    @Test
    void backsOffExponentially() {
        assertThat(NotificationRetry.delaySeconds(1)).isEqualTo(60);
        assertThat(NotificationRetry.delaySeconds(2)).isEqualTo(120);
        assertThat(NotificationRetry.delaySeconds(3)).isEqualTo(240);
    }

    @Test
    void clampsOutOfRangeRetryCount() {
        assertThat(NotificationRetry.delaySeconds(0)).isEqualTo(60);
        assertThat(NotificationRetry.delaySeconds(9)).isEqualTo(240);
    }

    @Test
    void nextAttemptAddsDelay() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 25, 22, 0, 0);
        assertThat(NotificationRetry.nextAttempt(now, 2)).isEqualTo(now.plusSeconds(120));
    }

    @Test
    void givesUpAtThirdRetry() {
        assertThat(NotificationRetry.giveUp(1)).isFalse();
        assertThat(NotificationRetry.giveUp(2)).isFalse();
        assertThat(NotificationRetry.giveUp(3)).isTrue();
        assertThat(NotificationRetry.giveUp(4)).isTrue();
    }
}
