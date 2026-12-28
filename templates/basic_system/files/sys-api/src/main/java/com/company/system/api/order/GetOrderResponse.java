package com.company.system.api.order;

import java.util.UUID;

public record GetOrderResponse(UUID orderId, int itemCount) {
}
