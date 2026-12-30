package com.company.wms.domain.model.inbound;

import com.company.wms.domain.model.DomainAggregateRoot;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** 入库单聚合根。 */
public final class InboundReceipt implements DomainAggregateRoot<UUID> {
    public enum Status { DRAFT, RECEIVED }

    private final UUID id;
    private final UUID warehouseId;
    private final List<InboundLine> lines = new ArrayList<>();
    private Status status = Status.DRAFT;

    private InboundReceipt(UUID id, UUID warehouseId) {
        this.id = Objects.requireNonNull(id, "id");
        this.warehouseId = Objects.requireNonNull(warehouseId, "warehouseId");
    }

    public static InboundReceipt create(UUID id, UUID warehouseId) {
        return new InboundReceipt(id, warehouseId);
    }

    public void addLine(UUID locationId, String skuCode, int quantity) {
        if (status != Status.DRAFT) {
            throw new IllegalStateException("received inbound receipt cannot be changed");
        }
        lines.add(InboundLine.create(UUID.randomUUID(), locationId, skuCode, quantity));
    }

    public void receive() {
        if (lines.isEmpty()) {
            throw new IllegalStateException("inbound receipt must contain a line");
        }
        status = Status.RECEIVED;
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID warehouseId() {
        return warehouseId;
    }

    public List<InboundLine> lines() {
        return List.copyOf(lines);
    }

    public Status status() {
        return status;
    }
}
