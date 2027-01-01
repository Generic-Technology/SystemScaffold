package com.company.wms.api.wms;

import com.company.wms.api.ApiRequest;

import java.util.UUID;

public record AddLocationRequest(UUID warehouseId, UUID locationId, String code) implements ApiRequest {
}
