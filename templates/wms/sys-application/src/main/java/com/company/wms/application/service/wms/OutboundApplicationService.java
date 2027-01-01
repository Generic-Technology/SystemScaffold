package com.company.wms.application.service.wms;

import com.company.wms.application.service.ApplicationService;

public interface OutboundApplicationService extends ApplicationService {
    CreateOutboundResult create(CreateOutboundCommand command);

    ShipOutboundResult ship(ShipOutboundCommand command);
}
