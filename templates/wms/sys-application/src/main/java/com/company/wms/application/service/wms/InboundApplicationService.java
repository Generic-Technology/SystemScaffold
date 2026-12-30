package com.company.wms.application.service.wms;

public interface InboundApplicationService {
    ReceiveInboundResult receive(ReceiveInboundCommand command);
}
