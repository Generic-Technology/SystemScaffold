package com.company.wms.domain.service.wms;

import com.company.wms.domain.model.inventory.Inventory;
import com.company.wms.domain.service.DomainService;

/** 封装库存预占和出库动作的领域服务。 */
public final class InventoryDomainService implements DomainService {
    public void reserve(Inventory inventory, int quantity) {
        inventory.reserve(quantity);
    }

    public void ship(Inventory inventory, int quantity) {
        inventory.shipReserved(quantity);
    }
}
