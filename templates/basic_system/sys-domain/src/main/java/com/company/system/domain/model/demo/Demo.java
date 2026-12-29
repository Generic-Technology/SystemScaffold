package com.company.system.domain.model.demo;

import com.company.system.domain.model.DomainAggregateRoot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** 示例聚合根。 */
public final class Demo implements DomainAggregateRoot<UUID> {
    private final UUID id;
    private final List<DemoItem> items = new ArrayList<>();

    private Demo(UUID id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    public static Demo create(UUID id) {
        return new Demo(id);
    }

    @Override
    public UUID id() {
        return id;
    }

    public void addItem(String code, int quantity) {
        items.add(DemoItem.create(code, quantity));
    }

    public List<DemoItem> items() {
        return List.copyOf(items);
    }
}
