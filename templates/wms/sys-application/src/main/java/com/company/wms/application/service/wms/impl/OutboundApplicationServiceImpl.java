package com.company.wms.application.service.wms.impl;

import com.company.wms.application.exception.ApplicationException;
import com.company.wms.application.service.wms.CreateOutboundCommand;
import com.company.wms.application.service.wms.CreateOutboundResult;
import com.company.wms.application.service.wms.OutboundApplicationService;
import com.company.wms.application.service.wms.ShipOutboundCommand;
import com.company.wms.application.service.wms.ShipOutboundResult;
import com.company.wms.domain.model.inventory.Inventory;
import com.company.wms.domain.model.outbound.OutboundOrder;
import com.company.wms.domain.repository.wms.InventoryRepository;
import com.company.wms.domain.repository.wms.OutboundOrderRepository;
import com.company.wms.domain.service.wms.InventoryDomainService;

public final class OutboundApplicationServiceImpl implements OutboundApplicationService {
    private final OutboundOrderRepository outboundOrderRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryDomainService inventoryDomainService;

    public OutboundApplicationServiceImpl(OutboundOrderRepository outboundOrderRepository,
                                          InventoryRepository inventoryRepository,
                                          InventoryDomainService inventoryDomainService) {
        this.outboundOrderRepository = outboundOrderRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryDomainService = inventoryDomainService;
    }

    @Override
    public CreateOutboundResult create(CreateOutboundCommand command) {
        OutboundOrder order = OutboundOrder.create(command.outboundId(), command.warehouseId());
        for (var line : command.lines()) {
            Inventory inventory = inventoryRepository
                    .findByWarehouseLocationAndSku(command.warehouseId(), line.locationId(), line.skuCode())
                    .orElseThrow(() -> new ApplicationException("inventory not found for " + line.skuCode()));
            inventoryDomainService.reserve(inventory, line.quantity());
            inventoryRepository.save(inventory);
            order.addLine(line.locationId(), line.skuCode(), line.quantity());
        }
        order.markAllocated();
        outboundOrderRepository.save(order);
        return new CreateOutboundResult(order.id());
    }

    @Override
    public ShipOutboundResult ship(ShipOutboundCommand command) {
        OutboundOrder order = outboundOrderRepository.findById(command.outboundId())
                .orElseThrow(() -> new ApplicationException("outbound order not found: " + command.outboundId()));
        for (var line : order.lines()) {
            Inventory inventory = inventoryRepository
                    .findByWarehouseLocationAndSku(order.warehouseId(), line.locationId(), line.skuCode())
                    .orElseThrow(() -> new ApplicationException("inventory not found for " + line.skuCode()));
            inventoryDomainService.ship(inventory, line.quantity());
            inventoryRepository.save(inventory);
        }
        order.ship();
        outboundOrderRepository.save(order);
        return new ShipOutboundResult(order.id());
    }
}
