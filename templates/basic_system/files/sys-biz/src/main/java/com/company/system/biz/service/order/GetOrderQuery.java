package com.company.system.biz.service.order;

import java.util.Objects;
import java.util.UUID;

public record GetOrderQuery(UUID orderId) {
    public GetOrderQuery {
        Objects.requireNonNull(orderId, "orderId");
    }
}
