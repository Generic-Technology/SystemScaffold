package com.company.system.biz.service.order;

public interface OrderBizService {
    CreateOrderResult create(CreateOrderCommand command);

    GetOrderResult get(GetOrderQuery query);
}
