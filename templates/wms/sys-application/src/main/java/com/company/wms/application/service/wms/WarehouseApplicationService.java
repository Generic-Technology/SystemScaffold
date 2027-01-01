package com.company.wms.application.service.wms;

import com.company.wms.application.service.ApplicationService;

public interface WarehouseApplicationService extends ApplicationService {
    CreateWarehouseResult create(CreateWarehouseCommand command);

    AddLocationResult addLocation(AddLocationCommand command);
}
