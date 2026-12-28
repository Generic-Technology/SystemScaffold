package com.company.system.infra.integration.order;

import com.company.system.application.integration.order.PaymentGateway;

import java.util.UUID;

/** 外部支付适配器的最小占位实现。 */
public final class InMemoryPaymentGateway implements PaymentGateway {
    @Override
    public void authorize(UUID orderId) {
        // 真实实现由具体系统接入外部支付服务。
    }
}
