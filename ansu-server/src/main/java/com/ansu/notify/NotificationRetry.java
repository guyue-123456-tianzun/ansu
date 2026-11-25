package com.ansu.notify;

import java.time.LocalDateTime;

/** outbox 重试策略：失败后按 2^retry × 30s 退避，最多 3 次。 */
public final class NotificationRetry {

    public static final int MAX_RETRY = 3;
    private static final int BASE_SECONDS = 30;

    private NotificationRetry() {
    }

    public static int delaySeconds(int retryCount) {
        int count = Math.max(1, Math.min(retryCount, MAX_RETRY));
        return (int) Math.pow(2, count) * BASE_SECONDS;
    }

    public static LocalDateTime nextAttempt(LocalDateTime now, int retryCount) {
        return now.plusSeconds(delaySeconds(retryCount));
    }

    public static boolean giveUp(int retryCount) {
        return retryCount >= MAX_RETRY;
    }
}
