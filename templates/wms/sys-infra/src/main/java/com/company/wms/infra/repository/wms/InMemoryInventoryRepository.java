package com.company.wms.infra.repository.wms;

import com.company.wms.domain.model.inventory.Inventory;
import com.company.wms.domain.repository.wms.InventoryRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryInventoryRepository implements InventoryRepository {
    private final Map<UUID, Inventory> inventories = new ConcurrentHashMap<>();
    private final Map<InventoryKey, UUID> inventoryKeys = new ConcurrentHashMap<>();

    @Override
    public Optional<Inventory> findByWarehouseLocationAndSku(UUID warehouseId, UUID locationId, String skuCode) {
        UUID inventoryId = inventoryKeys.get(new InventoryKey(warehouseId, locationId, skuCode));
        return inventoryId == null ? Optional.empty() : Optional.ofNullable(inventories.get(inventoryId));
    }

    @Override
    public void save(Inventory inventory) {
        inventories.put(inventory.id(), inventory);
        inventoryKeys.put(new InventoryKey(inventory.warehouseId(), inventory.locationId(), inventory.skuCode()),
                inventory.id());
    }

    private record InventoryKey(UUID warehouseId, UUID locationId, String skuCode) {
    }
}
