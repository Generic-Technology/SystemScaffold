package com.company.wms.api.wms;

import java.util.UUID;

public record CreateOutboundLineRequest(UUID locationId, String skuCode, int quantity) {
}
