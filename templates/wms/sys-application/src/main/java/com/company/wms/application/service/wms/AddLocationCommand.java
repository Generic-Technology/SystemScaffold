package com.company.wms.application.service.wms;

import java.util.Objects;
import java.util.UUID;

public record AddLocationCommand(UUID warehouseId, UUID locationId, String code) {
    public AddLocationCommand {
        Objects.requireNonNull(warehouseId, "warehouseId");
        Objects.requireNonNull(locationId, "locationId");
        Objects.requireNonNull(code, "code");
    }
}
