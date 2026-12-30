package com.company.wms.infra.repository.wms;

import com.company.wms.domain.model.outbound.OutboundOrder;
import com.company.wms.domain.repository.wms.OutboundOrderRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryOutboundOrderRepository implements OutboundOrderRepository {
    private final Map<UUID, OutboundOrder> orders = new ConcurrentHashMap<>();

    @Override
    public Optional<OutboundOrder> findById(UUID id) {
        return Optional.ofNullable(orders.get(id));
    }

    @Override
    public void save(OutboundOrder order) {
        orders.put(order.id(), order);
    }
}
