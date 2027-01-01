package com.company.wms.api.wms;

import com.company.wms.api.ApiRequest;

import java.util.UUID;

public record CreateWarehouseRequest(UUID warehouseId, String code, String name) implements ApiRequest {
}
