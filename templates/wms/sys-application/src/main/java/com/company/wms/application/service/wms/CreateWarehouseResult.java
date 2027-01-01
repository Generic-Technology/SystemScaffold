package com.company.wms.application.service.wms;

import com.company.wms.application.result.ApplicationResult;

import java.util.UUID;

public record CreateWarehouseResult(UUID warehouseId) implements ApplicationResult {
}
