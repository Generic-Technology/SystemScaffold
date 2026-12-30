package com.company.wms.application.service.wms;

import java.util.Objects;
import java.util.UUID;

public record ShipOutboundCommand(UUID outboundId) {
    public ShipOutboundCommand {
        Objects.requireNonNull(outboundId, "outboundId");
    }
}
