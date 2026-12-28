package com.company.system.application.integration.order;

import java.util.UUID;

/** 业务层需要的支付能力接口，具体实现位于 sys-infra。 */
public interface PaymentGateway {
    void authorize(UUID orderId);
}
