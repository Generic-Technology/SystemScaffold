package com.company.wms.api.wms;

import java.util.UUID;

public record GetInventoryRequest(UUID warehouseId, UUID locationId, String skuCode) {
}
