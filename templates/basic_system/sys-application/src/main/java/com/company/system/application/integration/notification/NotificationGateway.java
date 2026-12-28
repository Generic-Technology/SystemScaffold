package com.company.system.application.integration.notification;

/** 业务层需要的通知能力接口，具体实现位于 sys-infra。 */
public interface NotificationGateway {
    void send(String recipient, String message);
}
