package com.ansu.notify;

/** 站内通知发送器；P0 只做站内投递，后续接短信/微信时新增实现即可。 */
public interface NotificationSender {

    void send(NotificationMessage message);

    record NotificationMessage(long id, long userId, String type, String title, String body,
                               String refType, long refId, int retryCount) {
    }
}
