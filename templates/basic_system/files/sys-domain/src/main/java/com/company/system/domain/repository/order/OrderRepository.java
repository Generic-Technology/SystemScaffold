package com.company.system.domain.repository.order;

import com.company.system.domain.model.order.Order;
import com.company.system.domain.repository.DomainRepository;

import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends DomainRepository {
    Optional<Order> findById(UUID id);

    void save(Order order);
}
