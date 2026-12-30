package com.company.wms.application.service.wms;

import java.util.Objects;
import java.util.UUID;

public record CreateOutboundLineCommand(UUID locationId, String skuCode, int quantity) {
    public CreateOutboundLineCommand {
        Objects.requireNonNull(locationId, "locationId");
        Objects.requireNonNull(skuCode, "skuCode");
    }
}
