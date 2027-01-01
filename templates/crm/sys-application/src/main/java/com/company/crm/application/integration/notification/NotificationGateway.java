package com.company.crm.application.integration.notification;

import com.company.crm.application.integration.Gateway;

/** 业务层需要的通知能力接口，具体实现位于 sys-infra。 */
public interface NotificationGateway extends Gateway {
    void send(String recipient, String message);
}
