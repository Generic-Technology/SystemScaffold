package com.company.wms.api.wms;

public interface WmsApi {
    CreateWarehouseResponse createWarehouse(CreateWarehouseRequest request);

    AddLocationResponse addLocation(AddLocationRequest request);

    ReceiveInboundResponse receiveInbound(ReceiveInboundRequest request);

    GetInventoryResponse getInventory(GetInventoryRequest request);

    CreateOutboundResponse createOutbound(CreateOutboundRequest request);

    ShipOutboundResponse shipOutbound(ShipOutboundRequest request);
}
