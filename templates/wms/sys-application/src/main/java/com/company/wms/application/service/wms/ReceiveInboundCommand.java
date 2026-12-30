package com.company.wms.application.service.wms;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record ReceiveInboundCommand(UUID receiptId, UUID warehouseId, List<ReceiveInboundLineCommand> lines) {
    public ReceiveInboundCommand {
        Objects.requireNonNull(receiptId, "receiptId");
        Objects.requireNonNull(warehouseId, "warehouseId");
        Objects.requireNonNull(lines, "lines");
        lines = List.copyOf(lines);
    }
}
