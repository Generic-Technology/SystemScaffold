package com.company.wms.application.service.wms;

import com.company.wms.application.command.Command;

import java.util.Objects;
import java.util.UUID;

public record AddLocationCommand(UUID warehouseId, UUID locationId, String code) implements Command {
    public AddLocationCommand {
        Objects.requireNonNull(warehouseId, "warehouseId");
        Objects.requireNonNull(locationId, "locationId");
        Objects.requireNonNull(code, "code");
    }
}
