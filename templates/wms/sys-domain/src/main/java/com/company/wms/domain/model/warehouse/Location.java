package com.company.wms.domain.model.warehouse;

import com.company.wms.domain.model.DomainEntity;

import java.util.Objects;
import java.util.UUID;

/** 仓库内的库存存放位置。 */
public final class Location implements DomainEntity<UUID> {
    private final UUID id;
    private final UUID warehouseId;
    private final String code;

    private Location(UUID id, UUID warehouseId, String code) {
        this.id = Objects.requireNonNull(id, "id");
        this.warehouseId = Objects.requireNonNull(warehouseId, "warehouseId");
        this.code = Objects.requireNonNull(code, "code");
        if (code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
    }

    static Location create(UUID id, UUID warehouseId, String code) {
        return new Location(id, warehouseId, code);
    }

    @Override
    public UUID id() {
        return id;
    }

    public UUID warehouseId() {
        return warehouseId;
    }

    public String code() {
        return code;
    }
}
