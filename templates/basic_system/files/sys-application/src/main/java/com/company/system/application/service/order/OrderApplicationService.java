package com.company.system.application.service.order;

public interface OrderApplicationService {
    CreateOrderResult create(CreateOrderCommand command);

    GetOrderResult get(GetOrderQuery query);
}
