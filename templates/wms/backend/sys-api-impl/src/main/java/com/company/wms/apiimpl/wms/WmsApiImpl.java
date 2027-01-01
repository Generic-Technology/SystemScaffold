package com.company.wms.apiimpl.wms;

import com.company.wms.api.wms.AddLocationRequest;
import com.company.wms.api.wms.AddLocationResponse;
import com.company.wms.api.wms.CreateOutboundRequest;
import com.company.wms.api.wms.CreateOutboundResponse;
import com.company.wms.api.wms.CreateWarehouseRequest;
import com.company.wms.api.wms.CreateWarehouseResponse;
import com.company.wms.api.wms.GetInventoryRequest;
import com.company.wms.api.wms.GetInventoryResponse;
import com.company.wms.api.wms.ReceiveInboundRequest;
import com.company.wms.api.wms.ReceiveInboundResponse;
import com.company.wms.api.wms.ShipOutboundRequest;
import com.company.wms.api.wms.ShipOutboundResponse;
import com.company.wms.api.wms.WmsApi;
import com.company.wms.application.service.wms.AddLocationCommand;
import com.company.wms.application.service.wms.CreateOutboundCommand;
import com.company.wms.application.service.wms.CreateOutboundLineCommand;
import com.company.wms.application.service.wms.CreateWarehouseCommand;
import com.company.wms.application.service.wms.GetInventoryQuery;
import com.company.wms.application.service.wms.InboundApplicationService;
import com.company.wms.application.service.wms.InventoryApplicationService;
import com.company.wms.application.service.wms.OutboundApplicationService;
import com.company.wms.application.service.wms.ReceiveInboundCommand;
import com.company.wms.application.service.wms.ReceiveInboundLineCommand;
import com.company.wms.application.service.wms.ShipOutboundCommand;
import com.company.wms.application.service.wms.WarehouseApplicationService;

public final class WmsApiImpl implements WmsApi {
    private final WarehouseApplicationService warehouseApplicationService;
    private final InboundApplicationService inboundApplicationService;
    private final InventoryApplicationService inventoryApplicationService;
    private final OutboundApplicationService outboundApplicationService;

    public WmsApiImpl(WarehouseApplicationService warehouseApplicationService,
                      InboundApplicationService inboundApplicationService,
                      InventoryApplicationService inventoryApplicationService,
                      OutboundApplicationService outboundApplicationService) {
        this.warehouseApplicationService = warehouseApplicationService;
        this.inboundApplicationService = inboundApplicationService;
        this.inventoryApplicationService = inventoryApplicationService;
        this.outboundApplicationService = outboundApplicationService;
    }

    @Override
    public CreateWarehouseResponse createWarehouse(CreateWarehouseRequest request) {
        var result = warehouseApplicationService.create(
                new CreateWarehouseCommand(request.warehouseId(), request.code(), request.name()));
        return new CreateWarehouseResponse(result.warehouseId());
    }

    @Override
    public AddLocationResponse addLocation(AddLocationRequest request) {
        var result = warehouseApplicationService.addLocation(
                new AddLocationCommand(request.warehouseId(), request.locationId(), request.code()));
        return new AddLocationResponse(result.locationId());
    }

    @Override
    public ReceiveInboundResponse receiveInbound(ReceiveInboundRequest request) {
        var lines = request.lines().stream()
                .map(line -> new ReceiveInboundLineCommand(line.locationId(), line.skuCode(), line.quantity()))
                .toList();
        var result = inboundApplicationService.receive(
                new ReceiveInboundCommand(request.receiptId(), request.warehouseId(), lines));
        return new ReceiveInboundResponse(result.receiptId());
    }

    @Override
    public GetInventoryResponse getInventory(GetInventoryRequest request) {
        var result = inventoryApplicationService.get(
                new GetInventoryQuery(request.warehouseId(), request.locationId(), request.skuCode()));
        return new GetInventoryResponse(result.inventoryId(), result.warehouseId(), result.locationId(),
                result.skuCode(), result.onHand(), result.reserved(), result.available());
    }

    @Override
    public CreateOutboundResponse createOutbound(CreateOutboundRequest request) {
        var lines = request.lines().stream()
                .map(line -> new CreateOutboundLineCommand(line.locationId(), line.skuCode(), line.quantity()))
                .toList();
        var result = outboundApplicationService.create(
                new CreateOutboundCommand(request.outboundId(), request.warehouseId(), lines));
        return new CreateOutboundResponse(result.outboundId());
    }

    @Override
    public ShipOutboundResponse shipOutbound(ShipOutboundRequest request) {
        var result = outboundApplicationService.ship(new ShipOutboundCommand(request.outboundId()));
        return new ShipOutboundResponse(result.outboundId());
    }
}
