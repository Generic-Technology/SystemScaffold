package com.company.wms.infra.repository.wms;

import com.company.wms.domain.model.warehouse.Warehouse;
import com.company.wms.domain.repository.wms.WarehouseRepository;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class InMemoryWarehouseRepository implements WarehouseRepository {
    private final Map<UUID, Warehouse> warehouses = new ConcurrentHashMap<>();

    @Override
    public Optional<Warehouse> findById(UUID id) {
        return Optional.ofNullable(warehouses.get(id));
    }

    @Override
    public void save(Warehouse warehouse) {
        warehouses.put(warehouse.id(), warehouse);
    }
}
