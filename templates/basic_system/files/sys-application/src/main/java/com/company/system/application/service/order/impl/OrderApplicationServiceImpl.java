package com.company.system.application.service.order.impl;

import com.company.system.application.exception.ApplicationException;
import com.company.system.application.service.order.CreateOrderCommand;
import com.company.system.application.service.order.CreateOrderResult;
import com.company.system.application.service.order.GetOrderQuery;
import com.company.system.application.service.order.GetOrderResult;
import com.company.system.application.service.order.OrderApplicationService;
import com.company.system.domain.model.order.Order;
import com.company.system.domain.repository.order.OrderRepository;

public final class OrderApplicationServiceImpl implements OrderApplicationService {
    private final OrderRepository orderRepository;

    public OrderApplicationServiceImpl(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public CreateOrderResult create(CreateOrderCommand command) {
        Order order = Order.create(command.orderId());
        orderRepository.save(order);
        return new CreateOrderResult(order.id());
    }

    @Override
    public GetOrderResult get(GetOrderQuery query) {
        Order order = orderRepository.findById(query.orderId())
                .orElseThrow(() -> new ApplicationException("order not found: " + query.orderId()));
        return new GetOrderResult(order.id(), order.items().size());
    }
}
