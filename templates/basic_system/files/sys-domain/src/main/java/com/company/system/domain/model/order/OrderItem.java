package com.company.system.domain.model.order;

import com.company.system.domain.model.DomainEntity;

import java.util.Objects;
import java.util.UUID;

/** 订单聚合内部实体。 */
public final class OrderItem implements DomainEntity<UUID> {
    private final UUID id;
    private final String sku;
    private final int quantity;

    private OrderItem(UUID id, String sku, int quantity) {
        this.id = Objects.requireNonNull(id, "id");
        this.sku = Objects.requireNonNull(sku, "sku");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        this.quantity = quantity;
    }

    static OrderItem create(String sku, int quantity) {
        return new OrderItem(UUID.randomUUID(), sku, quantity);
    }

    @Override
    public UUID id() {
        return id;
    }

    public String sku() {
        return sku;
    }

    public int quantity() {
        return quantity;
    }
}
