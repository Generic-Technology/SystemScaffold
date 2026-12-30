package com.company.wms.api.wms;

import java.util.UUID;

public record GetInventoryResponse(UUID inventoryId, UUID warehouseId, UUID locationId, String skuCode,
                                   int onHand, int reserved, int available) {
}
