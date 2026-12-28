package com.company.system.api.order;

public interface OrderApi {
    CreateOrderResponse create(CreateOrderRequest request);

    GetOrderResponse get(GetOrderRequest request);
}
