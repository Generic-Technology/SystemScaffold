package com.company.wms.api.wms;

import com.company.wms.api.Api;

public interface WmsApi extends Api {
    CreateWarehouseResponse createWarehouse(CreateWarehouseRequest request);

    AddLocationResponse addLocation(AddLocationRequest request);

    ReceiveInboundResponse receiveInbound(ReceiveInboundRequest request);

    GetInventoryResponse getInventory(GetInventoryRequest request);

    CreateOutboundResponse createOutbound(CreateOutboundRequest request);

    ShipOutboundResponse shipOutbound(ShipOutboundRequest request);
}
