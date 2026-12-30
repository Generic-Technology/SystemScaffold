package com.company.wms.application.service.wms;

import java.util.Objects;
import java.util.UUID;

public record CreateWarehouseCommand(UUID warehouseId, String code, String name) {
    public CreateWarehouseCommand {
        Objects.requireNonNull(warehouseId, "warehouseId");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(name, "name");
    }
}
