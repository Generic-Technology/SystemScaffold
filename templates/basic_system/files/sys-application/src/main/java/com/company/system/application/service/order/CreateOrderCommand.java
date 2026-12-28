package com.company.system.application.service.order;

import java.util.Objects;
import java.util.UUID;

public record CreateOrderCommand(UUID orderId) {
    public CreateOrderCommand {
        Objects.requireNonNull(orderId, "orderId");
    }
}
