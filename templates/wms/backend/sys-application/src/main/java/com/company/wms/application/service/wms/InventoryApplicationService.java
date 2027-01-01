package com.company.wms.application.service.wms;

import com.company.wms.application.service.ApplicationService;

public interface InventoryApplicationService extends ApplicationService {
    GetInventoryResult get(GetInventoryQuery query);
}
