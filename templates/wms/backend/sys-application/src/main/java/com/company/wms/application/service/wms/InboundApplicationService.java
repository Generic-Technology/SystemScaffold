package com.company.wms.application.service.wms;

import com.company.wms.application.service.ApplicationService;

public interface InboundApplicationService extends ApplicationService {
    ReceiveInboundResult receive(ReceiveInboundCommand command);
}
