package com.company.system.apiimpl.order;

import com.company.system.api.order.CreateOrderRequest;
import com.company.system.api.order.CreateOrderResponse;
import com.company.system.api.order.GetOrderRequest;
import com.company.system.api.order.GetOrderResponse;
import com.company.system.api.order.OrderApi;
import com.company.system.biz.service.order.CreateOrderCommand;
import com.company.system.biz.service.order.GetOrderQuery;
import com.company.system.biz.service.order.OrderBizService;

public final class OrderApiImpl implements OrderApi {
    private final OrderBizService orderBizService;

    public OrderApiImpl(OrderBizService orderBizService) {
        this.orderBizService = orderBizService;
    }

    @Override
    public CreateOrderResponse create(CreateOrderRequest request) {
        var result = orderBizService.create(new CreateOrderCommand(request.orderId()));
        return new CreateOrderResponse(result.orderId());
    }

    @Override
    public GetOrderResponse get(GetOrderRequest request) {
        var result = orderBizService.get(new GetOrderQuery(request.orderId()));
        return new GetOrderResponse(result.orderId(), result.itemCount());
    }
}
