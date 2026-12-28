package com.company.system.domain.model.order;

import com.company.system.domain.model.DomainEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** 订单聚合根。 */
public final class Order implements DomainEntity<UUID> {
    private final UUID id;
    private final List<OrderItem> items = new ArrayList<>();

    private Order(UUID id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    public static Order create(UUID id) {
        return new Order(id);
    }

    @Override
    public UUID id() {
        return id;
    }

    public void addItem(String sku, int quantity) {
        items.add(OrderItem.create(sku, quantity));
    }

    public List<OrderItem> items() {
        return List.copyOf(items);
    }
}
