package com.company.wms.application.service.wms;

import java.util.Objects;
import java.util.UUID;

public record ReceiveInboundLineCommand(UUID locationId, String skuCode, int quantity) {
    public ReceiveInboundLineCommand {
        Objects.requireNonNull(locationId, "locationId");
        Objects.requireNonNull(skuCode, "skuCode");
    }
}
