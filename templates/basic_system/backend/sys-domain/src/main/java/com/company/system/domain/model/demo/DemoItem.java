package com.company.system.domain.model.demo;

import com.company.system.domain.model.DomainEntity;

import java.util.Objects;
import java.util.UUID;

/** 示例聚合内部实体。 */
public final class DemoItem implements DomainEntity<UUID> {
    private final UUID id;
    private final String code;
    private final int quantity;

    private DemoItem(UUID id, String code, int quantity) {
        this.id = Objects.requireNonNull(id, "id");
        this.code = Objects.requireNonNull(code, "code");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        this.quantity = quantity;
    }

    static DemoItem create(String code, int quantity) {
        return new DemoItem(UUID.randomUUID(), code, quantity);
    }

    @Override
    public UUID id() {
        return id;
    }

    public String code() {
        return code;
    }

    public int quantity() {
        return quantity;
    }
}
