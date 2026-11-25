package com.ansu.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 站内发送：通知已经落库，这里只做「已投递」确认，不会失败。 */
@Component
public class StationNotificationSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(StationNotificationSender.class);

    @Override
    public void send(NotificationMessage message) {
        log.debug("站内通知已投递 id={} user={} title={}", message.id(), message.userId(), message.title());
    }
}
