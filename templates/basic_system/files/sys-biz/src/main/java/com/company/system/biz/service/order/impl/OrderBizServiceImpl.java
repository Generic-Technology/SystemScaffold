package com.company.system.biz.service.order.impl;

import com.company.system.biz.exception.BizException;
import com.company.system.biz.service.order.CreateOrderCommand;
import com.company.system.biz.service.order.CreateOrderResult;
import com.company.system.biz.service.order.GetOrderQuery;
import com.company.system.biz.service.order.GetOrderResult;
import com.company.system.biz.service.order.OrderBizService;
import com.company.system.domain.model.order.Order;
import com.company.system.domain.repository.order.OrderRepository;

public final class OrderBizServiceImpl implements OrderBizService {
    private final OrderRepository orderRepository;

    public OrderBizServiceImpl(OrderRepository orderRepository) {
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
                .orElseThrow(() -> new BizException("order not found: " + query.orderId()));
        return new GetOrderResult(order.id(), order.items().size());
    }
}
