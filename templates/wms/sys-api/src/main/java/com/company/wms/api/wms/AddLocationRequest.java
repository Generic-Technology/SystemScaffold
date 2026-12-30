package com.company.wms.api.wms;

import java.util.UUID;

public record AddLocationRequest(UUID warehouseId, UUID locationId, String code) {
}
