package com.company.wms.domain.repository.wms;

import com.company.wms.domain.model.warehouse.Warehouse;
import com.company.wms.domain.repository.DomainRepository;

import java.util.Optional;
import java.util.UUID;

public interface WarehouseRepository extends DomainRepository {
    Optional<Warehouse> findById(UUID id);

    void save(Warehouse warehouse);
}
