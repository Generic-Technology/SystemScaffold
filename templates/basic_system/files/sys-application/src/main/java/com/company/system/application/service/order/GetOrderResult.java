package com.company.system.application.service.order;

import java.util.UUID;

public record GetOrderResult(UUID orderId, int itemCount) {
}
