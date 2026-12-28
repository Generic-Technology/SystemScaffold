package com.company.system.apiimpl.order;

import com.company.system.api.order.CreateOrderRequest;
import com.company.system.api.order.CreateOrderResponse;
import com.company.system.api.order.GetOrderRequest;
import com.company.system.api.order.GetOrderResponse;
import com.company.system.api.order.OrderApi;
import com.company.system.application.service.order.CreateOrderCommand;
import com.company.system.application.service.order.GetOrderQuery;
import com.company.system.application.service.order.OrderApplicationService;

public final class OrderApiImpl implements OrderApi {
    private final OrderApplicationService orderApplicationService;

    public OrderApiImpl(OrderApplicationService orderApplicationService) {
        this.orderApplicationService = orderApplicationService;
    }

    @Override
    public CreateOrderResponse create(CreateOrderRequest request) {
        var result = orderApplicationService.create(new CreateOrderCommand(request.orderId()));
        return new CreateOrderResponse(result.orderId());
    }

    @Override
    public GetOrderResponse get(GetOrderRequest request) {
        var result = orderApplicationService.get(new GetOrderQuery(request.orderId()));
        return new GetOrderResponse(result.orderId(), result.itemCount());
    }
}
