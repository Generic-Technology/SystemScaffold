package com.company.wms.application.service.wms;

import com.company.wms.application.result.ApplicationResult;

import java.util.UUID;

public record GetInventoryResult(UUID inventoryId, UUID warehouseId, UUID locationId, String skuCode,
                                 int onHand, int reserved, int available) implements ApplicationResult {
}
