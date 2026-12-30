package com.company.wms.application.service.wms;

public interface OutboundApplicationService {
    CreateOutboundResult create(CreateOutboundCommand command);

    ShipOutboundResult ship(ShipOutboundCommand command);
}
