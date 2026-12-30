package com.company.wms.application.service.wms;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record CreateOutboundCommand(UUID outboundId, UUID warehouseId, List<CreateOutboundLineCommand> lines) {
    public CreateOutboundCommand {
        Objects.requireNonNull(outboundId, "outboundId");
        Objects.requireNonNull(warehouseId, "warehouseId");
        Objects.requireNonNull(lines, "lines");
        lines = List.copyOf(lines);
    }
}
