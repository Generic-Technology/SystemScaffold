package com.company.wms.api.wms;

import com.company.wms.api.ApiRequest;

import java.util.UUID;

public record GetInventoryRequest(UUID warehouseId, UUID locationId, String skuCode) implements ApiRequest {
}
