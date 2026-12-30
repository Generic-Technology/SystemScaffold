package com.company.wms.application.service.wms.impl;

import com.company.wms.application.exception.ApplicationException;
import com.company.wms.application.service.wms.GetInventoryQuery;
import com.company.wms.application.service.wms.GetInventoryResult;
import com.company.wms.application.service.wms.InventoryApplicationService;
import com.company.wms.domain.model.inventory.Inventory;
import com.company.wms.domain.repository.wms.InventoryRepository;

public final class InventoryApplicationServiceImpl implements InventoryApplicationService {
    private final InventoryRepository inventoryRepository;

    public InventoryApplicationServiceImpl(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    @Override
    public GetInventoryResult get(GetInventoryQuery query) {
        Inventory inventory = inventoryRepository
                .findByWarehouseLocationAndSku(query.warehouseId(), query.locationId(), query.skuCode())
                .orElseThrow(() -> new ApplicationException("inventory not found for " + query.skuCode()));
        return new GetInventoryResult(inventory.id(), inventory.warehouseId(), inventory.locationId(),
                inventory.skuCode(), inventory.onHand(), inventory.reserved(), inventory.availableQuantity());
    }
}
