package com.company.wms.application.service.wms;

import com.company.wms.application.query.Query;

import java.util.Objects;
import java.util.UUID;

public record GetInventoryQuery(UUID warehouseId, UUID locationId, String skuCode) implements Query {
    public GetInventoryQuery {
        Objects.requireNonNull(warehouseId, "warehouseId");
        Objects.requireNonNull(locationId, "locationId");
        Objects.requireNonNull(skuCode, "skuCode");
    }
}
