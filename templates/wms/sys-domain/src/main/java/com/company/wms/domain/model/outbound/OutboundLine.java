package com.company.wms.domain.model.outbound;

import com.company.wms.domain.model.DomainEntity;

import java.util.Objects;
import java.util.UUID;

/** 出库单明细。 */
public final class OutboundLine implements DomainEntity<UUID> {
    private final UUID id;
    private final UUID locationId;
    private final String skuCode;
    private final int quantity;

    private OutboundLine(UUID id, UUID locationId, String skuCode, int quantity) {
        this.id = Objects.requireNonNull(id, "id");
        this.locationId = Objects.requireNonNull(locationId, "locationId");
        this.skuCode = Objects.requireNonNull(skuCode, "skuCode");
        if (skuCode.isBlank() || quantity <= 0) {
            throw new IllegalArgumentException("skuCode must not be blank and quantity must be positive");
        }
        this.quantity = quantity;
    }

    static OutboundLine create(UUID id, UUID locationId, String skuCode, int quantity) {
        return new OutboundLine(id, locationId, skuCode, quantity);
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID locationId() {
        return locationId;
    }

    public String skuCode() {
        return skuCode;
    }

    public int quantity() {
        return quantity;
    }
}
