package com.company.wms.api.wms;

import java.util.UUID;

public record ReceiveInboundLineRequest(UUID locationId, String skuCode, int quantity) {
}
