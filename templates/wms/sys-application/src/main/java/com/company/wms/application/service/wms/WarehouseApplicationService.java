package com.company.wms.application.service.wms;

public interface WarehouseApplicationService {
    CreateWarehouseResult create(CreateWarehouseCommand command);

    AddLocationResult addLocation(AddLocationCommand command);
}
