package com.company.wms.application.service.wms;

import com.company.wms.application.command.Command;

import java.util.Objects;
import java.util.UUID;

public record CreateWarehouseCommand(UUID warehouseId, String code, String name) implements Command {
    public CreateWarehouseCommand {
        Objects.requireNonNull(warehouseId, "warehouseId");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(name, "name");
    }
}
