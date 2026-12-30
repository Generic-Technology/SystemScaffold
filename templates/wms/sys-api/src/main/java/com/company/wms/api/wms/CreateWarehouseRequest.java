package com.company.wms.api.wms;

import java.util.UUID;

public record CreateWarehouseRequest(UUID warehouseId, String code, String name) {
}
