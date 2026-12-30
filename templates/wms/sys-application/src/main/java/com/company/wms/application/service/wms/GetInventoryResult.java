package com.company.wms.application.service.wms;

import java.util.UUID;

public record GetInventoryResult(UUID inventoryId, UUID warehouseId, UUID locationId, String skuCode,
                                 int onHand, int reserved, int available) {
}
