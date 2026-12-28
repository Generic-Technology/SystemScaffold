package com.company.system.biz.service.order;

import java.util.UUID;

public record GetOrderResult(UUID orderId, int itemCount) {
}
