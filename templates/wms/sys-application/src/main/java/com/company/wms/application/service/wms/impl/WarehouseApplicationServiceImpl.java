package com.company.wms.application.service.wms.impl;

import com.company.wms.application.service.wms.AddLocationCommand;
import com.company.wms.application.service.wms.AddLocationResult;
import com.company.wms.application.service.wms.CreateWarehouseCommand;
import com.company.wms.application.service.wms.CreateWarehouseResult;
import com.company.wms.application.service.wms.WarehouseApplicationService;
import com.company.wms.domain.model.warehouse.Warehouse;
import com.company.wms.application.exception.ApplicationException;
import com.company.wms.domain.repository.wms.WarehouseRepository;

public final class WarehouseApplicationServiceImpl implements WarehouseApplicationService {
    private final WarehouseRepository warehouseRepository;

    public WarehouseApplicationServiceImpl(WarehouseRepository warehouseRepository) {
        this.warehouseRepository = warehouseRepository;
    }

    @Override
    public CreateWarehouseResult create(CreateWarehouseCommand command) {
        Warehouse warehouse = Warehouse.create(command.warehouseId(), command.code(), command.name());
        warehouseRepository.save(warehouse);
        return new CreateWarehouseResult(warehouse.id());
    }

    @Override
    public AddLocationResult addLocation(AddLocationCommand command) {
        Warehouse warehouse = warehouseRepository.findById(command.warehouseId())
                .orElseThrow(() -> new ApplicationException("warehouse not found: " + command.warehouseId()));
        var location = warehouse.addLocation(command.locationId(), command.code());
        warehouseRepository.save(warehouse);
        return new AddLocationResult(location.id());
    }
}
