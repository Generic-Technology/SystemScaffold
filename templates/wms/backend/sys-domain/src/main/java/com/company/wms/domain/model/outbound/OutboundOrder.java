package com.company.wms.domain.model.outbound;

import com.company.wms.domain.model.DomainAggregateRoot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** 出库单聚合根。 */
public final class OutboundOrder implements DomainAggregateRoot<UUID> {
    public enum Status { DRAFT, ALLOCATED, SHIPPED }

    private final UUID id;
    private final UUID warehouseId;
    private final List<OutboundLine> lines = new ArrayList<>();
    private Status status = Status.DRAFT;

    private OutboundOrder(UUID id, UUID warehouseId) {
        this.id = Objects.requireNonNull(id, "id");
        this.warehouseId = Objects.requireNonNull(warehouseId, "warehouseId");
    }

    public static OutboundOrder create(UUID id, UUID warehouseId) {
        return new OutboundOrder(id, warehouseId);
    }

    public void addLine(UUID locationId, String skuCode, int quantity) {
        if (status != Status.DRAFT) {
            throw new IllegalStateException("allocated outbound order cannot be changed");
        }
        lines.add(OutboundLine.create(UUID.randomUUID(), locationId, skuCode, quantity));
    }

    public void markAllocated() {
        if (lines.isEmpty()) {
            throw new IllegalStateException("outbound order must contain a line");
        }
        status = Status.ALLOCATED;
    }

    public void ship() {
        if (status != Status.ALLOCATED) {
            throw new IllegalStateException("only allocated outbound order can be shipped");
        }
        status = Status.SHIPPED;
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID warehouseId() {
        return warehouseId;
    }

    public List<OutboundLine> lines() {
        return List.copyOf(lines);
    }

    public Status status() {
        return status;
    }
}
