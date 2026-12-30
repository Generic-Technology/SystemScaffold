package com.company.wms.domain.repository.wms;

import com.company.wms.domain.model.inventory.Inventory;
import com.company.wms.domain.repository.DomainRepository;

import java.util.Optional;
import java.util.UUID;

public interface InventoryRepository extends DomainRepository {
    Optional<Inventory> findByWarehouseLocationAndSku(UUID warehouseId, UUID locationId, String skuCode);

    void save(Inventory inventory);
}
