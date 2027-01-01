package com.company.wms.application.service.wms;

import com.company.wms.application.command.Command;

import java.util.Objects;
import java.util.UUID;

public record ShipOutboundCommand(UUID outboundId) implements Command {
    public ShipOutboundCommand {
        Objects.requireNonNull(outboundId, "outboundId");
    }
}
