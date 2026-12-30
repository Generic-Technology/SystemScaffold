package com.company.wms.domain.model.inventory;

import com.company.wms.domain.model.DomainAggregateRoot;

import java.util.Objects;
import java.util.UUID;

/** 以仓库、库位和 SKU 为边界的库存余额聚合。 */
public final class Inventory implements DomainAggregateRoot<UUID> {
    private final UUID id;
    private final UUID warehouseId;
    private final UUID locationId;
    private final String skuCode;
    private int onHand;
    private int reserved;

    private Inventory(UUID id, UUID warehouseId, UUID locationId, String skuCode) {
        this.id = Objects.requireNonNull(id, "id");
        this.warehouseId = Objects.requireNonNull(warehouseId, "warehouseId");
        this.locationId = Objects.requireNonNull(locationId, "locationId");
        this.skuCode = Objects.requireNonNull(skuCode, "skuCode");
        if (skuCode.isBlank()) {
            throw new IllegalArgumentException("skuCode must not be blank");
        }
    }

    public static Inventory create(UUID id, UUID warehouseId, UUID locationId, String skuCode) {
        return new Inventory(id, warehouseId, locationId, skuCode);
    }

    public void receive(int quantity) {
        requirePositive(quantity);
        onHand += quantity;
    }

    public void reserve(int quantity) {
        requirePositive(quantity);
        if (availableQuantity() < quantity) {
            throw new IllegalStateException("insufficient available inventory for " + skuCode);
        }
        reserved += quantity;
    }

    public void shipReserved(int quantity) {
        requirePositive(quantity);
        if (reserved < quantity) {
            throw new IllegalStateException("reserved inventory is insufficient for " + skuCode);
        }
        reserved -= quantity;
        onHand -= quantity;
    }

    public int availableQuantity() {
        return onHand - reserved;
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID warehouseId() {
        return warehouseId;
    }

    public UUID locationId() {
        return locationId;
    }

    public String skuCode() {
        return skuCode;
    }

    public int onHand() {
        return onHand;
    }

    public int reserved() {
        return reserved;
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }
}
